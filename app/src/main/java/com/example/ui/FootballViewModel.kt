package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CrestIcon
import com.example.data.FootballMatch
import com.example.data.FootballRepository
import com.example.data.League
import com.example.data.LeagueFormat
import com.example.data.LeagueRequest
import com.example.data.MatchComment
import com.example.data.MatchEvent
import com.example.data.MatchEventType
import com.example.data.MatchStatus
import com.example.data.Player
import com.example.data.PlayerPosition
import com.example.data.PlayerStats
import com.example.data.RoundsMode
import com.example.data.StandingRow
import com.example.data.Team
import com.example.data.TeamStats
import com.example.data.UserProfile
import com.example.data.friendlyFirestoreMessage
import com.example.util.MatchNotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

data class FootballDashboardData(
  val userProfile: UserProfile? = null,
  val teams: List<Team> = emptyList(),
  val players: List<Player> = emptyList(),
  val leagues: List<League> = emptyList(),
  val requests: List<LeagueRequest> = emptyList(),
  val matches: List<FootballMatch> = emptyList(),
  val events: List<MatchEvent> = emptyList(),
  val teamsMap: Map<String, Team> = emptyMap(),
  val playersMap: Map<String, Player> = emptyMap(),
  val playersByTeam: Map<String, List<Player>> = emptyMap(),
  val goalsByMatch: Map<String, String> = emptyMap(),
  val teamStatsMap: Map<String, TeamStats> = emptyMap(),
  val allPlayerStats: List<PlayerStats> = emptyList(),
  val myTeam: Team? = null,
)

class FootballViewModel(
  private val repository: FootballRepository,
  val currentUserId: String,
) : ViewModel() {

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

  private val _selectedMatchId = MutableStateFlow<String?>(null)
  private val _notificationsEnabled = MutableStateFlow(false)
  val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

  private val previousMatchStatuses = mutableMapOf<String, String>()
  private val previousMatchScores = mutableMapOf<String, Pair<Long, Long>>()

  init {
    viewModelScope.launch {
      repository.ensureUserProfile()
    }
  }

  private fun <T> Flow<T>.toUiState(tag: String, fallbackError: String): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error [$tag]", rootError)
        emit(UiState.Error(friendlyFirestoreMessage(rootError, fallbackError)))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private val coreStreams: Flow<Triple<UserProfile?, List<Team>, List<Player>>> =
    combine(
      repository.observeUserProfile().onStart { emit(null) },
      repository.observeTeams(),
      repository.observePlayers().onStart { emit(emptyList()) },
    ) { profile, teams, players -> Triple(profile, teams, players) }

  private val competitionStreams: Flow<Pair<List<League>, List<LeagueRequest>>> =
    combine(
      repository.observeLeagues(),
      repository.observeLeagueRequests().onStart { emit(emptyList()) },
    ) { leagues, requests -> leagues to requests }

  private val matchStreams: Flow<Pair<List<FootballMatch>, List<MatchEvent>>> =
    combine(
      repository.observeMatches(),
      repository.observeMatchEvents().onStart { emit(emptyList()) },
    ) { matches, events -> matches to events }

  val dashboardState: StateFlow<UiState<FootballDashboardData>> =
    combine(coreStreams, competitionStreams, matchStreams) { core, comp, matchPair ->
      val teams = core.second
      val players = core.third
      val matches = matchPair.first
      val events = matchPair.second
      val teamsMap = teams.associateBy { it.id }
      val playersMap = players.associateBy { it.id }
      val playersByTeam = players.groupBy { it.teamId }
      val goalsByMatch =
        events
          .filter { MatchEventType.safeValueOf(it.eventType) == MatchEventType.GOAL }
          .groupBy { it.matchId }
          .mapValues { (_, list) ->
            list.sortedBy { it.minute }.joinToString(", ") { "${it.playerName} (${it.minute}')" }
          }
      val teamStatsMap = computeAllTeamStats(teams, matches)
      val allPlayerStats = computePlayersWithStats(players, events, matches)
      val myTeam = teams.firstOrNull { it.ownerId == currentUserId }
      FootballDashboardData(
        userProfile = core.first,
        teams = teams,
        players = players,
        leagues = comp.first,
        requests = comp.second,
        matches = matches,
        events = events,
        teamsMap = teamsMap,
        playersMap = playersMap,
        playersByTeam = playersByTeam,
        goalsByMatch = goalsByMatch,
        teamStatsMap = teamStatsMap,
        allPlayerStats = allPlayerStats,
        myTeam = myTeam,
      )
    }
      .flowOn(Dispatchers.Default)
      .toUiState("dashboard", "Не удалось загрузить данные")

  @OptIn(ExperimentalCoroutinesApi::class)
  val activeMatchComments: StateFlow<UiState<List<MatchComment>>> =
    _selectedMatchId
      .flatMapLatest { matchId ->
        if (matchId.isNullOrBlank()) {
          flowOf(emptyList())
        } else {
          repository.observeMatchComments(matchId)
        }
      }
      .toUiState("comments", "Не удалось загрузить чат матча")

  fun setActiveMatchForComments(matchId: String?) {
    _selectedMatchId.value = matchId
  }

  fun setNotificationsEnabled(enabled: Boolean) {
    _notificationsEnabled.value = enabled
  }

  fun checkMatchNotifications(context: Context, matches: List<FootballMatch>) {
    if (!_notificationsEnabled.value) {
      matches.forEach {
        previousMatchStatuses[it.id] = it.status
        previousMatchScores[it.id] = it.homeScore to it.awayScore
      }
      return
    }
    matches.forEach { match ->
      val prevStatus = previousMatchStatuses[match.id]
      val prevScore = previousMatchScores[match.id]
      if (prevStatus != null && prevStatus != MatchStatus.LIVE.name && match.status == MatchStatus.LIVE.name) {
        MatchNotificationHelper.notifyMatchUpdate(
          context = context,
          notificationId = match.id.hashCode(),
          title = "Матч начался! ${match.leagueName}",
          message = "${match.homeTeamName} — ${match.awayTeamName}",
        )
      } else if (
        prevScore != null &&
        match.status == MatchStatus.LIVE.name &&
        (prevScore.first != match.homeScore || prevScore.second != match.awayScore)
      ) {
        MatchNotificationHelper.notifyMatchUpdate(
          context = context,
          notificationId = match.id.hashCode() + 1,
          title = "ГОЛ! ${match.leagueName}",
          message = "${match.homeTeamName} ${match.homeScore}:${match.awayScore} ${match.awayTeamName} (${match.minute}')",
        )
      }
      previousMatchStatuses[match.id] = match.status
      previousMatchScores[match.id] = match.homeScore to match.awayScore
    }
  }

  private fun launchAction(
    successMsg: String? = null,
    onSuccess: () -> Unit = {},
    block: suspend () -> Result<Any?>,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = block()
      _isBusy.value = false
      result.fold(
        onSuccess = {
          if (!successMsg.isNullOrBlank()) {
            _snackbarMessages.tryEmit(successMsg)
          }
          onSuccess()
        },
        onFailure = { error ->
          _snackbarMessages.tryEmit(friendlyFirestoreMessage(error, "Ошибка операции"))
        },
      )
    }
  }

  fun emitMessage(message: String) {
    _snackbarMessages.tryEmit(message)
  }

  fun updateDisplayName(name: String) {
    launchAction("Имя обновлено") { repository.updateDisplayName(name) }
  }

  fun createTeam(
    name: String,
    city: String,
    crestColorHex: String,
    crestIcon: CrestIcon,
    logoBase64: String?,
    ownerName: String,
    onCreated: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.createTeam(name, city, crestColorHex, crestIcon, logoBase64, ownerName)
      _isBusy.value = false
      res.fold(
        onSuccess = { id ->
          _snackbarMessages.tryEmit("Команда создана (+50 XP)!")
          onCreated(id)
        },
        onFailure = { err ->
          _snackbarMessages.tryEmit(friendlyFirestoreMessage(err, "Не удалось создать команду"))
        },
      )
    }
  }

  fun updateTeam(
    teamId: String,
    city: String,
    crestColorHex: String,
    crestIcon: CrestIcon,
    logoBase64: String?,
    clearLogo: Boolean = false,
    onDone: () -> Unit = {},
  ) {
    launchAction("Команда обновлена", onDone) {
      repository.updateTeam(teamId, city, crestColorHex, crestIcon, logoBase64, clearLogo)
    }
  }

  fun deleteTeam(teamId: String, onDone: () -> Unit = {}) {
    launchAction("Команда удалена", onDone) {
      repository.deleteTeam(teamId)
    }
  }

  fun addPlayer(
    teamId: String,
    name: String,
    jerseyNumber: Int,
    position: PlayerPosition,
    rating: Int,
    photoBase64: String? = null,
    onDone: () -> Unit = {},
  ) {
    launchAction("Игрок добавлен в состав", onDone) {
      repository.addPlayer(teamId, name, jerseyNumber, position, rating, photoBase64)
    }
  }

  fun updatePlayer(
    playerId: String,
    name: String,
    jerseyNumber: Int,
    position: PlayerPosition,
    rating: Int,
    photoBase64: String? = null,
    clearPhoto: Boolean = false,
    onDone: () -> Unit = {},
  ) {
    launchAction("Игрок обновлён", onDone) {
      repository.updatePlayer(playerId, name, jerseyNumber, position, rating, photoBase64, clearPhoto)
    }
  }

  fun deletePlayer(playerId: String) {
    launchAction("Игрок удалён") { repository.deletePlayer(playerId) }
  }

  fun createLeague(
    name: String,
    season: String,
    format: LeagueFormat,
    roundsMode: RoundsMode,
    initialTeamIds: List<String>,
    ownerName: String,
    onCreated: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.createLeague(name, season, format, roundsMode, initialTeamIds, ownerName)
      _isBusy.value = false
      res.fold(
        onSuccess = { id ->
          _snackbarMessages.tryEmit("Чемпионат создан (+60 XP)!")
          onCreated(id)
        },
        onFailure = { err ->
          _snackbarMessages.tryEmit(friendlyFirestoreMessage(err, "Не удалось создать чемпионат"))
        },
      )
    }
  }

  fun addTeamToLeague(league: League, teamId: String) {
    launchAction("Команда добавлена в турнир") {
      repository.addTeamToLeague(league, teamId)
    }
  }

  fun requestJoinLeague(league: League, team: Team) {
    launchAction("Заявка отправлена организатору") {
      repository.requestJoinLeague(league, team)
    }
  }

  fun reviewJoinRequest(request: LeagueRequest, league: League, accept: Boolean) {
    launchAction(if (accept) "Заявка принята" else "Заявка отклонена") {
      repository.reviewJoinRequest(request, league, accept)
    }
  }

  fun createSingleMatch(
    league: League,
    home: Team,
    away: Team,
    roundLabel: String,
    roundNumber: Int = 1,
    matchDate: String? = null,
    matchTime: String? = null,
    stadium: String? = null,
  ) {
    launchAction("Матч добавлен в расписание") {
      repository.createSingleMatch(league, home, away, roundLabel, roundNumber, matchDate, matchTime, stadium)
    }
  }

  fun updateMatchSchedule(
    matchId: String,
    matchDate: String?,
    matchTime: String?,
    stadium: String?,
    roundNumber: Int? = null,
    roundLabel: String? = null,
    onDone: () -> Unit = {},
  ) {
    launchAction("Расписание матча обновлено", onDone) {
      repository.updateMatchSchedule(matchId, matchDate, matchTime, stadium, roundNumber, roundLabel)
    }
  }

  fun generateSchedule(league: League, participatingTeams: List<Team>) {
    viewModelScope.launch {
      _isBusy.value = true
      val res =
        if (LeagueFormat.safeValueOf(league.format) == LeagueFormat.CUP) {
          repository.generateCupBracket(league, participatingTeams)
        } else {
          repository.generateRoundRobinSchedule(league, participatingTeams)
        }
      _isBusy.value = false
      res.fold(
        onSuccess = { count ->
          _snackbarMessages.tryEmit("Создано матчей: $count")
        },
        onFailure = { err ->
          _snackbarMessages.tryEmit(friendlyFirestoreMessage(err, "Не удалось сформировать сетку"))
        },
      )
    }
  }

  fun startMatch(matchId: String) {
    launchAction("Матч начался (LIVE)!") { repository.startMatch(matchId) }
  }

  fun updateMatchMinute(matchId: String, minute: Int) {
    launchAction { repository.updateMatchMinute(matchId, minute) }
  }

  fun recordMatchEvent(
    match: FootballMatch,
    teamId: String,
    teamName: String,
    playerId: String,
    playerName: String,
    secondaryPlayerName: String?,
    eventType: MatchEventType,
    minute: Int,
  ) {
    val label =
      when (eventType) {
        MatchEventType.GOAL -> "Гол записан!"
        MatchEventType.YELLOW_CARD -> "Жёлтая карточка записана"
        MatchEventType.RED_CARD -> "Красная карточка записана"
        MatchEventType.SUBSTITUTION -> "Замена записана"
      }
    launchAction(label) {
      repository.recordMatchEvent(
        match = match,
        teamId = teamId,
        teamName = teamName,
        playerId = playerId,
        playerName = playerName,
        secondaryPlayerName = secondaryPlayerName,
        eventType = eventType,
        minute = minute,
      )
    }
  }

  fun finishMatch(
    match: FootballMatch,
    league: League?,
    allLeagueMatches: List<FootballMatch>,
    penaltyWinnerTeamId: String?,
  ) {
    launchAction("Матч завершён, таблица обновлена!") {
      repository.finishMatch(match, league, allLeagueMatches, penaltyWinnerTeamId)
    }
  }

  fun finishLeague(leagueId: String) {
    launchAction("Турнир завершён!") { repository.finishLeague(leagueId) }
  }

  fun sendComment(matchId: String, authorName: String, message: String) {
    launchAction { repository.sendMatchComment(matchId, authorName, message) }
  }

  fun deleteComment(commentId: String) {
    launchAction { repository.deleteMatchComment(commentId) }
  }

  // --- Deterministic Domain Aggregations ---

  fun computeStandings(
    league: League,
    teams: List<Team>,
    matches: List<FootballMatch>,
  ): List<StandingRow> {
    val teamMap = teams.associateBy { it.id }
    val stats = mutableMapOf<String, MutableStanding>()
    league.teamIds.forEach { tid ->
      val t = teamMap[tid]
      if (t != null) {
        stats[tid] = MutableStanding(tid, t.name)
      }
    }
    matches
      .filter {
        it.leagueId == league.id &&
          MatchStatus.safeValueOf(it.status) == MatchStatus.FINISHED
      }
      .forEach { m ->
        val home = stats.getOrPut(m.homeTeamId) { MutableStanding(m.homeTeamId, m.homeTeamName) }
        val away = stats.getOrPut(m.awayTeamId) { MutableStanding(m.awayTeamId, m.awayTeamName) }
        val hs = m.homeScore.toInt()
        val asScore = m.awayScore.toInt()
        home.played++
        away.played++
        home.gf += hs
        home.ga += asScore
        away.gf += asScore
        away.ga += hs
        when {
          hs > asScore -> {
            home.wins++
            away.losses++
          }
          asScore > hs -> {
            away.wins++
            home.losses++
          }
          else -> {
            home.draws++
            away.draws++
          }
        }
      }
    return stats.values
      .map {
        StandingRow(
          teamId = it.teamId,
          teamName = it.teamName,
          played = it.played,
          wins = it.wins,
          draws = it.draws,
          losses = it.losses,
          goalsFor = it.gf,
          goalsAgainst = it.ga,
        )
      }
      .sortedWith(
        compareByDescending<StandingRow> { it.points }
          .thenByDescending { it.goalDiff }
          .thenByDescending { it.goalsFor }
          .thenBy { it.teamName.lowercase() }
      )
  }

  private fun computeAllTeamStats(
    teams: List<Team>,
    matches: List<FootballMatch>,
  ): Map<String, TeamStats> {
    val acc = mutableMapOf<String, MutableStanding>()
    teams.forEach { t -> acc[t.id] = MutableStanding(t.id, t.name) }
    matches
      .filter { MatchStatus.safeValueOf(it.status) == MatchStatus.FINISHED }
      .forEach { m ->
        val h = acc.getOrPut(m.homeTeamId) { MutableStanding(m.homeTeamId, m.homeTeamName) }
        val a = acc.getOrPut(m.awayTeamId) { MutableStanding(m.awayTeamId, m.awayTeamName) }
        val hs = m.homeScore.toInt()
        val asScore = m.awayScore.toInt()
        h.played++; a.played++
        h.gf += hs; h.ga += asScore
        a.gf += asScore; a.ga += hs
        when {
          hs > asScore -> { h.wins++; a.losses++ }
          asScore > hs -> { a.wins++; h.losses++ }
          else -> { h.draws++; a.draws++ }
        }
      }
    return acc.mapValues { (_, s) ->
      val pts = s.wins * 3 + s.draws
      val xp = s.wins * 30 + s.draws * 12 + s.gf * 5 + s.played * 10
      TeamStats(
        played = s.played,
        wins = s.wins,
        draws = s.draws,
        losses = s.losses,
        goalsFor = s.gf,
        goalsAgainst = s.ga,
        points = pts,
        xp = xp,
      )
    }
  }

  fun computeTeamStats(teamId: String, matches: List<FootballMatch>): TeamStats {
    val finished =
      matches.filter {
        MatchStatus.safeValueOf(it.status) == MatchStatus.FINISHED &&
          (it.homeTeamId == teamId || it.awayTeamId == teamId)
      }
    var wins = 0
    var draws = 0
    var losses = 0
    var gf = 0
    var ga = 0
    finished.forEach { m ->
      val isHome = m.homeTeamId == teamId
      val myScore = if (isHome) m.homeScore.toInt() else m.awayScore.toInt()
      val oppScore = if (isHome) m.awayScore.toInt() else m.homeScore.toInt()
      gf += myScore
      ga += oppScore
      when {
        myScore > oppScore -> wins++
        myScore == oppScore -> draws++
        else -> losses++
      }
    }
    val points = wins * 3 + draws
    val xp = wins * 30 + draws * 12 + gf * 5 + finished.size * 10
    return TeamStats(
      played = finished.size,
      wins = wins,
      draws = draws,
      losses = losses,
      goalsFor = gf,
      goalsAgainst = ga,
      points = points,
      xp = xp,
    )
  }

  fun computePlayersWithStats(
    players: List<Player>,
    events: List<MatchEvent>,
    matches: List<FootballMatch>,
  ): List<PlayerStats> {
    val teamWinsMap = mutableMapOf<String, Int>()
    matches
      .filter { MatchStatus.safeValueOf(it.status) == MatchStatus.FINISHED }
      .forEach { m ->
        when {
          m.homeScore > m.awayScore -> teamWinsMap[m.homeTeamId] = (teamWinsMap[m.homeTeamId] ?: 0) + 1
          m.awayScore > m.homeScore -> teamWinsMap[m.awayTeamId] = (teamWinsMap[m.awayTeamId] ?: 0) + 1
        }
      }
    val eventsByPlayerId = events.filter { it.playerId.isNotBlank() }.groupBy { it.playerId }
    return players.map { p ->
      val pEvents = eventsByPlayerId[p.id].orEmpty()
      val goals = pEvents.count { MatchEventType.safeValueOf(it.eventType) == MatchEventType.GOAL }
      val yellows = pEvents.count { MatchEventType.safeValueOf(it.eventType) == MatchEventType.YELLOW_CARD }
      val reds = pEvents.count { MatchEventType.safeValueOf(it.eventType) == MatchEventType.RED_CARD }
      val subs = pEvents.count { MatchEventType.safeValueOf(it.eventType) == MatchEventType.SUBSTITUTION }
      val teamWins = teamWinsMap[p.teamId] ?: 0
      val xp = (p.rating.toInt() * 2) + (goals * 25) + (subs * 8) + (teamWins * 15) - (yellows * 3) - (reds * 10)
      PlayerStats(
        player = p,
        goals = goals,
        yellowCards = yellows,
        redCards = reds,
        xp = xp.coerceAtLeast(10),
      )
    }.sortedByDescending { it.xp }
  }

  fun playerTierLabel(xp: Int): String =
    when {
      xp >= 350 -> "Легенда"
      xp >= 260 -> "Звезда"
      xp >= 200 -> "Профи"
      xp >= 150 -> "Основа"
      else -> "Новичок"
    }

  private class MutableStanding(
    val teamId: String,
    val teamName: String,
    var played: Int = 0,
    var wins: Int = 0,
    var draws: Int = 0,
    var losses: Int = 0,
    var gf: Int = 0,
    var ga: Int = 0,
  )

  private companion object {
    const val TAG = "FootballVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
