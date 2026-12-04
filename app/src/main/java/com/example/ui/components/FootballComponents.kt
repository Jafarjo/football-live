package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CrestIcon
import com.example.data.FootballMatch
import com.example.data.MatchStatus
import com.example.data.Player
import com.example.data.Team
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.PitchLime
import com.example.ui.theme.TrophyGold
import com.example.util.ImageLogoHelper

fun parseColorHex(hex: String, fallback: Color = PitchLime): Color =
  try {
    Color(android.graphics.Color.parseColor(hex))
  } catch (_: Exception) {
    fallback
  }

fun crestVector(icon: CrestIcon): ImageVector =
  when (icon) {
    CrestIcon.SHIELD -> Icons.Filled.Shield
    CrestIcon.TROPHY -> Icons.Filled.EmojiEvents
    CrestIcon.STAR -> Icons.Filled.Star
    CrestIcon.BOLT -> Icons.Filled.Bolt
    CrestIcon.FLAME -> Icons.Filled.LocalFireDepartment
    CrestIcon.CROWN -> Icons.Filled.WorkspacePremium
    CrestIcon.BALL -> Icons.Filled.SportsSoccer
  }

@Composable
fun TeamLogoBadge(
  team: Team?,
  fallbackName: String,
  size: Dp = 44.dp,
  modifier: Modifier = Modifier,
) {
  val rawLogo = team?.logoBase64
  val decodedBitmap by produceState(
    initialValue = ImageLogoHelper.getCachedBitmap(rawLogo),
    key1 = rawLogo,
  ) {
    if (value == null && !rawLogo.isNullOrBlank()) {
      value = ImageLogoHelper.decodeBase64Async(rawLogo)
    } else if (rawLogo.isNullOrBlank()) {
      value = null
    }
  }
  val bgColor = parseColorHex(team?.crestColorHex ?: "#233252")
  val icon = CrestIcon.safeValueOf(team?.crestIcon ?: CrestIcon.SHIELD.name)

  Box(
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .background(bgColor.copy(alpha = 0.18f))
        .border(1.5.dp, bgColor.copy(alpha = 0.7f), CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    val bmp = decodedBitmap
    if (bmp != null) {
      Image(
        bitmap = bmp,
        contentDescription = stringResource(R.string.cd_team_logo) + " " + fallbackName,
        modifier = Modifier.fillMaxSize().clip(CircleShape),
        contentScale = ContentScale.Crop,
      )
    } else {
      Icon(
        imageVector = crestVector(icon),
        contentDescription = stringResource(R.string.cd_team_logo) + " " + fallbackName,
        tint = bgColor,
        modifier = Modifier.size(size * 0.56f),
      )
    }
  }
}

@Composable
fun PlayerAvatarBadge(
  player: Player?,
  fallbackNumber: Long? = null,
  size: Dp = 42.dp,
  modifier: Modifier = Modifier,
) {
  val rawPhoto = player?.photoBase64
  val decodedBitmap by produceState(
    initialValue = ImageLogoHelper.getCachedBitmap(rawPhoto),
    key1 = rawPhoto,
  ) {
    if (value == null && !rawPhoto.isNullOrBlank()) {
      value = ImageLogoHelper.decodeBase64Async(rawPhoto)
    } else if (rawPhoto.isNullOrBlank()) {
      value = null
    }
  }
  val number = player?.jerseyNumber ?: fallbackNumber

  Box(
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.primaryContainer)
        .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    val bmp = decodedBitmap
    if (bmp != null) {
      Image(
        bitmap = bmp,
        contentDescription = stringResource(R.string.cd_player_photo) + (player?.name?.let { " $it" } ?: ""),
        modifier = Modifier.fillMaxSize().clip(CircleShape),
        contentScale = ContentScale.Crop,
      )
    } else {
      Text(
        text = number?.toString() ?: "?",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
fun LiveBadge(minute: Long, modifier: Modifier = Modifier) {
  val transition = rememberInfiniteTransition(label = "live_pulse")
  val pulseAlpha by transition.animateFloat(
    initialValue = 1f,
    targetValue = 0.35f,
    animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
    label = "pulse_alpha",
  )

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = LiveCoral.copy(alpha = 0.18f),
    border = BorderStroke(1.dp, LiveCoral.copy(alpha = 0.65f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(7.dp)
            .alpha(pulseAlpha)
            .clip(CircleShape)
            .background(LiveCoral)
      )
      Text(
        text = "LIVE ${minute}'",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = LiveCoral,
      )
    }
  }
}

@Composable
fun StadiumHeroCard(
  liveCount: Int,
  teamsCount: Int,
  leaguesCount: Int,
  notificationsEnabled: Boolean,
  onToggleNotifications: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(176.dp)) {
      Image(
        painter = painterResource(id = R.drawable.img_stadium_hero),
        contentDescription = stringResource(R.string.cd_stadium_hero),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color(0x660A111E),
                    Color(0xD90A111E),
                  )
              )
            )
      )
      Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "ФУТБОЛ LIVE",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Арена команд и турниров",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Surface(
            shape = RoundedCornerShape(999.dp),
            color =
              if (notificationsEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
              else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            border =
              BorderStroke(
                1.dp,
                if (notificationsEnabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
              ),
          ) {
            Row(
              modifier =
                Modifier
                  .clickable(onClick = onToggleNotifications)
                  .minimumInteractiveComponentSize()
                  .padding(horizontal = 12.dp, vertical = 8.dp)
                  .testTag("toggle_notifications_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector =
                  if (notificationsEnabled) Icons.Filled.NotificationsActive
                  else Icons.Filled.NotificationsOff,
                contentDescription = stringResource(R.string.cd_notifications),
                tint =
                  if (notificationsEnabled) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (notificationsEnabled) "Увед. ВКЛ" else "Увед.",
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (notificationsEnabled) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          HeroStatChip("LIVE", liveCount.toString(), if (liveCount > 0) LiveCoral else MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
          HeroStatChip("Команды", teamsCount.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
          HeroStatChip("Турниры", leaguesCount.toString(), TrophyGold, Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun HeroStatChip(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
fun MatchScoreCard(
  match: FootballMatch,
  homeTeam: Team?,
  awayTeam: Team?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  goalSummary: String? = null,
) {
  val status = MatchStatus.safeValueOf(match.status)
  val borderColor =
    if (status == MatchStatus.LIVE) LiveCoral.copy(alpha = 0.6f)
    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

  Card(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick)
        .testTag("match_card_${match.id}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    border = BorderStroke(1.dp, borderColor),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${match.leagueName} • ${match.roundLabel}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        when (status) {
          MatchStatus.LIVE -> LiveBadge(minute = match.minute)
          MatchStatus.PLANNED ->
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
              Text(
                text = "Скоро",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          MatchStatus.FINISHED ->
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
              Text(
                text = "Финал",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
        }
      }

      Spacer(Modifier.height(12.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          TeamLogoBadge(team = homeTeam, fallbackName = match.homeTeamName, size = 46.dp)
          Spacer(Modifier.height(6.dp))
          Text(
            text = match.homeTeamName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(horizontal = 12.dp),
        ) {
          Text(
            text =
              if (status == MatchStatus.PLANNED) "VS"
              else "${match.homeScore} : ${match.awayScore}",
            style = MaterialTheme.typography.headlineMedium,
            color =
              if (status == MatchStatus.LIVE) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurface,
          )
          if (!match.penaltyWinnerTeamId.isNullOrBlank()) {
            val winnerName =
              if (match.penaltyWinnerTeamId == match.homeTeamId) match.homeTeamName
              else match.awayTeamName
            Text(
              text = "Пен: $winnerName",
              style = MaterialTheme.typography.labelSmall,
              color = TrophyGold,
            )
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          TeamLogoBadge(team = awayTeam, fallbackName = match.awayTeamName, size = 46.dp)
          Spacer(Modifier.height(6.dp))
          Text(
            text = match.awayTeamName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
          )
        }
      }

      if (!match.matchDate.isNullOrBlank() || !match.matchTime.isNullOrBlank() || !match.stadium.isNullOrBlank()) {
        Spacer(Modifier.height(10.dp))
        MatchScheduleMetaRow(
          matchDate = match.matchDate,
          matchTime = match.matchTime,
          stadium = match.stadium,
        )
      }

      if (!goalSummary.isNullOrBlank()) {
        Spacer(Modifier.height(8.dp))
        Text(
          text = "Голы: $goalSummary",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun MatchScheduleMetaRow(
  matchDate: String?,
  matchTime: String?,
  stadium: String?,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (!matchDate.isNullOrBlank()) {
      SchedulePill(icon = Icons.Filled.CalendarToday, text = matchDate)
    }
    if (!matchTime.isNullOrBlank()) {
      SchedulePill(icon = Icons.Filled.AccessTime, text = matchTime)
    }
    if (!stadium.isNullOrBlank()) {
      SchedulePill(icon = Icons.Filled.LocationOn, text = stadium)
    }
  }
}

@Composable
private fun SchedulePill(icon: ImageVector, text: String) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(12.dp),
      )
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun CupBracketTreeView(
  matches: List<FootballMatch>,
  teamsMap: Map<String, Team>,
  onOpenMatch: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val rounds = matches.groupBy { it.roundNumber }.toSortedMap()
  Row(
    modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.Top,
  ) {
    rounds.forEach { (_, roundMatches) ->
      val stageTitle = roundMatches.firstOrNull()?.roundLabel ?: "Раунд"
      Column(
        modifier = Modifier.width(220.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = TrophyGold.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, TrophyGold.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "${stageTitle.uppercase()} (${roundMatches.size})",
            style = MaterialTheme.typography.labelLarge,
            color = TrophyGold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
          )
        }
        roundMatches.forEach { m ->
          val st = MatchStatus.safeValueOf(m.status)
          val homeWon =
            st == MatchStatus.FINISHED &&
              (m.homeScore > m.awayScore || m.penaltyWinnerTeamId == m.homeTeamId)
          val awayWon =
            st == MatchStatus.FINISHED &&
              (m.awayScore > m.homeScore || m.penaltyWinnerTeamId == m.awayTeamId)
          Card(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable { onOpenMatch(m.id) },
            shape = MaterialTheme.shapes.small,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(
              1.dp,
              if (st == MatchStatus.LIVE) LiveCoral.copy(alpha = 0.7f)
              else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
            ),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              BracketTeamLine(
                team = teamsMap[m.homeTeamId],
                name = m.homeTeamName,
                score = if (st == MatchStatus.PLANNED) "—" else m.homeScore.toString(),
                highlighted = homeWon,
                isPenaltyWin = m.penaltyWinnerTeamId == m.homeTeamId,
              )
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
              BracketTeamLine(
                team = teamsMap[m.awayTeamId],
                name = m.awayTeamName,
                score = if (st == MatchStatus.PLANNED) "—" else m.awayScore.toString(),
                highlighted = awayWon,
                isPenaltyWin = m.penaltyWinnerTeamId == m.awayTeamId,
              )
              val meta = listOfNotNull(m.matchDate, m.matchTime, m.stadium).filter { it.isNotBlank() }.joinToString(" • ")
              if (st == MatchStatus.LIVE) {
                Text(
                  text = "LIVE ${m.minute}'",
                  style = MaterialTheme.typography.labelSmall,
                  color = LiveCoral,
                  fontWeight = FontWeight.Bold,
                )
              } else if (meta.isNotBlank()) {
                Text(
                  text = meta,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BracketTeamLine(
  team: Team?,
  name: String,
  score: String,
  highlighted: Boolean,
  isPenaltyWin: Boolean,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    TeamLogoBadge(team = team, fallbackName = name, size = 22.dp)
    Text(
      text = if (isPenaltyWin) "$name (П)" else name,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
      color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = score,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
fun EmptyStateCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
        modifier = Modifier.size(40.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}
