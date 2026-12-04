package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CupStage
import com.example.data.League
import com.example.data.LeagueFormat
import com.example.data.LeagueStatus
import com.example.data.MatchEventType
import com.example.data.MatchStatus
import com.example.data.RequestStatus
import com.example.data.RoundsMode
import com.example.data.Team
import com.example.data.TournamentPresets
import com.example.ui.FootballDashboardData
import com.example.ui.FootballViewModel
import com.example.ui.components.CupBracketTreeView
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MatchScoreCard
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.TeamLogoBadge
import com.example.ui.theme.TrophyGold

private enum class LeagueFilter(val label: String) {
  ALL("Все"),
  LEAGUE("Лиги"),
  CUP("Кубки"),
  MINE("Мои"),
}

@Composable
fun LeaguesListScreen(
  data: FootballDashboardData,
  viewModel: FootballViewModel,
  onOpenLeague: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showCreateDialog by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf(LeagueFilter.ALL) }

  val filteredLeagues = remember(data.leagues, searchQuery, filter, viewModel.currentUserId) {
    val q = searchQuery.trim().lowercase()
    data.leagues.filter { league ->
      val fmt = LeagueFormat.safeValueOf(league.format)
      val matchesFilter =
        when (filter) {
          LeagueFilter.ALL -> true
          LeagueFilter.LEAGUE -> fmt == LeagueFormat.LEAGUE
          LeagueFilter.CUP -> fmt == LeagueFormat.CUP
          LeagueFilter.MINE -> league.ownerId == viewModel.currentUserId
        }
      val matchesSearch =
        q.isEmpty() ||
          league.name.lowercase().contains(q) ||
          league.season.lowercase().contains(q) ||
          league.ownerName.lowercase().contains(q)
      matchesFilter && matchesSearch
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showCreateDialog = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_league_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "Создать чемпионат")
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text("ЧЕМПИОНАТЫ И КУБКИ", style = MaterialTheme.typography.headlineMedium)
        Text(
          text = "Таблицы, автоматический календарь и сетка плей-офф",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Поиск лиги или кубка по названию...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("league_search_input"),
          shape = MaterialTheme.shapes.medium,
        )
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LeagueFilter.entries.forEach { item ->
            FilterChip(
              selected = filter == item,
              onClick = { filter = item },
              label = { Text(item.label) },
              modifier = Modifier.testTag("league_filter_${item.name.lowercase()}"),
            )
          }
        }
      }

      if (filteredLeagues.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.EmojiEvents,
            title = "Турниры не найдены",
            subtitle = "Измени фильтр или создай свой чемпионат или кубок кнопкой «+».",
          )
        }
      } else {
        items(filteredLeagues, key = { it.id }) { league ->
          val format = LeagueFormat.safeValueOf(league.format)
          val status = LeagueStatus.safeValueOf(league.status)
          val pendingRequests =
            data.requests.count {
              it.leagueId == league.id && RequestStatus.safeValueOf(it.status) == RequestStatus.PENDING
            }
          val matchesCount = data.matches.count { it.leagueId == league.id }

          Card(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable { onOpenLeague(league.id) }
                .testTag("league_card_${league.id}"),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = league.name,
                  style = MaterialTheme.typography.titleLarge,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color =
                    if (format == LeagueFormat.CUP) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                    else MaterialTheme.colorScheme.primaryContainer,
                ) {
                  Text(
                    text = if (format == LeagueFormat.CUP) "Кубок" else "Лига",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (format == LeagueFormat.CUP) TrophyGold else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }

              Text(
                text = "Сезон ${league.season} • ${status.labelRu} • Команд: ${league.teamIds.size} • Матчей: $matchesCount",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (pendingRequests > 0 && league.ownerId == viewModel.currentUserId) {
                Text(
                  text = "Новых заявок: $pendingRequests",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }
      item { Spacer(Modifier.height(72.dp)) }
    }
  }

  if (showCreateDialog) {
    CreateLeagueDialog(
      allTeams = data.teams,
      onDismiss = { showCreateDialog = false },
      onCreate = { name, season, format, roundsMode, teamIds ->
        viewModel.createLeague(
          name = name,
          season = season,
          format = format,
          roundsMode = roundsMode,
          initialTeamIds = teamIds,
          ownerName = data.userProfile?.displayName ?: "Организатор",
        ) { createdId ->
          showCreateDialog = false
          onOpenLeague(createdId)
        }
      },
    )
  }
}

@Composable
private fun CreateLeagueDialog(
  allTeams: List<Team>,
  onDismiss: () -> Unit,
  onCreate: (String, String, LeagueFormat, RoundsMode, List<String>) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var season by remember { mutableStateOf("2026") }
  var format by remember { mutableStateOf(LeagueFormat.LEAGUE) }
  var roundsMode by remember { mutableStateOf(RoundsMode.SINGLE) }
  val selectedTeams = remember { mutableStateListOf<String>() }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Новый турнир") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Быстрый шаблон", style = MaterialTheme.typography.labelLarge)
        OutlinedButton(
          onClick = {
            name = TournamentPresets.VAHDAT_CUP_NAME
            format = LeagueFormat.CUP
            season = "2026"
          },
          modifier = Modifier.fillMaxWidth().testTag("preset_vahdat_cup_button"),
        ) {
          Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = TrophyGold, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            text = "Ҷоми Раиси Шаҳри Ваҳдат (1/16)",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        OutlinedTextField(
          value = name,
          onValueChange = { if (it.length <= 80) name = it },
          label = { Text("Название чемпионата") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("league_name_input"),
        )
        OutlinedTextField(
          value = season,
          onValueChange = { season = it },
          label = { Text("Сезон") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Text("Формат", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LeagueFormat.entries.forEach { f ->
            FilterChip(
              selected = format == f,
              onClick = { format = f },
              label = { Text(f.labelRu) },
            )
          }
        }

        if (format == LeagueFormat.LEAGUE) {
          Text("Календарь", style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundsMode.entries.forEach { r ->
              FilterChip(
                selected = roundsMode == r,
                onClick = { roundsMode = r },
                label = { Text(r.labelRu) },
              )
            }
          }
        }

        if (allTeams.isNotEmpty()) {
          Text("Добавить команды (${selectedTeams.size})", style = MaterialTheme.typography.labelLarge)
          allTeams.take(32).forEach { team ->
            val checked = selectedTeams.contains(team.id)
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clickable {
                    if (checked) selectedTeams.remove(team.id) else selectedTeams.add(team.id)
                  }
                  .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = checked,
                onCheckedChange = {
                  if (it) selectedTeams.add(team.id) else selectedTeams.remove(team.id)
                },
              )
              Text(team.name, style = MaterialTheme.typography.bodyLarge)
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(name, season, format, roundsMode, selectedTeams.toList()) },
        enabled = name.trim().length >= 2,
        modifier = Modifier.testTag("create_league_button"),
      ) { Text("Создать") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueDetailScreen(
  leagueId: String,
  data: FootballDashboardData,
  viewModel: FootballViewModel,
  onBack: () -> Unit,
  onOpenMatch: (String) -> Unit,
  onOpenTeam: (String) -> Unit,
) {
  val league = data.leagues.firstOrNull { it.id == leagueId }
  if (league == null) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("Турнир") },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
          },
        )
      }
    ) { padding ->
      Box(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
        EmptyStateCard(Icons.Filled.EmojiEvents, "Турнир не найден", "Возможно, он был удалён.")
      }
    }
    return
  }

  val isOwner = league.ownerId == viewModel.currentUserId
  val format = LeagueFormat.safeValueOf(league.format)
  val teamsMap = data.teamsMap
  val participatingTeams = remember(league.teamIds, teamsMap) {
    league.teamIds.mapNotNull { teamsMap[it] }
  }
  val leagueMatches = remember(data.matches, leagueId) {
    data.matches.filter { it.leagueId == leagueId }
  }
  val leagueRequests = remember(data.requests, leagueId) {
    data.requests.filter { it.leagueId == leagueId }
  }
  val standings = remember(league, data.teams, leagueMatches) {
    viewModel.computeStandings(league, data.teams, leagueMatches)
  }

  val playersMap = data.playersMap

  val topScorers = remember(data.events, leagueId) {
    data.events
      .filter { it.leagueId == leagueId && MatchEventType.safeValueOf(it.eventType) == MatchEventType.GOAL }
      .groupBy { Triple(it.playerId, it.playerName, it.teamName) }
      .map { (key, list) -> Pair(key, list.size) }
      .sortedByDescending { it.second }
      .take(6)
  }

  var selectedTab by remember { mutableIntStateOf(0) }
  var bracketTreeMode by remember { mutableStateOf(true) }
  var selectedStageRound by remember { mutableStateOf<Int?>(null) }
  var showAddMatchDialog by remember { mutableStateOf(false) }
  var showAddTeamDialog by remember { mutableStateOf(false) }
  var showJoinDialog by remember { mutableStateOf(false) }

  val myTeamsEligible = remember(data.teams, league.teamIds, viewModel.currentUserId) {
    data.teams.filter { it.ownerId == viewModel.currentUserId && !league.teamIds.contains(it.id) }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(league.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("league_detail_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
          }
        },
      )
    }
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      SecondaryTabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text(if (format == LeagueFormat.CUP) "Сетка" else "Таблица") },
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text("Матчи (${leagueMatches.size})") },
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          text = { Text("Участники (${participatingTeams.size})") },
        )
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        when (selectedTab) {
          0 -> {
            if (format == LeagueFormat.CUP) {
              val byRound = leagueMatches.groupBy { it.roundNumber }.toSortedMap()
              val finalMatch = leagueMatches.maxByOrNull { it.roundNumber }
              val cupWinnerId =
                if (finalMatch != null && MatchStatus.safeValueOf(finalMatch.status) == MatchStatus.FINISHED) {
                  when {
                    !finalMatch.penaltyWinnerTeamId.isNullOrBlank() -> finalMatch.penaltyWinnerTeamId
                    finalMatch.homeScore > finalMatch.awayScore -> finalMatch.homeTeamId
                    finalMatch.awayScore > finalMatch.homeScore -> finalMatch.awayTeamId
                    else -> null
                  }
                } else null
              val cupWinnerTeam = cupWinnerId?.let { teamsMap[it] }

              if (cupWinnerTeam != null) {
                item {
                  Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = TrophyGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, TrophyGold.copy(alpha = 0.55f)),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      TeamLogoBadge(team = cupWinnerTeam, fallbackName = cupWinnerTeam.name, size = 46.dp)
                      Column(modifier = Modifier.weight(1f)) {
                        Text("ПОБЕДИТЕЛЬ КУБКА", style = MaterialTheme.typography.labelSmall, color = TrophyGold)
                        Text(cupWinnerTeam.name, style = MaterialTheme.typography.titleLarge)
                      }
                      Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = TrophyGold)
                    }
                  }
                }
              }

              if (byRound.isEmpty()) {
                item {
                  EmptyStateCard(
                    icon = Icons.Filled.EmojiEvents,
                    title = "Сетка кубка ещё не создана",
                    subtitle = "Добавь 2, 4, 8, 16 или 32 команды (до 1/16 финала) и сформируй сетку плей-офф.",
                  )
                }
                if (isOwner && participatingTeams.size >= 2) {
                  item {
                    Button(
                      onClick = { viewModel.generateSchedule(league, participatingTeams) },
                      modifier = Modifier.fillMaxWidth().testTag("generate_cup_bracket_button"),
                    ) {
                      Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                      Spacer(Modifier.width(6.dp))
                      Text("Сформировать сетку кубка")
                    }
                  }
                }
              } else {
                item {
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                      selected = bracketTreeMode,
                      onClick = { bracketTreeMode = true },
                      label = { Text("Сетка") },
                      modifier = Modifier.testTag("cup_view_tree_chip"),
                    )
                    FilterChip(
                      selected = !bracketTreeMode,
                      onClick = { bracketTreeMode = false },
                      label = { Text("Список") },
                      modifier = Modifier.testTag("cup_view_list_chip"),
                    )
                  }
                }

                if (bracketTreeMode) {
                  item(key = "cup_bracket_tree") {
                    CupBracketTreeView(
                      matches = leagueMatches,
                      teamsMap = teamsMap,
                      onOpenMatch = onOpenMatch,
                    )
                  }
                } else {
                  val presentRounds = byRound.keys
                  val stageChips = CupStage.entries.filter { presentRounds.contains(it.roundNumber.toLong()) }
                  if (stageChips.size > 1) {
                    item {
                      Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        FilterChip(
                          selected = selectedStageRound == null,
                          onClick = { selectedStageRound = null },
                          label = { Text("Все") },
                        )
                        stageChips.forEach { st ->
                          FilterChip(
                            selected = selectedStageRound == st.roundNumber,
                            onClick = { selectedStageRound = st.roundNumber },
                            label = { Text(st.shortLabel) },
                          )
                        }
                      }
                    }
                  }

                  val displayedRounds =
                    if (selectedStageRound == null) byRound
                    else byRound.filterKeys { it == selectedStageRound!!.toLong() }

                  displayedRounds.forEach { (_, roundMatches) ->
                    val label = roundMatches.firstOrNull()?.roundLabel ?: "Раунд"
                    item {
                      Text(label.uppercase(), style = MaterialTheme.typography.titleMedium, color = TrophyGold)
                    }
                    items(roundMatches, key = { it.id }) { m ->
                      MatchScoreCard(
                        match = m,
                        homeTeam = teamsMap[m.homeTeamId],
                        awayTeam = teamsMap[m.awayTeamId],
                        goalSummary = data.goalsByMatch[m.id],
                        onClick = { onOpenMatch(m.id) },
                      )
                    }
                  }
                }
              }
            } else {
              if (standings.isEmpty()) {
                item {
                  EmptyStateCard(
                    icon = Icons.Filled.EmojiEvents,
                    title = "Таблица пуста",
                    subtitle = "Добавь команды в чемпионат во вкладке «Участники».",
                  )
                }
              } else {
                item {
                  Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                  ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                      Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Text("#", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(24.dp))
                        Text("Команда", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text("И", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                        Text("В", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                        Text("Н", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                        Text("П", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                        Text("РМ", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(42.dp), textAlign = TextAlign.Center)
                        Text("О", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
                      }
                      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                      standings.forEachIndexed { idx, row ->
                        Row(
                          modifier =
                            Modifier
                              .fillMaxWidth()
                              .clickable { onOpenTeam(row.teamId) }
                              .padding(vertical = 10.dp),
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (idx == 0) TrophyGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(24.dp),
                          )
                          Text(
                            text = row.teamName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                          )
                          Text(row.played.toString(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                          Text(row.wins.toString(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                          Text(row.draws.toString(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                          Text(row.losses.toString(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                          Text("${row.goalsFor}:${row.goalsAgainst}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(42.dp), textAlign = TextAlign.Center)
                          Text(
                            text = row.points.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(32.dp),
                            textAlign = TextAlign.Center,
                          )
                        }
                        if (idx < standings.lastIndex) {
                          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        }
                      }
                    }
                  }
                }
                if (isOwner && leagueMatches.isEmpty() && participatingTeams.size >= 2) {
                  item {
                    Button(
                      onClick = { viewModel.generateSchedule(league, participatingTeams) },
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                      Spacer(Modifier.width(6.dp))
                      Text("Сформировать календарь «каждый с каждым»")
                    }
                  }
                }
              }
            }

            if (topScorers.isNotEmpty()) {
              item {
                Card(
                  modifier = Modifier.fillMaxWidth(),
                  shape = MaterialTheme.shapes.medium,
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Бомбардиры турнира", style = MaterialTheme.typography.titleMedium)
                    topScorers.forEachIndexed { idx, (key, goals) ->
                      val player = playersMap[key.first]
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(8.dp),
                          modifier = Modifier.weight(1f),
                        ) {
                          Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (idx == 0) TrophyGold else MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                          PlayerAvatarBadge(player = player, size = 32.dp)
                          Column {
                            Text(key.second, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(key.third, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                          }
                        }
                        Text("$goals г.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                      }
                    }
                  }
                }
              }
            }
          }

          1 -> {
            if (isOwner) {
              item {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Button(
                    onClick = { viewModel.generateSchedule(league, participatingTeams) },
                    enabled = participatingTeams.size >= 2,
                    modifier = Modifier.weight(1f).testTag("generate_schedule_button"),
                  ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                      if (format == LeagueFormat.CUP) "Сетка кубка" else "Календарь"
                    )
                  }
                  OutlinedButton(
                    onClick = { showAddMatchDialog = true },
                    enabled = participatingTeams.size >= 2,
                    modifier = Modifier.testTag("add_single_match_button"),
                  ) {
                    Text("+ Матч")
                  }
                }
              }
            }

            if (leagueMatches.isEmpty()) {
              item {
                EmptyStateCard(
                  icon = Icons.Filled.CalendarMonth,
                  title = "Расписание пусто",
                  subtitle = if (isOwner) "Добавь от 2 команд и нажми «Календарь» или «Сетка кубка»." else "Организатор скоро добавит матчи.",
                )
              }
            } else {
              items(leagueMatches, key = { it.id }) { m ->
                MatchScoreCard(
                  match = m,
                  homeTeam = teamsMap[m.homeTeamId],
                  awayTeam = teamsMap[m.awayTeamId],
                  goalSummary = data.goalsByMatch[m.id],
                  onClick = { onOpenMatch(m.id) },
                )
              }
            }
          }

          2 -> {
            item {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                if (isOwner) {
                  Button(
                    onClick = { showAddTeamDialog = true },
                    modifier = Modifier.weight(1f).testTag("league_add_team_button"),
                  ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Добавить команду")
                  }
                }
                if (myTeamsEligible.isNotEmpty() && league.status != LeagueStatus.FINISHED.name) {
                  OutlinedButton(
                    onClick = { showJoinDialog = true },
                    modifier = Modifier.weight(1f).testTag("request_join_league_button"),
                  ) {
                    Text("Подать заявку")
                  }
                }
              }
            }

            val pendingRequests = leagueRequests.filter {
              RequestStatus.safeValueOf(it.status) == RequestStatus.PENDING
            }
            if (isOwner && pendingRequests.isNotEmpty()) {
              item {
                Text("ЗАЯВКИ НА ВСТУПЛЕНИЕ", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
              }
              items(pendingRequests, key = { it.id }) { req ->
                Card(
                  modifier = Modifier.fillMaxWidth(),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(req.teamName, style = MaterialTheme.typography.titleMedium)
                      Text("Ожидает решения", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row {
                      IconButton(
                        onClick = { viewModel.reviewJoinRequest(req, league, accept = true) },
                        modifier = Modifier.testTag("accept_request_${req.id}"),
                      ) {
                        Icon(Icons.Filled.Check, contentDescription = "Принять", tint = MaterialTheme.colorScheme.primary)
                      }
                      IconButton(
                        onClick = { viewModel.reviewJoinRequest(req, league, accept = false) },
                        modifier = Modifier.testTag("reject_request_${req.id}"),
                      ) {
                        Icon(Icons.Filled.Close, contentDescription = "Отклонить", tint = MaterialTheme.colorScheme.error)
                      }
                    }
                  }
                }
              }
            }

            item {
              Text("КОМАНДЫ В ТУРНИРЕ (${participatingTeams.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(participatingTeams, key = { it.id }) { team ->
              Card(
                modifier = Modifier.fillMaxWidth().clickable { onOpenTeam(team.id) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  TeamLogoBadge(team = team, fallbackName = team.name, size = 40.dp)
                  Column {
                    Text(team.name, style = MaterialTheme.typography.titleMedium)
                    Text(team.city, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAddTeamDialog) {
    val available = data.teams.filter { !league.teamIds.contains(it.id) }
    AlertDialog(
      onDismissRequest = { showAddTeamDialog = false },
      title = { Text("Добавить команду") },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          if (available.isEmpty()) {
            Text("Все зарегистрированные команды уже в турнире.")
          } else {
            available.forEach { t ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable {
                      viewModel.addTeamToLeague(league, t.id)
                      showAddTeamDialog = false
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                TeamLogoBadge(team = t, fallbackName = t.name, size = 34.dp)
                Text(t.name, style = MaterialTheme.typography.bodyLarge)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showAddTeamDialog = false }) { Text("Закрыть") }
      },
    )
  }

  if (showJoinDialog) {
    AlertDialog(
      onDismissRequest = { showJoinDialog = false },
      title = { Text("Подать заявку в ${league.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          myTeamsEligible.forEach { t ->
            OutlinedButton(
              onClick = {
                viewModel.requestJoinLeague(league, t)
                showJoinDialog = false
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(t.name)
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showJoinDialog = false }) { Text("Отмена") } },
    )
  }

  if (showAddMatchDialog && participatingTeams.size >= 2) {
    var home by remember { mutableStateOf(participatingTeams[0]) }
    var away by remember { mutableStateOf(participatingTeams[1]) }
    var roundNumber by remember { mutableIntStateOf(1) }
    var roundLabel by remember {
      mutableStateOf(if (format == LeagueFormat.CUP) CupStage.ROUND_OF_32.labelRu else "Тур 1")
    }
    var matchDate by remember { mutableStateOf("") }
    var matchTime by remember { mutableStateOf("") }
    var stadium by remember { mutableStateOf("") }

    AlertDialog(
      onDismissRequest = { showAddMatchDialog = false },
      title = { Text("Новый матч") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (format == LeagueFormat.CUP) {
            Text("Стадия плей-офф", style = MaterialTheme.typography.labelLarge)
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              CupStage.entries.forEach { stage ->
                FilterChip(
                  selected = roundNumber == stage.roundNumber,
                  onClick = {
                    roundNumber = stage.roundNumber
                    roundLabel = stage.labelRu
                  },
                  label = { Text(stage.shortLabel) },
                )
              }
            }
          }
          OutlinedTextField(
            value = roundLabel,
            onValueChange = { if (it.length <= 40) roundLabel = it },
            label = { Text("Тур / стадия") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = matchDate,
              onValueChange = { if (it.length <= 20) matchDate = it },
              label = { Text("Дата") },
              placeholder = { Text("15.12.2026") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("add_match_date_input"),
            )
            OutlinedTextField(
              value = matchTime,
              onValueChange = { if (it.length <= 10) matchTime = it },
              label = { Text("Время") },
              placeholder = { Text("15:00") },
              singleLine = true,
              modifier = Modifier.weight(0.8f).testTag("add_match_time_input"),
            )
          }
          OutlinedTextField(
            value = stadium,
            onValueChange = { if (it.length <= 60) stadium = it },
            label = { Text("Стадион") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("add_match_stadium_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            TournamentPresets.STADIUM_SUGGESTIONS.forEach { s ->
              FilterChip(
                selected = stadium.trim() == s,
                onClick = { stadium = s },
                label = { Text(s, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              )
            }
          }
          Text("Хозяева", style = MaterialTheme.typography.labelLarge)
          participatingTeams.forEach { t ->
            FilterChip(
              selected = home.id == t.id,
              onClick = { home = t },
              label = { Text(t.name) },
            )
          }
          Text("Гости", style = MaterialTheme.typography.labelLarge)
          participatingTeams.forEach { t ->
            FilterChip(
              selected = away.id == t.id,
              onClick = { away = t },
              label = { Text(t.name) },
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.createSingleMatch(
              league = league,
              home = home,
              away = away,
              roundLabel = roundLabel,
              roundNumber = roundNumber,
              matchDate = matchDate.trim().takeIf { it.isNotEmpty() },
              matchTime = matchTime.trim().takeIf { it.isNotEmpty() },
              stadium = stadium.trim().takeIf { it.isNotEmpty() },
            )
            showAddMatchDialog = false
          },
          enabled = home.id != away.id,
          modifier = Modifier.testTag("confirm_add_match_button"),
        ) { Text("Добавить") }
      },
      dismissButton = { TextButton(onClick = { showAddMatchDialog = false }) { Text("Отмена") } },
    )
  }
}
