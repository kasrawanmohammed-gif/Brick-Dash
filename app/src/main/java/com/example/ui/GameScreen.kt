package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ArcadeSettings
import com.example.data.GameMode
import com.example.game.ArcadeSoundPlayer
import com.example.game.BrickDashEngine
import com.example.game.GamePhase
import com.example.game.GameSoundEvent
import com.example.game.GameWorldState
import com.example.game.LevelCatalog
import com.example.ui.theme.AmberPrism
import com.example.ui.theme.ArcadeBgDeep
import com.example.ui.theme.ArcadeOutline
import com.example.ui.theme.ArcadeSurface
import com.example.ui.theme.CoralVibrant
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.abs
import kotlin.random.Random

@Composable
fun GameScreen(
  worldState: GameWorldState,
  soundEvents: SharedFlow<GameSoundEvent>,
  settings: ArcadeSettings,
  soundPlayer: ArcadeSoundPlayer,
  onStepFrame: (Float) -> Unit,
  onMovePaddle: (Float) -> Unit,
  onLaunchBall: () -> Unit,
  onTogglePause: () -> Unit,
  onReplay: () -> Unit,
  onNextLevel: (Int) -> Unit,
  onExitGame: () -> Unit,
) {
  val haptic = LocalHapticFeedback.current
  val currentSettings by rememberUpdatedState(settings)
  val currentPhase by rememberUpdatedState(worldState.phase)

  BackHandler {
    if (currentPhase == GamePhase.PLAYING) {
      onTogglePause()
    } else {
      onExitGame()
    }
  }

  LaunchedEffect(worldState.phase) {
    if (worldState.phase == GamePhase.PLAYING) {
      var lastNanos = 0L
      while (true) {
        withFrameNanos { frameNanos ->
          if (lastNanos != 0L) {
            val dt = (frameNanos - lastNanos) / 1_000_000_000f
            onStepFrame(dt)
          }
          lastNanos = frameNanos
        }
      }
    }
  }

  LaunchedEffect(soundEvents) {
    soundEvents.collect { event ->
      soundPlayer.play(event, currentSettings.soundEnabled)
      if (currentSettings.hapticsEnabled) {
        when (event) {
          GameSoundEvent.BRICK_BREAK,
          GameSoundEvent.POWERUP_COLLECT,
          GameSoundEvent.STAGE_CLEAR ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          GameSoundEvent.LIFE_LOST ->
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          else -> Unit
        }
      }
    }
  }

  val textMeasurer = rememberTextMeasurer()

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(ArcadeBgDeep, ArcadeSurface, ArcadeBgDeep)
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top HUD
      Row(
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(
          onClick = {
            if (worldState.phase == GamePhase.PLAYING) onTogglePause() else onExitGame()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("exit_game_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back to stage hub",
            tint = MaterialTheme.colorScheme.onBackground,
          )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text =
              if (worldState.mode == GameMode.CAMPAIGN) {
                "STAGE ${worldState.levelNumber} • ${worldState.levelTitle.uppercase()}"
              } else {
                "ENDLESS • WAVE ${worldState.levelNumber}"
              },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = worldState.score.toString().padStart(6, '0'),
            style =
              MaterialTheme.typography.headlineSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
              ),
            color = MaterialTheme.colorScheme.onBackground,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          // Lives hearts
          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (i in 1..3) {
              val alive = i <= worldState.lives
              Icon(
                imageVector = if (alive) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = null,
                tint =
                  if (alive) CoralVibrant
                  else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp),
              )
            }
          }
          Spacer(Modifier.width(4.dp))
          IconButton(
            onClick = onTogglePause,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("pause_button"),
          ) {
            Icon(
              imageVector =
                if (worldState.phase == GamePhase.PAUSED) Icons.Filled.PlayArrow
                else Icons.Filled.Pause,
              contentDescription = "Pause or resume game",
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        }
      }

      // Active Combo & Power-up status row
      Row(
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().height(28.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (worldState.combo >= 2) {
          val mult = (1 + (worldState.combo - 1) / 3).coerceAtMost(5)
          StatusChip(label = "COMBO x${worldState.combo} (${mult}X PTS)", color = AmberPrism)
          Spacer(Modifier.width(8.dp))
        }
        if (worldState.widePaddleRemaining > 0f) {
          StatusChip(
            label = "WIDE ${worldState.widePaddleRemaining.toInt() + 1}s",
            color = AmberPrism,
          )
          Spacer(Modifier.width(8.dp))
        }
        if (worldState.fireballRemaining > 0f) {
          StatusChip(
            label = "FIREBALL ${worldState.fireballRemaining.toInt() + 1}s",
            color = CoralVibrant,
          )
        }
      }

      Spacer(Modifier.height(6.dp))

      // Aspect-fitted Playfield Arena
      BoxWithConstraints(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        val aspect = BrickDashEngine.WORLD_WIDTH / BrickDashEngine.WORLD_HEIGHT
        var canvasModifier =
          Modifier.aspectRatio(aspect, matchHeightConstraintsFirst = maxWidth / maxHeight > aspect)

        Box(
          modifier =
            canvasModifier
              .clip(MaterialTheme.shapes.large)
              .background(Color(0xFF090C16))
              .border(
                width = 1.5.dp,
                color =
                  if (worldState.fireballRemaining > 0f) CoralVibrant.copy(alpha = 0.7f)
                  else ArcadeOutline,
                shape = MaterialTheme.shapes.large,
              )
              .pointerInput(Unit) {
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  val startX = down.position.x
                  var totalMove = 0f
                  var prevX = startX
                  onMovePaddle((startX / size.width) * BrickDashEngine.WORLD_WIDTH)

                  while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break
                    if (!change.pressed) {
                      if (currentPhase == GamePhase.READY_TO_LAUNCH && totalMove < 24f) {
                        onLaunchBall()
                      }
                      break
                    }
                    val curX = change.position.x
                    totalMove += abs(curX - prevX)
                    prevX = curX
                    onMovePaddle((curX / size.width) * BrickDashEngine.WORLD_WIDTH)
                    change.consume()
                  }
                }
              }
              .testTag("game_arena_canvas")
        ) {
          androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width / BrickDashEngine.WORLD_WIDTH
            val sy = size.height / BrickDashEngine.WORLD_HEIGHT
            val shakeOffset =
              if (worldState.screenShake > 0f) {
                Offset(
                  (Random.nextFloat() - 0.5f) * 8f * worldState.screenShake,
                  (Random.nextFloat() - 0.5f) * 8f * worldState.screenShake,
                )
              } else {
                Offset.Zero
              }

            // Subtle vertical grid lines
            for (gx in 1..4) {
              val xPos = (BrickDashEngine.WORLD_WIDTH / 5f) * gx * sx
              drawLine(
                color = ArcadeOutline.copy(alpha = 0.16f),
                start = Offset(xPos, 0f),
                end = Offset(xPos, size.height),
                strokeWidth = 1f,
              )
            }

            // Bricks
            worldState.bricks.forEach { brick ->
              val left = (brick.x - brick.width / 2f) * sx + shakeOffset.x
              val top = (brick.y - brick.height / 2f) * sy + shakeOffset.y
              val w = brick.width * sx
              val h = brick.height * sy
              val fillColor =
                if (brick.hitFlash > 0.1f) {
                  Color.White
                } else if (brick.hp < brick.maxHp && !brick.style.indestructible) {
                  brick.style.primaryColor.copy(alpha = 0.72f)
                } else {
                  brick.style.primaryColor
                }

              drawRoundRect(
                color = fillColor,
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(4f * sx * 0.25f, 4f * sx * 0.25f),
              )
              // Top highlight facet
              drawRoundRect(
                color = brick.style.highlightColor.copy(alpha = 0.5f),
                topLeft = Offset(left + 2f, top + 1.5f),
                size = Size((w - 4f).coerceAtLeast(1f), (h * 0.34f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(3f, 3f),
              )
              // Armor HP pips for multi-hit bricks
              if (!brick.style.indestructible && brick.maxHp > 1) {
                val pipRadius = (0.55f * sx).coerceAtLeast(2.5f)
                val spacing = pipRadius * 3f
                val startPipX = left + w / 2f - ((brick.hp - 1) * spacing) / 2f
                for (p in 0 until brick.hp) {
                  drawCircle(
                    color = Color.White.copy(alpha = 0.92f),
                    radius = pipRadius,
                    center = Offset(startPipX + p * spacing, top + h * 0.65f),
                  )
                }
              }
            }

            // Falling Power-ups
            worldState.powerUps.forEach { drop ->
              val cx = drop.x * sx
              val cy = drop.y * sy
              val pw = 10.5f * sx
              val ph = 3.8f * sy
              drawRoundRect(
                color = drop.type.badgeColor.copy(alpha = 0.24f),
                topLeft = Offset(cx - pw / 2f, cy - ph / 2f),
                size = Size(pw, ph),
                cornerRadius = CornerRadius(ph / 2f, ph / 2f),
              )
              drawRoundRect(
                color = drop.type.badgeColor,
                topLeft = Offset(cx - pw / 2f, cy - ph / 2f),
                size = Size(pw, ph),
                cornerRadius = CornerRadius(ph / 2f, ph / 2f),
                style = Stroke(width = 2.5f),
              )
            }

            // Paddle
            val paddleLeft =
              (worldState.paddle.x - worldState.paddle.width / 2f) * sx + shakeOffset.x
            val paddleTop =
              (worldState.paddle.y - worldState.paddle.height / 2f) * sy + shakeOffset.y
            val paddleW = worldState.paddle.width * sx
            val paddleH = worldState.paddle.height * sy
            val paddleColor =
              if (worldState.widePaddleRemaining > 0f) AmberPrism else CyanElectric

            drawRoundRect(
              color = paddleColor.copy(alpha = 0.28f),
              topLeft = Offset(paddleLeft - 4f, paddleTop - 4f),
              size = Size(paddleW + 8f, paddleH + 8f),
              cornerRadius = CornerRadius(paddleH, paddleH),
            )
            drawRoundRect(
              color = paddleColor,
              topLeft = Offset(paddleLeft, paddleTop),
              size = Size(paddleW, paddleH),
              cornerRadius = CornerRadius(paddleH / 2f, paddleH / 2f),
            )
            drawRoundRect(
              color = Color.White.copy(alpha = 0.6f),
              topLeft = Offset(paddleLeft + paddleW * 0.15f, paddleTop + 2f),
              size = Size(paddleW * 0.7f, (paddleH * 0.28f).coerceAtLeast(2f)),
              cornerRadius = CornerRadius(4f, 4f),
            )

            // Particles
            worldState.particles.forEach { p ->
              val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
              drawCircle(
                color = p.color.copy(alpha = alpha),
                radius = p.radius * sx,
                center = Offset(p.x * sx + shakeOffset.x, p.y * sy + shakeOffset.y),
              )
            }

            // Balls & trails
            val isFire = worldState.fireballRemaining > 0f
            val ballCoreColor = if (isFire) AmberPrism else TextPrimary
            val ballAuraColor = if (isFire) CoralVibrant else CyanElectric

            worldState.balls.forEach { ball ->
              ball.trail.forEachIndexed { idx, pos ->
                val factor = (1f - (idx + 1).toFloat() / (ball.trail.size + 1)) * 0.45f
                drawCircle(
                  color = ballAuraColor.copy(alpha = factor),
                  radius = ball.radius * sx * (1f - idx * 0.11f),
                  center = Offset(pos.x * sx, pos.y * sy),
                )
              }
              drawCircle(
                color = ballAuraColor.copy(alpha = 0.35f),
                radius = ball.radius * sx * 1.55f,
                center = Offset(ball.x * sx + shakeOffset.x, ball.y * sy + shakeOffset.y),
              )
              drawCircle(
                color = ballCoreColor,
                radius = ball.radius * sx,
                center = Offset(ball.x * sx + shakeOffset.x, ball.y * sy + shakeOffset.y),
              )
            }

            // Floating score & power-up popups
            worldState.popups.forEach { pop ->
              val alpha = (pop.life / pop.maxLife).coerceIn(0f, 1f)
              val measured =
                textMeasurer.measure(
                  text = pop.text,
                  style =
                    TextStyle(
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.sp,
                      color = pop.color.copy(alpha = alpha),
                    ),
                )
              val drawX =
                (pop.x * sx - measured.size.width / 2f).coerceIn(
                  4f,
                  (size.width - measured.size.width - 4f).coerceAtLeast(4f),
                )
              val drawY = (pop.y * sy - measured.size.height / 2f).coerceAtLeast(4f)
              drawText(textLayoutResult = measured, topLeft = Offset(drawX, drawY))
            }
          }

          // Launch prompt pill
          androidx.compose.animation.AnimatedVisibility(
            visible = worldState.phase == GamePhase.READY_TO_LAUNCH,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 52.dp),
          ) {
            Button(
              onClick = onLaunchBall,
              shape = MaterialTheme.shapes.large,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                  contentColor = MaterialTheme.colorScheme.primary,
                ),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
              modifier = Modifier.height(48.dp).testTag("launch_ball_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.RocketLaunch,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.launch_hint),
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }
    }

    // Pause / Victory / Game Over Modal Overlay
    if (
      worldState.phase == GamePhase.PAUSED ||
        worldState.phase == GamePhase.STAGE_CLEARED ||
        worldState.phase == GamePhase.GAME_OVER
    ) {
      Box(
        modifier = Modifier.fillMaxSize().background(ArcadeBgDeep.copy(alpha = 0.78f)).padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        GameEndOrPauseCard(
          worldState = worldState,
          onResume = onTogglePause,
          onReplay = onReplay,
          onNextLevel = onNextLevel,
          onExitGame = onExitGame,
        )
      }
    }
  }
}

@Composable
private fun StatusChip(label: String, color: Color) {
  Surface(
    color = color.copy(alpha = 0.16f),
    shape = MaterialTheme.shapes.small,
    border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = color,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@Composable
private fun GameEndOrPauseCard(
  worldState: GameWorldState,
  onResume: () -> Unit,
  onReplay: () -> Unit,
  onNextLevel: (Int) -> Unit,
  onExitGame: () -> Unit,
) {
  Card(
    modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      when (worldState.phase) {
        GamePhase.PAUSED -> {
          Text(
            text = stringResource(R.string.paused_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(Modifier.height(6.dp))
          Text(
            text = "${worldState.levelTitle} • Score ${worldState.score}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(22.dp))
          Button(
            onClick = onResume,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("resume_game_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Resume", fontWeight = FontWeight.Bold)
          }
          Spacer(Modifier.height(10.dp))
          OutlinedButton(
            onClick = onReplay,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restart_game_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Restart Stage")
          }
          Spacer(Modifier.height(10.dp))
          OutlinedButton(
            onClick = onExitGame,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = MaterialTheme.shapes.medium,
          ) {
            Text("Back to Hub")
          }
        }

        GamePhase.STAGE_CLEARED -> {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 1..3) {
              val earned = i <= worldState.starsEarned
              Icon(
                imageVector = if (earned) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = if (earned) AmberPrism else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp),
              )
            }
          }
          Spacer(Modifier.height(12.dp))
          Text(
            text = stringResource(R.string.stage_cleared),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.height(6.dp))
          Text(
            text = "Score: ${worldState.score} • Max Combo: x${worldState.maxCombo}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(22.dp))
          val hasNext = worldState.levelNumber < LevelCatalog.TOTAL_CAMPAIGN_LEVELS
          if (hasNext) {
            Button(
              onClick = { onNextLevel(worldState.levelNumber + 1) },
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("next_stage_button"),
              shape = MaterialTheme.shapes.medium,
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("Next Stage", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
          }
          OutlinedButton(
            onClick = onReplay,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Replay Stage")
          }
          Spacer(Modifier.height(10.dp))
          OutlinedButton(
            onClick = onExitGame,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = MaterialTheme.shapes.medium,
          ) {
            Text("Back to Hub")
          }
        }

        GamePhase.GAME_OVER -> {
          Text(
            text = stringResource(R.string.game_over),
            style = MaterialTheme.typography.headlineMedium,
            color = CoralVibrant,
          )
          Spacer(Modifier.height(6.dp))
          Text(
            text =
              "Final Score: ${worldState.score} • Bricks: ${worldState.bricksSmashed} • Combo x${worldState.maxCombo}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(22.dp))
          Button(
            onClick = onReplay,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("play_again_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Play Again", fontWeight = FontWeight.Bold)
          }
          Spacer(Modifier.height(10.dp))
          OutlinedButton(
            onClick = onExitGame,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = MaterialTheme.shapes.medium,
          ) {
            Text("Back to Hub")
          }
        }

        else -> Unit
      }
    }
  }
}
