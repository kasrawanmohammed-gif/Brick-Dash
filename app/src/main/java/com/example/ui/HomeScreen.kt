package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LevelRecord
import com.example.data.PlayerProfile
import com.example.data.UiState
import com.example.game.CampaignLevelDef
import com.example.game.LevelCatalog
import com.example.ui.theme.AmberPrism
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldGlow

@Composable
fun HomeScreen(
  profileState: UiState<PlayerProfile?>,
  levelRecordsState: UiState<List<LevelRecord>>,
  onPlayCampaignLevel: (Int) -> Unit,
  onPlayEndless: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val profile = (profileState as? UiState.Success)?.data
  val records = (levelRecordsState as? UiState.Success)?.data.orEmpty()
  val recordByLevel = records.associateBy { it.levelNumber.toInt() }
  val highestUnlocked = (profile?.highestLevel ?: 1L).toInt().coerceAtLeast(1)

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Column(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
          // Header greeting & cloud sync status
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text =
                  if (profile != null) "Ready, ${profile.displayName}"
                  else stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (profileState is UiState.Loading) {
              CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            }
          }

          Spacer(Modifier.height(16.dp))

          // Telemetry Strip (Best Score, Stars, Best Combo)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HudSummaryTile(
              icon = Icons.Filled.EmojiEvents,
              iconTint = CyanElectric,
              label = "BEST",
              value = "${profile?.highScore ?: 0L}",
              modifier = Modifier.weight(1f),
            )
            HudSummaryTile(
              icon = Icons.Filled.Star,
              iconTint = AmberPrism,
              label = "STARS",
              value = "${profile?.totalStars ?: 0L}/${LevelCatalog.TOTAL_CAMPAIGN_LEVELS * 3}",
              modifier = Modifier.weight(1f),
            )
            HudSummaryTile(
              icon = Icons.Filled.Bolt,
              iconTint = EmeraldGlow,
              label = "COMBO",
              value = "x${profile?.bestCombo ?: 0L}",
              modifier = Modifier.weight(1f),
            )
          }

          if (profileState is UiState.Error) {
            Spacer(Modifier.height(12.dp))
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = MaterialTheme.shapes.small,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = profileState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }
      }
    }

    // Endless Arcade Hero Card
    item {
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Card(
          modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .background(
                  Brush.linearGradient(
                    colors =
                      listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.surfaceContainer,
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                      )
                  )
                )
                .padding(20.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Filled.AllInclusive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = "ARCADE MODE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                  text = stringResource(R.string.endless_title),
                  style = MaterialTheme.typography.headlineSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                  text = stringResource(R.string.endless_subtitle),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Button(
                onClick = onPlayEndless,
                modifier = Modifier.height(48.dp).testTag("play_endless_button"),
                shape = MaterialTheme.shapes.medium,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
              ) {
                Icon(
                  imageVector = Icons.Filled.PlayArrow,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Play", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }

    // Campaign Stages Section Header
    item {
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
          modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.campaign_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "${highestUnlocked.coerceAtMost(LevelCatalog.TOTAL_CAMPAIGN_LEVELS)}/${LevelCatalog.TOTAL_CAMPAIGN_LEVELS} UNLOCKED",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    // Responsive Campaign Grid
    item {
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        BoxWithConstraints(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
          val columns = if (maxWidth >= 560.dp) 3 else 2
          val rows = LevelCatalog.campaignLevels.chunked(columns)
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { rowLevels ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                rowLevels.forEach { level ->
                  val record = recordByLevel[level.number]
                  val unlocked = level.number <= highestUnlocked
                  CampaignLevelCard(
                    level = level,
                    record = record,
                    unlocked = unlocked,
                    onClick = { onPlayCampaignLevel(level.number) },
                    modifier = Modifier.weight(1f),
                  )
                }
                repeat(columns - rowLevels.size) {
                  Spacer(Modifier.weight(1f))
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HudSummaryTile(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  iconTint: androidx.compose.ui.graphics.Color,
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(Modifier.height(4.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun CampaignLevelCard(
  level: CampaignLevelDef,
  record: LevelRecord?,
  unlocked: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val stars = (record?.stars ?: 0L).toInt().coerceIn(0, 3)
  val borderColor =
    if (unlocked) MaterialTheme.colorScheme.outline
    else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

  Card(
    onClick = onClick,
    enabled = unlocked,
    modifier = modifier.testTag("level_card_${level.number}"),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, borderColor),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (unlocked) MaterialTheme.colorScheme.surfaceContainer
          else MaterialTheme.colorScheme.surface,
        disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
      ),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color =
            if (unlocked) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = MaterialTheme.shapes.small,
        ) {
          Text(
            text = "STAGE ${level.number}",
            style = MaterialTheme.typography.labelSmall,
            color =
              if (unlocked) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        if (!unlocked) {
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = "Stage ${level.number} locked",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      Text(
        text = level.name,
        style = MaterialTheme.typography.titleMedium,
        color =
          if (unlocked) MaterialTheme.colorScheme.onSurface
          else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(Modifier.height(4.dp))

      Text(
        text =
          if (record != null) "Best: ${record.bestScore}"
          else if (unlocked) "Tap to play"
          else "Clear Stage ${level.number - 1}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(Modifier.height(12.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in 1..3) {
          val earned = i <= stars
          Icon(
            imageVector = if (earned) Icons.Filled.Star else Icons.Outlined.StarOutline,
            contentDescription = null,
            tint =
              if (earned) AmberPrism
              else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}
