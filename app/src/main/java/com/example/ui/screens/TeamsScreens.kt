package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CrestIcon
import com.example.data.Player
import com.example.data.PlayerPosition
import com.example.data.Team
import com.example.data.TeamStats
import com.example.data.TournamentPresets
import com.example.ui.FootballDashboardData
import com.example.ui.FootballViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MatchScoreCard
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.TeamLogoBadge
import com.example.ui.components.crestVector
import com.example.ui.components.parseColorHex
import com.example.ui.theme.TrophyGold
import com.example.util.ImageLogoHelper
import kotlinx.coroutines.launch

private val CREST_COLORS = listOf(
  "#B6F34A",
  "#38BDF8",
  "#FF4D5E",
  "#FACC15",
  "#A855F7",
  "#FB923C",
)

@Composable
fun TeamsListScreen(
  data: FootballDashboardData,
  viewModel: FootballViewModel,
  onOpenTeam: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var onlyMine by remember { mutableStateOf(false) }
  var showCreateDialog by remember { mutableStateOf(false) }
  var editingTeam by remember { mutableStateOf<Team?>(null) }

  val playersByTeam = data.playersByTeam
  val myTeam = data.myTeam
  val canCreateTeam = myTeam == null && (data.userProfile?.teamsCreated ?: 0L) == 0L

  val filteredTeams = remember(data.teams, searchQuery, onlyMine, viewModel.currentUserId) {
    data.teams.filter { team ->
      val matchesOwner = !onlyMine || team.ownerId == viewModel.currentUserId
      val q = searchQuery.trim().lowercase()
      val matchesSearch =
        q.isEmpty() ||
          team.name.lowercase().contains(q) ||
          team.city.lowercase().contains(q)
      matchesOwner && matchesSearch
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    floatingActionButton = {
      if (canCreateTeam) {
        FloatingActionButton(
          onClick = { showCreateDialog = true },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("add_team_fab"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = "Создать команду")
        }
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text(
          text = "КОМАНДЫ",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Уникальные названия • Лимит: 1 команда на аккаунт",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (myTeam != null) {
        item(key = "pinned_my_team") {
          val myRosterCount = playersByTeam[myTeam.id]?.size ?: 0
          val myStats = data.teamStatsMap[myTeam.id] ?: TeamStats()
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable { onOpenTeam(myTeam.id) }
                .testTag("pinned_my_team_card"),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              TeamLogoBadge(team = myTeam, fallbackName = myTeam.name, size = 54.dp)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "МОЯ КОМАНДА",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = myTeam.name,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${myTeam.city} • Игроков: $myRosterCount • Очки: ${myStats.points}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "Лимит: 1 команда на аккаунт • Нажми, чтобы открыть состав",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                onClick = { editingTeam = myTeam },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_my_team_pinned"),
              ) {
                Icon(Icons.Filled.Edit, contentDescription = "Редактировать команду")
              }
            }
          }
        }
      }

      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Поиск по названию или городу...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("team_search_input"),
          shape = MaterialTheme.shapes.medium,
        )
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = !onlyMine,
            onClick = { onlyMine = false },
            label = { Text("Все (${data.teams.size})") },
            modifier = Modifier.testTag("teams_filter_all"),
          )
          FilterChip(
            selected = onlyMine,
            onClick = { onlyMine = true },
            label = {
              val mineCount = if (myTeam != null) 1 else 0
              Text("Моя ($mineCount)")
            },
            modifier = Modifier.testTag("teams_filter_mine"),
          )
        }
      }

      if (filteredTeams.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.Shield,
            title = "Команды не найдены",
            subtitle =
              if (canCreateTeam) "Нажми «+», чтобы зарегистрировать свой футбольный клуб (1 раз на аккаунт)."
              else "Измени поисковый запрос или фильтр.",
          )
        }
      } else {
        items(filteredTeams, key = { it.id }) { team ->
          val rosterCount = playersByTeam[team.id]?.size ?: 0
          val stats = data.teamStatsMap[team.id] ?: TeamStats()
          val isOwner = team.ownerId == viewModel.currentUserId
          Card(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable { onOpenTeam(team.id) }
                .testTag("team_card_${team.id}"),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              TeamLogoBadge(team = team, fallbackName = team.name, size = 52.dp)
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = team.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (isOwner) {
                    Surface(
                      shape = MaterialTheme.shapes.small,
                      color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                      Text(
                        text = "Моя",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                }
                Text(
                  text = "${team.city} • Игроков: $rosterCount • Очки: ${stats.points}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (isOwner) {
                IconButton(
                  onClick = { editingTeam = team },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_team_${team.id}"),
                ) {
                  Icon(Icons.Filled.Edit, contentDescription = "Редактировать команду")
                }
              }
            }
          }
        }
      }
      item { Spacer(Modifier.height(72.dp)) }
    }
  }

  if (showCreateDialog) {
    TeamEditorDialog(
      existingTeam = null,
      ownerName = data.userProfile?.displayName ?: "Игрок",
      onDismiss = { showCreateDialog = false },
      onSave = { name, city, colorHex, icon, logoBase64, _ ->
        viewModel.createTeam(
          name = name,
          city = city,
          crestColorHex = colorHex,
          crestIcon = icon,
          logoBase64 = logoBase64,
          ownerName = data.userProfile?.displayName ?: "Игрок",
        ) {
          showCreateDialog = false
        }
      },
    )
  }

  editingTeam?.let { team ->
    TeamEditorDialog(
      existingTeam = team,
      ownerName = team.ownerName,
      onDismiss = { editingTeam = null },
      onSave = { _, city, colorHex, icon, logoBase64, clearLogo ->
        viewModel.updateTeam(
          teamId = team.id,
          city = city,
          crestColorHex = colorHex,
          crestIcon = icon,
          logoBase64 = logoBase64,
          clearLogo = clearLogo,
        ) {
          editingTeam = null
        }
      },
    )
  }
}

@Composable
fun TeamEditorDialog(
  existingTeam: Team?,
  ownerName: String,
  onDismiss: () -> Unit,
  onSave: (name: String, city: String, colorHex: String, icon: CrestIcon, logoBase64: String?, clearLogo: Boolean) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var name by remember(existingTeam) { mutableStateOf(existingTeam?.name ?: "") }
  var city by remember(existingTeam) { mutableStateOf(existingTeam?.city ?: "") }
  var colorHex by remember(existingTeam) { mutableStateOf(existingTeam?.crestColorHex ?: CREST_COLORS.first()) }
  var crestIcon by remember(existingTeam) {
    mutableStateOf(CrestIcon.safeValueOf(existingTeam?.crestIcon ?: CrestIcon.SHIELD.name))
  }
  var logoBase64 by remember(existingTeam) { mutableStateOf(existingTeam?.logoBase64) }
  var clearLogo by remember { mutableStateOf(false) }
  var logoError by remember { mutableStateOf<String?>(null) }
  var isEncoding by remember { mutableStateOf(false) }

  val photoPicker =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
      if (uri != null) {
        isEncoding = true
        logoError = null
        scope.launch {
          val encoded = ImageLogoHelper.encodeUriToBase64Async(context, uri)
          isEncoding = false
          if (encoded != null) {
            logoBase64 = encoded
            clearLogo = false
          } else {
            logoError = "Не удалось сжать выбранное изображение"
          }
        }
      }
    }

  val previewBitmap by produceState(
    initialValue = ImageLogoHelper.getCachedBitmap(logoBase64),
    key1 = logoBase64,
  ) {
    value =
      if (!logoBase64.isNullOrBlank()) {
        ImageLogoHelper.getCachedBitmap(logoBase64) ?: ImageLogoHelper.decodeBase64Async(logoBase64)
      } else {
        null
      }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (existingTeam == null) "Новая команда" else "Настройки клуба",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { if (existingTeam == null) name = it },
          enabled = existingTeam == null,
          label = { Text("Название команды") },
          supportingText = {
            Text(
              if (existingTeam == null) "Уникально • Можно создать только 1 команду"
              else "Уникальное имя команды зафиксировано"
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("team_name_input"),
        )

        OutlinedTextField(
          value = city,
          onValueChange = { city = it },
          label = { Text("Город") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("team_city_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = city.trim() == TournamentPresets.DEFAULT_CITY,
            onClick = { city = TournamentPresets.DEFAULT_CITY },
            label = { Text(TournamentPresets.DEFAULT_CITY) },
            modifier = Modifier.testTag("team_city_preset_vahdat"),
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(parseColorHex(colorHex).copy(alpha = 0.2f))
                .border(2.dp, parseColorHex(colorHex), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            val bmp = previewBitmap
            when {
              isEncoding -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
              bmp != null -> {
                Image(
                  bitmap = bmp,
                  contentDescription = stringResource(R.string.cd_team_logo),
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
              }
              else -> {
                Icon(
                  imageVector = crestVector(crestIcon),
                  contentDescription = null,
                  tint = parseColorHex(colorHex),
                  modifier = Modifier.size(30.dp),
                )
              }
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(
              onClick = {
                photoPicker.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              enabled = !isEncoding,
              modifier = Modifier.testTag("pick_team_logo_button"),
            ) {
              Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (isEncoding) "Сжатие..." else "Лого из галереи")
            }
            if (logoBase64 != null && !isEncoding) {
              TextButton(
                onClick = {
                  logoBase64 = null
                  clearLogo = true
                },
              ) {
                Text("Убрать фото")
              }
            }
          }
        }
        if (!logoError.isNullOrBlank()) {
          Text(logoError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        Text("Цвет щита", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          CREST_COLORS.forEach { hex ->
            val color = parseColorHex(hex)
            val selected = colorHex == hex
            Box(
              modifier =
                Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(color)
                  .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) Color.White else Color.Transparent,
                    shape = CircleShape,
                  )
                  .clickable { colorHex = hex }
            )
          }
        }

        Text("Эмблема (если без фото)", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CrestIcon.entries.forEach { icon ->
            FilterChip(
              selected = crestIcon == icon,
              onClick = { crestIcon = icon },
              label = { Text(icon.labelRu) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(name, city, colorHex, crestIcon, logoBase64, clearLogo) },
        enabled = !isEncoding && name.trim().length >= 2 && city.trim().isNotEmpty(),
        modifier = Modifier.testTag("save_team_button"),
      ) {
        Text(if (existingTeam == null) "Создать" else "Сохранить")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Отмена") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamDetailScreen(
  teamId: String,
  data: FootballDashboardData,
  viewModel: FootballViewModel,
  onBack: () -> Unit,
  onOpenMatch: (String) -> Unit,
) {
  val team = data.teamsMap[teamId]
  if (team == null) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("Команда") },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
          },
        )
      }
    ) { padding ->
      Box(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
        EmptyStateCard(Icons.Filled.Shield, "Команда не найдена", "Возможно, она была удалена владельцем.")
      }
    }
    return
  }

  val isOwner = team.ownerId == viewModel.currentUserId
  val teamsMap = data.teamsMap
  val playerStats = remember(data.allPlayerStats, teamId) {
    data.allPlayerStats.filter { it.player.teamId == teamId }
  }
  val teamStats = data.teamStatsMap[teamId] ?: TeamStats()
  val teamMatches = remember(teamId, data.matches) {
    data.matches.filter { it.homeTeamId == teamId || it.awayTeamId == teamId }
  }

  var showPlayerDialog by remember { mutableStateOf(false) }
  var editingPlayer by remember { mutableStateOf<Player?>(null) }
  var confirmDeleteTeam by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(team.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("team_detail_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
          }
        },
        actions = {
          if (isOwner) {
            IconButton(
              onClick = { confirmDeleteTeam = true },
              modifier = Modifier.testTag("delete_team_button"),
            ) {
              Icon(Icons.Filled.Delete, contentDescription = "Удалить команду", tint = MaterialTheme.colorScheme.error)
            }
          }
        },
      )
    },
    floatingActionButton = {
      if (isOwner) {
        FloatingActionButton(
          onClick = { showPlayerDialog = true },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("add_player_fab"),
        ) {
          Icon(Icons.Filled.PersonAdd, contentDescription = "Добавить игрока")
        }
      }
    },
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
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              TeamLogoBadge(team = team, fallbackName = team.name, size = 68.dp)
              Column(modifier = Modifier.weight(1f)) {
                Text(team.name, style = MaterialTheme.typography.headlineMedium)
                Text(
                  text = "${team.city} • Владелец: ${team.ownerName}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                  Text(
                    text = "Клубный опыт: ${teamStats.xp} XP",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              StatMiniBox("Матчи", teamStats.played.toString(), Modifier.weight(1f))
              StatMiniBox("Победы", teamStats.wins.toString(), Modifier.weight(1f))
              StatMiniBox("Ничьи", teamStats.draws.toString(), Modifier.weight(1f))
              StatMiniBox("Голы", "${teamStats.goalsFor}:${teamStats.goalsAgainst}", Modifier.weight(1f))
              StatMiniBox("Очки", teamStats.points.toString(), Modifier.weight(1f))
            }
          }
        }
      }

      val teamTopScorer = playerStats.filter { it.goals > 0 }.maxByOrNull { it.goals }
      if (teamTopScorer != null) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              PlayerAvatarBadge(player = teamTopScorer.player, size = 40.dp)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "ЛУЧШИЙ БОМБАРДИР КЛУБА",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "#${teamTopScorer.player.jerseyNumber} ${teamTopScorer.player.name} — ${teamTopScorer.goals} г.",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              Icon(Icons.Filled.Star, contentDescription = null, tint = TrophyGold)
            }
          }
        }
      }

      item {
        Text("СОСТАВ КОМАНДЫ (${playerStats.size})", style = MaterialTheme.typography.titleLarge)
      }

      if (playerStats.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.PersonAdd,
            title = "Состав пока пуст",
            subtitle = if (isOwner) "Нажми кнопку справа внизу, чтобы добавить игроков с фото." else "Владелец ещё не добавил игроков.",
          )
        }
      } else {
        items(playerStats, key = { it.player.id }) { row ->
          val pos = PlayerPosition.safeValueOf(row.player.position)
          val tierLabel = viewModel.playerTierLabel(row.xp)
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              PlayerAvatarBadge(player = row.player, size = 44.dp)
              Column(modifier = Modifier.weight(1f)) {
                Text("#${row.player.jerseyNumber} ${row.player.name}", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "${pos.labelRu} • Рет ${row.player.rating} • Голы: ${row.goals} • ЖК: ${row.yellowCards} • КК: ${row.redCards}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  Icon(Icons.Filled.Star, contentDescription = null, tint = TrophyGold, modifier = Modifier.size(13.dp))
                  Text("${row.xp} XP • $tierLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
              }
              if (isOwner) {
                IconButton(onClick = { editingPlayer = row.player }) {
                  Icon(Icons.Filled.Edit, contentDescription = "Изменить игрока")
                }
                IconButton(onClick = { viewModel.deletePlayer(row.player.id) }) {
                  Icon(Icons.Filled.Delete, contentDescription = "Удалить игрока", tint = MaterialTheme.colorScheme.error)
                }
              }
            }
          }
        }
      }

      item {
        Text("ИСТОРИЯ МАТЧЕЙ (${teamMatches.size})", style = MaterialTheme.typography.titleLarge)
      }

      if (teamMatches.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.Shield,
            title = "Матчей пока нет",
            subtitle = "Когда команда попадёт в расписание турнира, матчи появятся здесь.",
          )
        }
      } else {
        items(teamMatches, key = { it.id }) { m ->
          MatchScoreCard(
            match = m,
            homeTeam = teamsMap[m.homeTeamId],
            awayTeam = teamsMap[m.awayTeamId],
            goalSummary = data.goalsByMatch[m.id],
            onClick = { onOpenMatch(m.id) },
          )
        }
      }
      item { Spacer(Modifier.height(72.dp)) }
    }
  }

  if (showPlayerDialog) {
    PlayerEditorDialog(
      existingPlayer = null,
      onDismiss = { showPlayerDialog = false },
      onSave = { name, number, pos, rating, photoBase64, _ ->
        viewModel.addPlayer(teamId, name, number, pos, rating, photoBase64) {
          showPlayerDialog = false
        }
      },
    )
  }

  editingPlayer?.let { player ->
    PlayerEditorDialog(
      existingPlayer = player,
      onDismiss = { editingPlayer = null },
      onSave = { name, number, pos, rating, photoBase64, clearPhoto ->
        viewModel.updatePlayer(player.id, name, number, pos, rating, photoBase64, clearPhoto) {
          editingPlayer = null
        }
      },
    )
  }

  if (confirmDeleteTeam) {
    AlertDialog(
      onDismissRequest = { confirmDeleteTeam = false },
      title = { Text("Удалить команду?") },
      text = { Text("Команда «${team.name}» будет удалена, а её название станет свободным.") },
      confirmButton = {
        Button(
          onClick = {
            viewModel.deleteTeam(team.id) {
              confirmDeleteTeam = false
              onBack()
            }
          }
        ) { Text("Удалить") }
      },
      dismissButton = {
        TextButton(onClick = { confirmDeleteTeam = false }) { Text("Отмена") }
      },
    )
  }
}

@Composable
private fun StatMiniBox(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun PlayerEditorDialog(
  existingPlayer: Player?,
  onDismiss: () -> Unit,
  onSave: (name: String, jerseyNumber: Int, position: PlayerPosition, rating: Int, photoBase64: String?, clearPhoto: Boolean) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var name by remember(existingPlayer) { mutableStateOf(existingPlayer?.name ?: "") }
  var numberText by remember(existingPlayer) { mutableStateOf((existingPlayer?.jerseyNumber ?: 10L).toString()) }
  var ratingText by remember(existingPlayer) { mutableStateOf((existingPlayer?.rating ?: 78L).toString()) }
  var position by remember(existingPlayer) {
    mutableStateOf(PlayerPosition.safeValueOf(existingPlayer?.position ?: PlayerPosition.FWD.name))
  }
  var photoBase64 by remember(existingPlayer) { mutableStateOf(existingPlayer?.photoBase64) }
  var clearPhoto by remember { mutableStateOf(false) }
  var photoError by remember { mutableStateOf<String?>(null) }
  var isEncoding by remember { mutableStateOf(false) }

  val photoPicker =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
      if (uri != null) {
        isEncoding = true
        photoError = null
        scope.launch {
          val encoded = ImageLogoHelper.encodeUriToBase64Async(context, uri)
          isEncoding = false
          if (encoded != null) {
            photoBase64 = encoded
            clearPhoto = false
          } else {
            photoError = "Не удалось сжать фото игрока"
          }
        }
      }
    }

  val previewBitmap by produceState(
    initialValue = ImageLogoHelper.getCachedBitmap(photoBase64),
    key1 = photoBase64,
  ) {
    value =
      if (!photoBase64.isNullOrBlank()) {
        ImageLogoHelper.getCachedBitmap(photoBase64) ?: ImageLogoHelper.decodeBase64Async(photoBase64)
      } else {
        null
      }
  }
  val parsedNumber = numberText.toIntOrNull()
  val parsedRating = ratingText.toIntOrNull()
  val valid = !isEncoding && name.trim().length >= 2 && parsedNumber != null && parsedNumber in 1..99 && parsedRating != null && parsedRating in 50..99

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existingPlayer == null) "Новый игрок" else "Редактировать игрока") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            val bmp = previewBitmap
            when {
              isEncoding -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
              bmp != null -> {
                Image(
                  bitmap = bmp,
                  contentDescription = stringResource(R.string.cd_player_photo),
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
              }
              else -> {
                Text(
                  text = (parsedNumber ?: 10).toString(),
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(
              onClick = {
                photoPicker.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              enabled = !isEncoding,
              modifier = Modifier.testTag("pick_player_photo_button"),
            ) {
              Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (isEncoding) "Сжатие..." else "Фото игрока")
            }
            if (photoBase64 != null && !isEncoding) {
              TextButton(
                onClick = {
                  photoBase64 = null
                  clearPhoto = true
                },
              ) {
                Text("Убрать фото")
              }
            }
          }
        }
        if (!photoError.isNullOrBlank()) {
          Text(photoError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Имя игрока") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("player_name_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = numberText,
            onValueChange = { if (it.length <= 2) numberText = it.filter(Char::isDigit) },
            label = { Text("Номер (1-99)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("player_number_input"),
          )
          OutlinedTextField(
            value = ratingText,
            onValueChange = { if (it.length <= 2) ratingText = it.filter(Char::isDigit) },
            label = { Text("Рейтинг (50-99)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("player_rating_input"),
          )
        }
        Text("Позиция", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PlayerPosition.entries.forEach { pos ->
            FilterChip(
              selected = position == pos,
              onClick = { position = pos },
              label = { Text("${pos.shortRu} (${pos.labelRu})") },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(name, parsedNumber!!, position, parsedRating!!, photoBase64, clearPhoto) },
        enabled = valid,
        modifier = Modifier.testTag("save_player_button"),
      ) { Text("Сохранить") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
  )
}
