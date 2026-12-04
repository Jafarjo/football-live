package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Square
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.signOut
import com.example.data.CupStage
import com.example.data.FootballMatch
import com.example.data.LeagueFormat
import com.example.data.MatchComment
import com.example.data.MatchEventType
import com.example.data.MatchStatus
import com.example.data.Player
import com.example.data.TournamentPresets
import com.example.ui.FootballDashboardData
import com.example.ui.FootballViewModel
import com.example.ui.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveBadge
import com.example.ui.components.MatchScheduleMetaRow
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.TeamLogoBadge
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.TrophyGold
import com.example.util.MatchNotificationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailScreen(
  matchId: String,
  data: FootballDashboardData,
  viewModel: FootballViewModel,
  onBack: () -> Unit,
  onOpenTeam: (String) -> Unit,
) {
  DisposableEffect(matchId) {
    viewModel.setActiveMatchForComments(matchId)
    onDispose { viewModel.setActiveMatchForComments(null) }
  }

  val context = LocalContext.current
  val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
  val permissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
      if (granted) {
        viewModel.setNotificationsEnabled(true)
        viewModel.emitMessage("Уведомления о начале матча и голах включены")
      } else {
        viewModel.setNotificationsEnabled(false)
        viewModel.emitMessage("Разрешение на уведомления не выдано")
      }
    }

  val commentsState by viewModel.activeMatchComments.collectAsStateWithLifecycle()
  val match = data.matches.firstOrNull { it.id == matchId }

  if (match == null) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("Матч") },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
          },
        )
      }
    ) { padding ->
      Box(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
        EmptyStateCard(Icons.Filled.SportsSoccer, "Матч не найден", "Возможно, он был удалён.")
      }
    }
    return
  }

  val teamsMap = data.teamsMap
  val playersMap = data.playersMap
  val homeTeam = teamsMap[match.homeTeamId]
  val awayTeam = teamsMap[match.awayTeamId]
  val league = data.leagues.firstOrNull { it.id == match.leagueId }
  val isCupMatch = league != null && LeagueFormat.safeValueOf(league.format) == LeagueFormat.CUP
  val leagueMatches = remember(data.matches, match.leagueId) {
    data.matches.filter { it.leagueId == match.leagueId }
  }
  val matchEvents = remember(data.events, matchId) {
    data.events.filter { it.matchId == matchId }.sortedBy { it.minute }
  }
  val isOrganizer = match.leagueOwnerId == viewModel.currentUserId
  val status = MatchStatus.safeValueOf(match.status)

  var pendingEventType by remember { mutableStateOf<MatchEventType?>(null) }
  var showPenaltyDialog by remember { mutableStateOf(false) }
  var showScheduleDialog by remember { mutableStateOf(false) }
  var commentInput by remember { mutableStateOf("") }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("${match.leagueName} • ${match.roundLabel}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("match_detail_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
          }
        },
        actions = {
          IconButton(
            onClick = {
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
                  viewModel.emitMessage("Уведомления о начале матча и голах включены")
                }
              }
            },
            modifier = Modifier.testTag("match_detail_notify_button"),
          ) {
            Icon(
              imageVector =
                if (notificationsEnabled) Icons.Filled.NotificationsActive
                else Icons.Filled.NotificationsOff,
              contentDescription = stringResource(R.string.cd_notifications),
              tint =
                if (notificationsEnabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          border = BorderStroke(
            1.5.dp,
            if (status == MatchStatus.LIVE) LiveCoral.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
          ),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            when (status) {
              MatchStatus.LIVE -> LiveBadge(minute = match.minute)
              MatchStatus.PLANNED -> Text("ОЖИДАЕТСЯ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
              MatchStatus.FINISHED -> Text("МАТЧ ЗАВЕРШЁН", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(
                modifier = Modifier.weight(1f).clickable { onOpenTeam(match.homeTeamId) },
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                TeamLogoBadge(team = homeTeam, fallbackName = match.homeTeamName, size = 62.dp)
                Spacer(Modifier.height(6.dp))
                Text(
                  text = match.homeTeamName,
                  style = MaterialTheme.typography.titleMedium,
                  textAlign = TextAlign.Center,
                )
              }

              Text(
                text =
                  if (status == MatchStatus.PLANNED) "VS"
                  else "${match.homeScore} : ${match.awayScore}",
                style = MaterialTheme.typography.displayLarge,
                color = if (status == MatchStatus.LIVE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp),
              )

              Column(
                modifier = Modifier.weight(1f).clickable { onOpenTeam(match.awayTeamId) },
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                TeamLogoBadge(team = awayTeam, fallbackName = match.awayTeamName, size = 62.dp)
                Spacer(Modifier.height(6.dp))
                Text(
                  text = match.awayTeamName,
                  style = MaterialTheme.typography.titleMedium,
                  textAlign = TextAlign.Center,
                )
              }
            }

            if (!match.matchDate.isNullOrBlank() || !match.matchTime.isNullOrBlank() || !match.stadium.isNullOrBlank()) {
              MatchScheduleMetaRow(
                matchDate = match.matchDate,
                matchTime = match.matchTime,
                stadium = match.stadium,
              )
            }

            if (!match.penaltyWinnerTeamId.isNullOrBlank()) {
              val penWinner =
                if (match.penaltyWinnerTeamId == match.homeTeamId) match.homeTeamName else match.awayTeamName
              Text(
                text = "Победитель по пенальти: $penWinner",
                style = MaterialTheme.typography.labelLarge,
                color = TrophyGold,
              )
            }
          }
        }
      }

      if (isOrganizer && status != MatchStatus.FINISHED) {
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text("ПАНЕЛЬ ОРГАНИЗАТОРА", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
              OutlinedButton(
                onClick = { showScheduleDialog = true },
                modifier = Modifier.fillMaxWidth().testTag("edit_match_schedule_button"),
              ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Дата / время / стадион")
              }
              if (status == MatchStatus.PLANNED) {
                Button(
                  onClick = { viewModel.startMatch(match.id) },
                  modifier = Modifier.fillMaxWidth().testTag("start_match_button"),
                ) {
                  Icon(Icons.Filled.PlayArrow, contentDescription = null)
                  Spacer(Modifier.width(6.dp))
                  Text("Начать матч (LIVE)")
                }
              } else if (status == MatchStatus.LIVE) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Минута: ${match.minute}'", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                  OutlinedButton(onClick = { viewModel.updateMatchMinute(match.id, (match.minute + 5).toInt()) }) {
                    Text("+5'")
                  }
                  OutlinedButton(onClick = { viewModel.updateMatchMinute(match.id, 45) }) {
                    Text("45'")
                  }
                  OutlinedButton(onClick = { viewModel.updateMatchMinute(match.id, 90) }) {
                    Text("90'")
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Button(
                    onClick = { pendingEventType = MatchEventType.GOAL },
                    modifier = Modifier.testTag("record_goal_button"),
                  ) {
                    Icon(Icons.Filled.SportsSoccer, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("+ Гол")
                  }
                  OutlinedButton(
                    onClick = { pendingEventType = MatchEventType.YELLOW_CARD },
                    modifier = Modifier.testTag("record_yellow_button"),
                  ) {
                    Icon(Icons.Filled.Square, contentDescription = null, tint = TrophyGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Жёлтая")
                  }
                  OutlinedButton(
                    onClick = { pendingEventType = MatchEventType.RED_CARD },
                    modifier = Modifier.testTag("record_red_button"),
                  ) {
                    Icon(Icons.Filled.Square, contentDescription = null, tint = LiveCoral, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Красная")
                  }
                  OutlinedButton(
                    onClick = { pendingEventType = MatchEventType.SUBSTITUTION },
                    modifier = Modifier.testTag("record_sub_button"),
                  ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Замена")
                  }
                }

                Button(
                  onClick = {
                    val isCupTie =
                      league != null &&
                        LeagueFormat.safeValueOf(league.format) == LeagueFormat.CUP &&
                        match.homeScore == match.awayScore
                    if (isCupTie) {
                      showPenaltyDialog = true
                    } else {
                      viewModel.finishMatch(match, league, leagueMatches, null)
                    }
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = LiveCoral, contentColor = Color.White),
                  modifier = Modifier.fillMaxWidth().testTag("finish_match_button"),
                ) {
                  Icon(Icons.Filled.CheckCircle, contentDescription = null)
                  Spacer(Modifier.width(6.dp))
                  Text("Завершить матч")
                }
              }
            }
          }
        }
      }

      item {
        Text("ХРОНОЛОГИЯ МАТЧА (${matchEvents.size})", style = MaterialTheme.typography.titleLarge)
      }

      if (matchEvents.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.SportsSoccer,
            title = "Событий пока нет",
            subtitle = "Голы, карточки и замены появятся здесь в реальном времени.",
          )
        }
      } else {
        items(matchEvents, key = { it.id }) { ev ->
          val type = MatchEventType.safeValueOf(ev.eventType)
          val evPlayer = playersMap[ev.playerId]
          val accent =
            when (type) {
              MatchEventType.GOAL -> MaterialTheme.colorScheme.primary
              MatchEventType.YELLOW_CARD -> TrophyGold
              MatchEventType.RED_CARD -> LiveCoral
              MatchEventType.SUBSTITUTION -> MaterialTheme.colorScheme.secondary
            }
          Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "${ev.minute}'",
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
              )
              if (evPlayer != null) {
                PlayerAvatarBadge(player = evPlayer, size = 34.dp)
              } else {
                Icon(
                  imageVector =
                    when (type) {
                      MatchEventType.GOAL -> Icons.Filled.SportsSoccer
                      MatchEventType.YELLOW_CARD, MatchEventType.RED_CARD -> Icons.Filled.Square
                      MatchEventType.SUBSTITUTION -> Icons.Filled.SwapHoriz
                    },
                  contentDescription = type.labelRu,
                  tint = accent,
                  modifier = Modifier.size(20.dp),
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                val desc =
                  if (type == MatchEventType.SUBSTITUTION && !ev.secondaryPlayerName.isNullOrBlank()) {
                    "${ev.playerName} ⇄ ${ev.secondaryPlayerName}"
                  } else {
                    ev.playerName
                  }
                Text(desc, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text("${type.labelRu} • ${ev.teamName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }

      item {
        Text("ЧАТ БОЛЕЛЬЩИКОВ", style = MaterialTheme.typography.titleLarge)
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = commentInput,
            onValueChange = { if (it.length <= 300) commentInput = it },
            placeholder = { Text("Написать комментарий к матчу...") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("match_comment_input"),
          )
          IconButton(
            onClick = {
              if (commentInput.isNotBlank()) {
                viewModel.sendComment(
                  matchId = matchId,
                  authorName = data.userProfile?.displayName ?: "Болельщик",
                  message = commentInput,
                )
                commentInput = ""
              }
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("send_comment_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Отправить", tint = MaterialTheme.colorScheme.primary)
          }
        }
      }

      when (val cs = commentsState) {
        UiState.Loading -> {}
        is UiState.Error -> {
          item { Text(cs.message, color = MaterialTheme.colorScheme.error) }
        }
        is UiState.Success -> {
          if (cs.data.isEmpty()) {
            item {
              Text(
                text = "Пока нет сообщений — поддержи свою команду первым!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            items(cs.data, key = { it.id }) { cmt ->
              CommentCard(
                comment = cmt,
                isMine = cmt.authorId == viewModel.currentUserId,
                onDelete = { viewModel.deleteComment(cmt.id) },
              )
            }
          }
        }
      }

      item { Spacer(Modifier.height(24.dp)) }
    }
  }

  pendingEventType?.let { type ->
    RecordEventDialog(
      match = match,
      eventType = type,
      homePlayers = data.playersByTeam[match.homeTeamId].orEmpty(),
      awayPlayers = data.playersByTeam[match.awayTeamId].orEmpty(),
      onDismiss = { pendingEventType = null },
      onSave = { teamId, teamName, playerId, playerName, secondaryName, minute ->
        viewModel.recordMatchEvent(
          match = match,
          teamId = teamId,
          teamName = teamName,
          playerId = playerId,
          playerName = playerName,
          secondaryPlayerName = secondaryName,
          eventType = type,
          minute = minute,
        )
        pendingEventType = null
      },
    )
  }

  if (showPenaltyDialog) {
    AlertDialog(
      onDismissRequest = { showPenaltyDialog = false },
      title = { Text("Победитель по пенальти") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Основное время завершилось вничью (${match.homeScore}:${match.awayScore}). Кто прошёл дальше в сетке кубка?")
          Button(
            onClick = {
              viewModel.finishMatch(match, league, leagueMatches, match.homeTeamId)
              showPenaltyDialog = false
            },
            modifier = Modifier.fillMaxWidth(),
          ) { Text(match.homeTeamName) }
          Button(
            onClick = {
              viewModel.finishMatch(match, league, leagueMatches, match.awayTeamId)
              showPenaltyDialog = false
            },
            modifier = Modifier.fillMaxWidth(),
          ) { Text(match.awayTeamName) }
        }
      },
      confirmButton = {},
      dismissButton = { TextButton(onClick = { showPenaltyDialog = false }) { Text("Отмена") } },
    )
  }

  if (showScheduleDialog) {
    var dateInput by remember(match.id) { mutableStateOf(match.matchDate ?: "") }
    var timeInput by remember(match.id) { mutableStateOf(match.matchTime ?: "") }
    var stadiumInput by remember(match.id) { mutableStateOf(match.stadium ?: "") }
    var roundNumInput by remember(match.id) { mutableStateOf(match.roundNumber.toInt()) }
    var roundLabelInput by remember(match.id) { mutableStateOf(match.roundLabel) }

    AlertDialog(
      onDismissRequest = { showScheduleDialog = false },
      title = { Text("Дата, время и стадион") },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (isCupMatch) {
            Text("Стадия кубка", style = MaterialTheme.typography.labelLarge)
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              CupStage.entries.forEach { st ->
                FilterChip(
                  selected = roundNumInput == st.roundNumber,
                  onClick = {
                    roundNumInput = st.roundNumber
                    roundLabelInput = st.labelRu
                  },
                  label = { Text(st.shortLabel) },
                )
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = dateInput,
              onValueChange = { if (it.length <= 20) dateInput = it },
              label = { Text("Дата") },
              placeholder = { Text("15.12.2026") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("edit_schedule_date_input"),
            )
            OutlinedTextField(
              value = timeInput,
              onValueChange = { if (it.length <= 10) timeInput = it },
              label = { Text("Время") },
              placeholder = { Text("15:00") },
              singleLine = true,
              modifier = Modifier.weight(0.8f).testTag("edit_schedule_time_input"),
            )
          }
          OutlinedTextField(
            value = stadiumInput,
            onValueChange = { if (it.length <= 60) stadiumInput = it },
            label = { Text("Стадион") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_schedule_stadium_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            TournamentPresets.STADIUM_SUGGESTIONS.forEach { s ->
              FilterChip(
                selected = stadiumInput.trim() == s,
                onClick = { stadiumInput = s },
                label = { Text(s, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.updateMatchSchedule(
              matchId = match.id,
              matchDate = dateInput.trim().takeIf { it.isNotEmpty() },
              matchTime = timeInput.trim().takeIf { it.isNotEmpty() },
              stadium = stadiumInput.trim().takeIf { it.isNotEmpty() },
              roundNumber = if (isCupMatch) roundNumInput else null,
              roundLabel = if (isCupMatch) roundLabelInput else null,
            ) {
              showScheduleDialog = false
            }
          },
          modifier = Modifier.testTag("save_match_schedule_button"),
        ) { Text("Сохранить") }
      },
      dismissButton = { TextButton(onClick = { showScheduleDialog = false }) { Text("Отмена") } },
    )
  }
}

@Composable
private fun CommentCard(
  comment: MatchComment,
  isMine: Boolean,
  onDelete: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = comment.authorName,
          style = MaterialTheme.typography.labelLarge,
          color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
        )
        Text(comment.message, style = MaterialTheme.typography.bodyLarge)
      }
      if (isMine) {
        IconButton(onClick = onDelete) {
          Icon(Icons.Filled.Delete, contentDescription = "Удалить сообщение", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
  }
}

@Composable
private fun RecordEventDialog(
  match: FootballMatch,
  eventType: MatchEventType,
  homePlayers: List<Player>,
  awayPlayers: List<Player>,
  onDismiss: () -> Unit,
  onSave: (teamId: String, teamName: String, playerId: String, playerName: String, secondaryName: String?, minute: Int) -> Unit,
) {
  var isHome by remember { mutableStateOf(true) }
  val activePlayers = if (isHome) homePlayers else awayPlayers
  var selectedPlayer by remember(isHome, activePlayers) { mutableStateOf(activePlayers.firstOrNull()) }
  var customPlayerName by remember { mutableStateOf("") }
  var secondaryPlayerName by remember { mutableStateOf("") }
  var minuteText by remember { mutableStateOf(maxOf(1L, match.minute).toString()) }

  val minuteVal = minuteText.toIntOrNull()?.coerceIn(1, 130) ?: 1
  val resolvedName = selectedPlayer?.name ?: customPlayerName.trim()

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("${eventType.labelRu} в матче") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Команда", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = isHome,
            onClick = { isHome = true },
            label = { Text(match.homeTeamName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.weight(1f),
          )
          FilterChip(
            selected = !isHome,
            onClick = { isHome = false },
            label = { Text(match.awayTeamName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.weight(1f),
          )
        }

        if (activePlayers.isNotEmpty()) {
          Text(
            text = if (eventType == MatchEventType.SUBSTITUTION) "Вышел на поле (из состава)" else "Выбрать из состава",
            style = MaterialTheme.typography.labelLarge,
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            activePlayers.forEach { p ->
              FilterChip(
                selected = selectedPlayer?.id == p.id,
                onClick = { selectedPlayer = p },
                leadingIcon = { PlayerAvatarBadge(player = p, size = 22.dp) },
                label = { Text("#${p.jerseyNumber} ${p.name}") },
              )
            }
          }
        }

        if (selectedPlayer == null) {
          OutlinedTextField(
            value = customPlayerName,
            onValueChange = { customPlayerName = it },
            label = { Text("Имя игрока") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("event_player_input"),
          )
        }

        if (eventType == MatchEventType.SUBSTITUTION) {
          val subOutCandidates = activePlayers.filter { it.id != selectedPlayer?.id }
          if (subOutCandidates.isNotEmpty()) {
            Text("Ушёл с поля (быстрый выбор)", style = MaterialTheme.typography.labelLarge)
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              subOutCandidates.forEach { p ->
                FilterChip(
                  selected = secondaryPlayerName == p.name,
                  onClick = { secondaryPlayerName = p.name },
                  leadingIcon = { PlayerAvatarBadge(player = p, size = 22.dp) },
                  label = { Text("#${p.jerseyNumber} ${p.name}") },
                )
              }
            }
          }
          OutlinedTextField(
            value = secondaryPlayerName,
            onValueChange = { secondaryPlayerName = it },
            label = { Text("Ушёл с поля (имя)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        OutlinedTextField(
          value = minuteText,
          onValueChange = { if (it.length <= 3) minuteText = it.filter(Char::isDigit) },
          label = { Text("Минута (1-130)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            if (isHome) match.homeTeamId else match.awayTeamId,
            if (isHome) match.homeTeamName else match.awayTeamName,
            selectedPlayer?.id ?: "",
            resolvedName.ifBlank { "Игрок" },
            secondaryPlayerName.takeIf { it.isNotBlank() },
            minuteVal,
          )
        },
        enabled = resolvedName.isNotBlank(),
        modifier = Modifier.testTag("confirm_event_button"),
      ) { Text("Записать") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
  )
}

@Composable
fun ProfileScreen(
  data: FootballDashboardData,
  viewModel: FootballViewModel,
  onOpenTeam: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val profile = data.userProfile
  val xp = profile?.xp ?: 100L
  val level = profile?.level ?: 1L
  val xpProgress = ((xp % 150L) / 150f).coerceIn(0f, 1f)
  val myTeams = remember(data.teams, viewModel.currentUserId) {
    data.teams.filter { it.ownerId == viewModel.currentUserId }
  }
  val myLeagues = remember(data.leagues, viewModel.currentUserId) {
    data.leagues.filter { it.ownerId == viewModel.currentUserId }
  }

  var showEditNameDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text("ПРОФИЛЬ МЕНЕДЖЕРА", style = MaterialTheme.typography.headlineMedium)
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = profile?.displayName ?: "Футбольный менеджер",
                style = MaterialTheme.typography.titleLarge,
              )
              Text(
                text = "Уровень $level • $xp XP",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            IconButton(
              onClick = { showEditNameDialog = true },
              modifier = Modifier.testTag("edit_profile_name_button"),
            ) {
              Icon(Icons.Filled.Edit, contentDescription = "Изменить имя")
            }
          }

          LinearProgressIndicator(
            progress = { xpProgress },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              modifier = Modifier.weight(1f),
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.surface,
            ) {
              Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(myTeams.size.toString(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Text("Мои команды", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            Surface(
              modifier = Modifier.weight(1f),
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.surface,
            ) {
              Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(myLeagues.size.toString(), style = MaterialTheme.typography.titleLarge, color = TrophyGold)
                Text("Мои турниры", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }

    if (myTeams.isNotEmpty()) {
      item {
        Text("МОИ КЛУБЫ", style = MaterialTheme.typography.titleLarge)
      }
      items(myTeams, key = { it.id }) { team ->
        Card(
          modifier = Modifier.fillMaxWidth().clickable { onOpenTeam(team.id) },
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            TeamLogoBadge(team = team, fallbackName = team.name, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(team.name, style = MaterialTheme.typography.titleMedium)
              Text(team.city, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }

    item {
      Spacer(Modifier.height(8.dp))
      OutlinedButton(
        onClick = { signOut(credentialManager, scope) },
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = LiveCoral),
        border = BorderStroke(1.dp, LiveCoral.copy(alpha = 0.6f)),
      ) {
        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Выйти из аккаунта")
      }
    }
  }

  if (showEditNameDialog) {
    var nameInput by remember { mutableStateOf(profile?.displayName ?: "") }
    AlertDialog(
      onDismissRequest = { showEditNameDialog = false },
      title = { Text("Имя профиля") },
      text = {
        OutlinedTextField(
          value = nameInput,
          onValueChange = { nameInput = it },
          label = { Text("Отображаемое имя") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.updateDisplayName(nameInput)
            showEditNameDialog = false
          },
          enabled = nameInput.trim().isNotEmpty(),
        ) { Text("Сохранить") }
      },
      dismissButton = {
        TextButton(onClick = { showEditNameDialog = false }) { Text("Отмена") }
      },
    )
  }
}
