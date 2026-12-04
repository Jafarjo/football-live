package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class CrestIcon(val labelRu: String) {
  SHIELD("Щит"),
  TROPHY("Кубок"),
  STAR("Звезда"),
  BOLT("Молния"),
  FLAME("Пламя"),
  CROWN("Корона"),
  BALL("Мяч");

  companion object {
    fun safeValueOf(raw: String): CrestIcon =
      entries.firstOrNull { it.name == raw } ?: SHIELD
  }
}

enum class PlayerPosition(val shortRu: String, val labelRu: String) {
  GK("ВР", "Вратарь"),
  DEF("ЗАЩ", "Защитник"),
  MID("ПЗ", "Полузащитник"),
  FWD("НАП", "Нападающий");

  companion object {
    fun safeValueOf(raw: String): PlayerPosition =
      entries.firstOrNull { it.name == raw } ?: MID
  }
}

enum class LeagueFormat(val labelRu: String) {
  LEAGUE("Лига (таблица)"),
  CUP("Кубок (плей-офф)");

  companion object {
    fun safeValueOf(raw: String): LeagueFormat =
      entries.firstOrNull { it.name == raw } ?: LEAGUE
  }
}

enum class RoundsMode(val labelRu: String) {
  SINGLE("1 круг"),
  DOUBLE("2 круга (дома/гости)");

  companion object {
    fun safeValueOf(raw: String): RoundsMode =
      entries.firstOrNull { it.name == raw } ?: SINGLE
  }
}

enum class LeagueStatus(val labelRu: String) {
  OPEN("Набор команд"),
  ACTIVE("Идёт турнир"),
  FINISHED("Завершён");

  companion object {
    fun safeValueOf(raw: String): LeagueStatus =
      entries.firstOrNull { it.name == raw } ?: OPEN
  }
}

enum class RequestStatus(val labelRu: String) {
  PENDING("Ожидает"),
  ACCEPTED("Принята"),
  REJECTED("Отклонена");

  companion object {
    fun safeValueOf(raw: String): RequestStatus =
      entries.firstOrNull { it.name == raw } ?: PENDING
  }
}

enum class MatchStatus(val labelRu: String) {
  PLANNED("Скоро"),
  LIVE("LIVE"),
  FINISHED("Завершён");

  companion object {
    fun safeValueOf(raw: String): MatchStatus =
      entries.firstOrNull { it.name == raw } ?: PLANNED
  }
}

enum class MatchEventType(val labelRu: String) {
  GOAL("Гол"),
  YELLOW_CARD("Жёлтая"),
  RED_CARD("Красная"),
  SUBSTITUTION("Замена");

  companion object {
    fun safeValueOf(raw: String): MatchEventType =
      entries.firstOrNull { it.name == raw } ?: GOAL
  }
}

enum class CupStage(val roundNumber: Int, val labelRu: String, val shortLabel: String) {
  ROUND_OF_32(1, "1/16 финала", "1/16"),
  ROUND_OF_16(2, "1/8 финала", "1/8"),
  QUARTER_FINAL(3, "1/4 финала", "1/4"),
  SEMI_FINAL(4, "Полуфинал", "1/2"),
  FINAL(5, "Финал", "Финал");
}

object TournamentPresets {
  const val VAHDAT_CUP_NAME = "Мусобиқаи Ҷоми Раиси Шаҳри Ваҳдат"
  const val DEFAULT_CITY = "Ваҳдат"
  val STADIUM_SUGGESTIONS = listOf(
    "Стадиони марказии Ваҳдат",
    "Стадиони «Хайр»",
    "Майдони варзишии Ҷавонон",
  )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val xp: Long = 0L,
  val level: Long = 1L,
  val teamsCreated: Long = 0L,
  val leaguesCreated: Long = 0L,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Team(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val ownerName: String = "",
  val name: String = "",
  val normalizedName: String = "",
  val city: String = "",
  val crestColorHex: String = "#B6F34A",
  val crestIcon: String = CrestIcon.SHIELD.name,
  val logoBase64: String? = null,
  val visibility: String = "public",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Player(
  @DocumentId val id: String = "",
  val teamId: String = "",
  val ownerId: String = "",
  val name: String = "",
  val jerseyNumber: Long = 10L,
  val position: String = PlayerPosition.FWD.name,
  val rating: Long = 75L,
  val photoBase64: String? = null,
  val visibility: String = "public",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class League(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val ownerName: String = "",
  val name: String = "",
  val season: String = "2026",
  val format: String = LeagueFormat.LEAGUE.name,
  val roundsMode: String = RoundsMode.SINGLE.name,
  val teamIds: List<String> = emptyList(),
  val status: String = LeagueStatus.OPEN.name,
  val visibility: String = "public",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LeagueRequest(
  @DocumentId val id: String = "",
  val leagueId: String = "",
  val leagueOwnerId: String = "",
  val leagueName: String = "",
  val teamId: String = "",
  val teamOwnerId: String = "",
  val teamName: String = "",
  val status: String = RequestStatus.PENDING.name,
  val visibility: String = "public",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FootballMatch(
  @DocumentId val id: String = "",
  val leagueId: String = "",
  val leagueOwnerId: String = "",
  val leagueName: String = "",
  val homeTeamId: String = "",
  val awayTeamId: String = "",
  val homeTeamName: String = "",
  val awayTeamName: String = "",
  val homeScore: Long = 0L,
  val awayScore: Long = 0L,
  val status: String = MatchStatus.PLANNED.name,
  val roundNumber: Long = 1L,
  val roundLabel: String = "Тур 1",
  val minute: Long = 0L,
  val penaltyWinnerTeamId: String? = null,
  val matchDate: String? = null,
  val matchTime: String? = null,
  val stadium: String? = null,
  val visibility: String = "public",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MatchEvent(
  @DocumentId val id: String = "",
  val matchId: String = "",
  val leagueId: String = "",
  val leagueOwnerId: String = "",
  val teamId: String = "",
  val teamName: String = "",
  val playerId: String = "",
  val playerName: String = "",
  val secondaryPlayerName: String? = null,
  val eventType: String = MatchEventType.GOAL.name,
  val minute: Long = 1L,
  val visibility: String = "public",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MatchComment(
  @DocumentId val id: String = "",
  val matchId: String = "",
  val authorId: String = "",
  val authorName: String = "",
  val message: String = "",
  val visibility: String = "public",
  val createdAt: Timestamp? = null,
)

data class StandingRow(
  val teamId: String,
  val teamName: String,
  val played: Int,
  val wins: Int,
  val draws: Int,
  val losses: Int,
  val goalsFor: Int,
  val goalsAgainst: Int,
) {
  val goalDiff: Int get() = goalsFor - goalsAgainst
  val points: Int get() = wins * 3 + draws
}

data class TeamStats(
  val played: Int = 0,
  val wins: Int = 0,
  val draws: Int = 0,
  val losses: Int = 0,
  val goalsFor: Int = 0,
  val goalsAgainst: Int = 0,
  val points: Int = 0,
  val xp: Int = 0,
)

data class PlayerStats(
  val player: Player,
  val goals: Int,
  val yellowCards: Int,
  val redCards: Int,
  val xp: Int,
)
