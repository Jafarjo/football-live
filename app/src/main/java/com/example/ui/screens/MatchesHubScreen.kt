package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MatchEventType
import com.example.data.MatchStatus
import com.example.ui.FootballDashboardData
import com.example.ui.FootballViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MatchScoreCard
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.StadiumHeroCard
import com.example.ui.components.TeamLogoBadge
import com.example.ui.theme.TrophyGold
import com.example.util.MatchNotificationHelper

private enum class MatchFilter(val label: String) {
  ALL("Все"),
  LIVE("LIVE"),
  PLANNED("Скоро"),
  FINISHED("Завершённые"),
}

private enum class LeaderboardMode(val label: String) {
  SCORERS("Бомбардиры"),
  XP("Рейтинг XP"),
}

@Composable
fun MatchesHubScreen(
  data: FootballDashboardData,
  viewModel: FootballViewModel,
  notificationsEnabled: Boolean,
  onOpenMatch: (String) -> Unit,
  onOpenTeam: (String) -> Unit,
  onOpenLeague: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var filter by remember { mutableStateOf(MatchFilter.ALL) }
  var searchQuery by remember { mutableStateOf("") }
  var leaderboardMode by remember { mutableStateOf(LeaderboardMode.SCORERS) }

  val permissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
      if (granted) {
        viewModel.setNotificationsEnabled(true)
        viewModel.emitMessage("Уведомления о голах и начале матчей включены")
        MatchNotificationHelper.notifyMatchUpdate(
          context = context,
          notificationId = 1001,
          title = "Футбол Live: уведомления включены",
          message = "Вы получите оповещение о начале матчей и забитых голах.",
        )
      } else {
        viewModel.setNotificationsEnabled(false)
        viewModel.emitMessage("Разрешение на уведомления не выдано")
      }
    }

  val teamsMap = remember(data.teams) { data.teams.associateBy { it.id } }
  val liveCount = remember(data.matches) {
    data.matches.count { MatchStatus.safeValueOf(it.status) == MatchStatus.LIVE }
  }
  val goalsByMatch = remember(data.events) {
    data.events
      .filter { MatchEventType.safeValueOf(it.eventType) == MatchEventType.GOAL }
      .groupBy { it.matchId }
      .mapValues { (_, list) ->
        list.sortedBy { it.minute }.joinToString(", ") { "${it.playerName} (${it.minute}')" }
      }
  }

  val q = searchQuery.trim().lowercase()
  val filteredMatches = remember(data.matches, filter, q) {
    data.matches.filter { m ->
      val statusOk =
        when (filter) {
          MatchFilter.ALL -> true
          MatchFilter.LIVE -> MatchStatus.safeValueOf(m.status) == MatchStatus.LIVE
          MatchFilter.PLANNED -> MatchStatus.safeValueOf(m.status) == MatchStatus.PLANNED
          MatchFilter.FINISHED -> MatchStatus.safeValueOf(m.status) == MatchStatus.FINISHED
        }
      val searchOk =
        q.isEmpty() ||
          m.homeTeamName.lowercase().contains(q) ||
          m.awayTeamName.lowercase().contains(q) ||
          m.leagueName.lowercase().contains(q)
      statusOk && searchOk
    }
  }

  val matchingTeams = remember(data.teams, q) {
    if (q.isEmpty()) emptyList()
    else data.teams.filter { it.name.lowercase().contains(q) || it.city.lowercase().contains(q) }.take(4)
  }

  val matchingLeagues = remember(data.leagues, q) {
    if (q.isEmpty()) emptyList()
    else data.leagues.filter { it.name.lowercase().contains(q) || it.season.lowercase().contains(q) }.take(4)
  }

  val allPlayerStats = remember(data.players, data.events, data.matches) {
    viewModel.computePlayersWithStats(data.players, data.events, data.matches)
  }
  val leaderboardRows = remember(allPlayerStats, leaderboardMode) {
    when (leaderboardMode) {
      LeaderboardMode.SCORERS ->
        allPlayerStats.sortedWith(compareByDescending<com.example.data.PlayerStats> { it.goals }.thenByDescending { it.xp }).take(6)
      LeaderboardMode.XP ->
        allPlayerStats.sortedByDescending { it.xp }.take(6)
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      StadiumHeroCard(
        liveCount = liveCount,
        teamsCount = data.teams.size,
        leaguesCount = data.leagues.size,
        notificationsEnabled = notificationsEnabled,
        onToggleNotifications = {
          if (notificationsEnabled) {
            viewModel.setNotificationsEnabled(false)
            viewModel.emitMessage("Уведомления отключены")
          } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
              !MatchNotificationHelper.hasNotificationPermission(context)
            ) {
              permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
              viewModel.setNotificationsEnabled(true)
              viewModel.emitMessage("Уведомления о начале матчей включены")
              MatchNotificationHelper.notifyMatchUpdate(
                context = context,
                notificationId = 1001,
                title = "Футбол Live: уведомления включены",
                message = "Вы получите оповещение о начале матчей и забитых голах.",
              )
            }
          }
        },
      )
    }

    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Найти матч, команду или лигу...") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("match_search_input"),
        shape = MaterialTheme.shapes.medium,
      )
    }

    if (matchingTeams.isNotEmpty() || matchingLeagues.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("БЫСТРЫЙ ПОИСК", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            matchingLeagues.forEach { league ->
              Row(
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { onOpenLeague(league.id) }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = TrophyGold, modifier = Modifier.size(20.dp))
                Text(league.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("Турнир", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            matchingTeams.forEach { team ->
              Row(
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { onOpenTeam(team.id) }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                TeamLogoBadge(team = team, fallbackName = team.name, size = 28.dp)
                Text(team.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(team.city, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MatchFilter.entries.forEach { item ->
          FilterChip(
            selected = filter == item,
            onClick = { filter = item },
            label = { Text(item.label) },
            modifier = Modifier.testTag("match_filter_${item.name.lowercase()}"),
          )
        }
      }
    }

    if (filteredMatches.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Filled.SportsSoccer,
          title = "Матчей не найдено",
          subtitle = "Создай команду во вкладке «Команды», затем турнир во вкладке «Лиги» и сформируй расписание.",
        )
      }
    } else {
      items(filteredMatches, key = { it.id }) { match ->
        MatchScoreCard(
          match = match,
          homeTeam = teamsMap[match.homeTeamId],
          awayTeam = teamsMap[match.awayTeamId],
          onClick = { onOpenMatch(match.id) },
          goalSummary = goalsByMatch[match.id],
        )
      }
    }

    if (leaderboardRows.isNotEmpty()) {
      item {
        Spacer(Modifier.height(4.dp))
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = TrophyGold)
                Text(
                  text = "Лидеры игроков",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              LeaderboardMode.entries.forEach { mode ->
                FilterChip(
                  selected = leaderboardMode == mode,
                  onClick = { leaderboardMode = mode },
                  label = { Text(mode.label) },
                )
              }
            }
            leaderboardRows.forEachIndexed { idx, row ->
              val teamName = teamsMap[row.player.teamId]?.name ?: "Клуб"
              val tier = viewModel.playerTierLabel(row.xp)
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onOpenTeam(row.player.teamId) }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Text(
                    text = "${idx + 1}.",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (idx == 0) TrophyGold else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  PlayerAvatarBadge(player = row.player, size = 38.dp)
                  Column {
                    Text(
                      text = "#${row.player.jerseyNumber} ${row.player.name}",
                      style = MaterialTheme.typography.bodyLarge,
                      fontWeight = FontWeight.Medium,
                    )
                    Text(
                      text = "$teamName • $tier • Голы: ${row.goals}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      Icons.Filled.Star,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(14.dp),
                    )
                    Text(
                      text = if (leaderboardMode == LeaderboardMode.SCORERS) "${row.goals} г." else "${row.xp} XP",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

