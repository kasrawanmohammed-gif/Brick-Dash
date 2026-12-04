package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.data.GameMode
import com.example.ui.theme.AmberPrism
import com.example.ui.theme.CoralVibrant
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldGlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class GamePhase {
  READY_TO_LAUNCH,
  PLAYING,
  PAUSED,
  STAGE_CLEARED,
  GAME_OVER,
}

enum class PowerUpType(val label: String, val badgeColor: Color) {
  MULTI_BALL("3X BALL", CyanElectric),
  WIDE_PADDLE("WIDE", AmberPrism),
  FIREBALL("FIREBALL", CoralVibrant),
  EXTRA_LIFE("+1 LIFE", EmeraldGlow),
}

data class Vec2(val x: Float, val y: Float)

data class Ball(
  val id: Int,
  val x: Float,
  val y: Float,
  val vx: Float,
  val vy: Float,
  val radius: Float = BrickDashEngine.BALL_RADIUS,
  val trail: List<Vec2> = emptyList(),
)

data class Paddle(
  val x: Float,
  val y: Float = BrickDashEngine.PADDLE_Y,
  val width: Float = BrickDashEngine.DEFAULT_PADDLE_WIDTH,
  val height: Float = BrickDashEngine.PADDLE_HEIGHT,
)

data class PowerUpDrop(
  val id: Int,
  val x: Float,
  val y: Float,
  val vy: Float,
  val type: PowerUpType,
)

data class Particle(
  val x: Float,
  val y: Float,
  val vx: Float,
  val vy: Float,
  val radius: Float,
  val color: Color,
  val life: Float,
  val maxLife: Float,
)

data class FloatingPopup(
  val id: Int,
  val x: Float,
  val y: Float,
  val text: String,
  val color: Color,
  val life: Float,
  val maxLife: Float = 0.75f,
)

enum class GameSoundEvent {
  PADDLE_BOUNCE,
  WALL_BOUNCE,
  BRICK_BREAK,
  BRICK_ARMOR_HIT,
  POWERUP_COLLECT,
  LIFE_LOST,
  STAGE_CLEAR,
}

data class GameWorldState(
  val mode: GameMode = GameMode.CAMPAIGN,
  val levelNumber: Int = 1,
  val levelTitle: String = "Neon Gate",
  val phase: GamePhase = GamePhase.READY_TO_LAUNCH,
  val score: Long = 0L,
  val lives: Int = 3,
  val combo: Int = 0,
  val maxCombo: Int = 0,
  val bricksSmashed: Long = 0L,
  val totalDestructibleBricks: Int = 0,
  val comboTimer: Float = 0f,
  val paddle: Paddle = Paddle(x = 50f),
  val balls: List<Ball> = emptyList(),
  val bricks: List<Brick> = emptyList(),
  val powerUps: List<PowerUpDrop> = emptyList(),
  val particles: List<Particle> = emptyList(),
  val popups: List<FloatingPopup> = emptyList(),
  val widePaddleRemaining: Float = 0f,
  val fireballRemaining: Float = 0f,
  val screenShake: Float = 0f,
  val starsEarned: Int = 0,
  val baseBallSpeed: Float = 76f,
  val runSubmitted: Boolean = false,
)

data class StepResult(
  val state: GameWorldState,
  val events: List<GameSoundEvent>,
  val waveClearedEndless: Boolean = false,
)

object BrickDashEngine {
  const val WORLD_WIDTH = 100f
  const val WORLD_HEIGHT = 148f
  const val PADDLE_Y = 135f
  const val PADDLE_HEIGHT = 3.4f
  const val DEFAULT_PADDLE_WIDTH = 22f
  const val WIDE_PADDLE_WIDTH = 31f
  const val BALL_RADIUS = 1.95f
  private const val MAX_BALLS = 9
  private const val COMBO_WINDOW_SEC = 2.0f

  private var entityIdCounter = 100

  fun createInitialState(
    mode: GameMode,
    levelNumber: Int,
    carryScore: Long = 0L,
    carryLives: Int = 3,
    carryBricksSmashed: Long = 0L,
    carryMaxCombo: Int = 0,
  ): GameWorldState {
    val bricks =
      if (mode == GameMode.CAMPAIGN) {
        LevelCatalog.buildBricksForCampaign(levelNumber)
      } else {
        LevelCatalog.buildBricksForEndlessWave(levelNumber)
      }
    val title =
      if (mode == GameMode.CAMPAIGN) {
        LevelCatalog.getCampaignLevel(levelNumber).name
      } else {
        "Wave $levelNumber"
      }
    val speed =
      if (mode == GameMode.CAMPAIGN) {
        LevelCatalog.getCampaignLevel(levelNumber).ballSpeed
      } else {
        LevelCatalog.endlessSpeedForWave(levelNumber)
      }
    val paddle = Paddle(x = WORLD_WIDTH / 2f)
    val attachedBall = createAttachedBall(paddle, speed)
    val destructibleCount = bricks.count { !it.style.indestructible }
    return GameWorldState(
      mode = mode,
      levelNumber = levelNumber,
      levelTitle = title,
      phase = GamePhase.READY_TO_LAUNCH,
      score = carryScore,
      lives = carryLives,
      combo = 0,
      maxCombo = carryMaxCombo,
      bricksSmashed = carryBricksSmashed,
      totalDestructibleBricks = destructibleCount,
      paddle = paddle,
      balls = listOf(attachedBall),
      bricks = bricks,
      baseBallSpeed = speed,
    )
  }

  private fun createAttachedBall(paddle: Paddle, speed: Float): Ball {
    val angleRad = (16.0 * PI / 180.0).toFloat()
    return Ball(
      id = entityIdCounter++,
      x = paddle.x,
      y = paddle.y - paddle.height / 2f - BALL_RADIUS - 0.1f,
      vx = sin(angleRad) * speed,
      vy = -cos(angleRad) * speed,
    )
  }

  fun movePaddle(state: GameWorldState, normalizedWorldX: Float): GameWorldState {
    if (state.phase == GamePhase.STAGE_CLEARED || state.phase == GamePhase.GAME_OVER) {
      return state
    }
    val halfW = state.paddle.width / 2f
    val clampedX = normalizedWorldX.coerceIn(halfW + 1.2f, WORLD_WIDTH - halfW - 1.2f)
    val updatedPaddle = state.paddle.copy(x = clampedX)
    val updatedBalls =
      if (state.phase == GamePhase.READY_TO_LAUNCH) {
        state.balls.map { it.copy(x = clampedX) }
      } else {
        state.balls
      }
    return state.copy(paddle = updatedPaddle, balls = updatedBalls)
  }

  fun launchBall(state: GameWorldState): GameWorldState {
    if (state.phase != GamePhase.READY_TO_LAUNCH) return state
    val offsetRatio = ((state.paddle.x - WORLD_WIDTH / 2f) / (WORLD_WIDTH / 2f)).coerceIn(-0.8f, 0.8f)
    val angle = offsetRatio * (26f * PI.toFloat() / 180f)
    val finalAngle = if (abs(angle) < 0.14f) 0.22f else angle
    val speed = state.baseBallSpeed
    val launched =
      state.balls.map { ball ->
        ball.copy(
          vx = sin(finalAngle) * speed,
          vy = -cos(finalAngle) * speed,
        )
      }
    return state.copy(phase = GamePhase.PLAYING, balls = launched)
  }

  fun togglePause(state: GameWorldState): GameWorldState =
    when (state.phase) {
      GamePhase.PLAYING -> state.copy(phase = GamePhase.PAUSED)
      GamePhase.PAUSED -> state.copy(phase = GamePhase.PLAYING)
      else -> state
    }

  fun step(state: GameWorldState, rawDtSeconds: Float): StepResult {
    if (state.phase != GamePhase.PLAYING) {
      return StepResult(state, emptyList())
    }

    val dt = rawDtSeconds.coerceIn(0.001f, 0.033f)
    val events = mutableListOf<GameSoundEvent>()

    var score = state.score
    var lives = state.lives
    var combo = state.combo
    var maxCombo = state.maxCombo
    var bricksSmashed = state.bricksSmashed
    var comboTimer = (state.comboTimer - dt).coerceAtLeast(0f)
    if (comboTimer <= 0f) {
      combo = 0
    }

    var wideTimer = (state.widePaddleRemaining - dt).coerceAtLeast(0f)
    var fireballTimer = (state.fireballRemaining - dt).coerceAtLeast(0f)
    var shake = (state.screenShake - dt * 2.8f).coerceAtLeast(0f)

    val targetPaddleWidth = if (wideTimer > 0f) WIDE_PADDLE_WIDTH else DEFAULT_PADDLE_WIDTH
    val currentPaddleWidth =
      state.paddle.width + (targetPaddleWidth - state.paddle.width) * min(1f, dt * 10f)
    val halfPaddleW = currentPaddleWidth / 2f
    val paddle =
      state.paddle.copy(
        width = currentPaddleWidth,
        x = state.paddle.x.coerceIn(halfPaddleW + 1.2f, WORLD_WIDTH - halfPaddleW - 1.2f),
      )

    val bricks =
      state.bricks.map { b ->
        if (b.hitFlash > 0f) b.copy(hitFlash = (b.hitFlash - dt * 5f).coerceAtLeast(0f)) else b
      }.toMutableList()

    val particles =
      state.particles.mapNotNull { p ->
        val nextLife = p.life - dt
        if (nextLife <= 0f) null
        else p.copy(x = p.x + p.vx * dt, y = p.y + p.vy * dt, vy = p.vy + 45f * dt, life = nextLife)
      }.toMutableList()

    val popups =
      state.popups.mapNotNull { pop ->
        val nextLife = pop.life - dt
        if (nextLife <= 0f) null
        else pop.copy(y = pop.y - 10f * dt, life = nextLife)
      }.toMutableList()

    val powerUps = state.powerUps.toMutableList()
    val balls = state.balls.toMutableList()

    // Sub-step physics for crisp, tunnel-free collisions
    val subSteps = 2
    val subDt = dt / subSteps

    for (stepIdx in 0 until subSteps) {
      val iter = balls.listIterator()
      while (iter.hasNext()) {
        var ball = iter.next()
        val prevTrail =
          if (stepIdx == 0) {
            (listOf(Vec2(ball.x, ball.y)) + ball.trail).take(6)
          } else {
            ball.trail
          }

        var nx = ball.x + ball.vx * subDt
        var ny = ball.y + ball.vy * subDt
        var vx = ball.vx
        var vy = ball.vy

        // Left & Right walls
        if (nx - ball.radius < 0.8f) {
          nx = 0.8f + ball.radius
          vx = abs(vx)
          events += GameSoundEvent.WALL_BOUNCE
        } else if (nx + ball.radius > WORLD_WIDTH - 0.8f) {
          nx = WORLD_WIDTH - 0.8f - ball.radius
          vx = -abs(vx)
          events += GameSoundEvent.WALL_BOUNCE
        }

        // Ceiling
        if (ny - ball.radius < 1.2f) {
          ny = 1.2f + ball.radius
          vy = abs(vy)
          events += GameSoundEvent.WALL_BOUNCE
        }

        // Paddle collision
        val paddleTop = paddle.y - paddle.height / 2f
        val paddleBottom = paddle.y + paddle.height / 2f
        val paddleLeft = paddle.x - paddle.width / 2f
        val paddleRight = paddle.x + paddle.width / 2f

        if (vy > 0f &&
          ny + ball.radius >= paddleTop &&
          ny - ball.radius <= paddleBottom &&
          nx + ball.radius >= paddleLeft &&
          nx - ball.radius <= paddleRight
        ) {
          val hitOffset = ((nx - paddle.x) / (paddle.width / 2f)).coerceIn(-0.96f, 0.96f)
          val maxAngle = (64f * PI.toFloat()) / 180f
          val bounceAngle = hitOffset * maxAngle
          val speed = sqrt(vx * vx + vy * vy).coerceIn(state.baseBallSpeed * 0.95f, 118f)
          vx = sin(bounceAngle) * speed
          vy = -cos(bounceAngle) * speed
          ny = paddleTop - ball.radius - 0.1f
          events += GameSoundEvent.PADDLE_BOUNCE
        }

        // Brick collisions
        var hitBrickIndex = -1
        for (i in bricks.indices) {
          val b = bricks[i]
          val halfW = b.width / 2f
          val halfH = b.height / 2f
          val closestX = nx.coerceIn(b.x - halfW, b.x + halfW)
          val closestY = ny.coerceIn(b.y - halfH, b.y + halfH)
          val dx = nx - closestX
          val dy = ny - closestY
          if (dx * dx + dy * dy <= ball.radius * ball.radius) {
            hitBrickIndex = i
            val isFireball = fireballTimer > 0f && !b.style.indestructible
            if (!isFireball) {
              val overlapX = (halfW + ball.radius) - abs(nx - b.x)
              val overlapY = (halfH + ball.radius) - abs(ny - b.y)
              if (overlapX < overlapY) {
                vx = if (nx < b.x) -abs(vx) else abs(vx)
                nx = if (nx < b.x) b.x - halfW - ball.radius - 0.05f else b.x + halfW + ball.radius + 0.05f
              } else {
                vy = if (ny < b.y) -abs(vy) else abs(vy)
                ny = if (ny < b.y) b.y - halfH - ball.radius - 0.05f else b.y + halfH + ball.radius + 0.05f
              }
              // Guard against nearly horizontal infinite loops
              val speed = sqrt(vx * vx + vy * vy)
              val minVy = speed * 0.22f
              if (abs(vy) < minVy) {
                vy = if (vy >= 0f) minVy else -minVy
                val rem = sqrt(max(1f, speed * speed - vy * vy))
                vx = if (vx >= 0f) rem else -rem
              }
            }
            break
          }
        }

        if (hitBrickIndex >= 0) {
          val brick = bricks[hitBrickIndex]
          if (brick.style.indestructible) {
            bricks[hitBrickIndex] = brick.copy(hitFlash = 1f)
            events += GameSoundEvent.BRICK_ARMOR_HIT
          } else {
            val damage = if (fireballTimer > 0f) 2 else 1
            val remainingHp = brick.hp - damage
            if (remainingHp <= 0) {
              bricks.removeAt(hitBrickIndex)
              combo += 1
              comboTimer = COMBO_WINDOW_SEC
              if (combo > maxCombo) maxCombo = combo
              bricksSmashed += 1L

              val multiplier = (1 + (combo - 1) / 3).coerceAtMost(5)
              val gained = brick.style.scoreValue * multiplier
              score += gained
              events += GameSoundEvent.BRICK_BREAK

              if (combo >= 4) {
                shake = max(shake, 0.65f)
              }

              // Spawn particles
              repeat(8) {
                val angle = Random.nextFloat() * 2f * PI.toFloat()
                val pSpeed = 14f + Random.nextFloat() * 26f
                particles +=
                  Particle(
                    x = brick.x,
                    y = brick.y,
                    vx = cos(angle) * pSpeed,
                    vy = sin(angle) * pSpeed - 8f,
                    radius = 0.65f + Random.nextFloat() * 0.8f,
                    color = brick.style.primaryColor,
                    life = 0.45f,
                    maxLife = 0.45f,
                  )
              }

              val popupText = if (multiplier > 1) "+$gained x$multiplier" else "+$gained"
              popups +=
                FloatingPopup(
                  id = entityIdCounter++,
                  x = brick.x,
                  y = brick.y,
                  text = popupText,
                  color = brick.style.highlightColor,
                  life = 0.72f,
                )

              // Power-up drop roll (22%)
              if (Random.nextFloat() < 0.22f) {
                val roll = Random.nextFloat()
                val type =
                  when {
                    roll < 0.36f -> PowerUpType.MULTI_BALL
                    roll < 0.66f -> PowerUpType.WIDE_PADDLE
                    roll < 0.88f -> PowerUpType.FIREBALL
                    else -> PowerUpType.EXTRA_LIFE
                  }
                powerUps +=
                  PowerUpDrop(
                    id = entityIdCounter++,
                    x = brick.x,
                    y = brick.y,
                    vy = 29f,
                    type = type,
                  )
              }
            } else {
              bricks[hitBrickIndex] = brick.copy(hp = remainingHp, hitFlash = 1f)
              score += 20L
              events += GameSoundEvent.BRICK_ARMOR_HIT
            }
          }
        }

        // Check bottom boundary
        if (ny - ball.radius > WORLD_HEIGHT + 2f) {
          iter.remove()
        } else {
          iter.set(ball.copy(x = nx, y = ny, vx = vx, vy = vy, trail = prevTrail))
        }
      }
    }

    // Update falling power-ups & paddle collection
    val newMultiBalls = mutableListOf<Ball>()
    val pIter = powerUps.listIterator()
    while (pIter.hasNext()) {
      val drop = pIter.next()
      val ny = drop.y + drop.vy * dt
      val hitPaddle =
        ny + 2.0f >= paddle.y - paddle.height / 2f &&
          ny - 2.0f <= paddle.y + paddle.height / 2f &&
          abs(drop.x - paddle.x) <= paddle.width / 2f + 2.8f

      if (hitPaddle) {
        pIter.remove()
        events += GameSoundEvent.POWERUP_COLLECT
        score += 100L
        popups +=
          FloatingPopup(
            id = entityIdCounter++,
            x = paddle.x,
            y = paddle.y - 6f,
            text = drop.type.label,
            color = drop.type.badgeColor,
            life = 0.9f,
          )
        when (drop.type) {
          PowerUpType.WIDE_PADDLE -> wideTimer = 10f
          PowerUpType.FIREBALL -> fireballTimer = 7f
          PowerUpType.EXTRA_LIFE -> lives = (lives + 1).coerceAtMost(4)
          PowerUpType.MULTI_BALL -> {
            val source = balls.firstOrNull()
            if (source != null && balls.size + newMultiBalls.size < MAX_BALLS) {
              val spd = sqrt(source.vx * source.vx + source.vy * source.vy).coerceAtLeast(state.baseBallSpeed)
              newMultiBalls +=
                Ball(
                  id = entityIdCounter++,
                  x = source.x,
                  y = source.y,
                  vx = -spd * 0.52f,
                  vy = -spd * 0.85f,
                )
              newMultiBalls +=
                Ball(
                  id = entityIdCounter++,
                  x = source.x,
                  y = source.y,
                  vx = spd * 0.52f,
                  vy = -spd * 0.85f,
                )
            }
          }
        }
      } else if (ny > WORLD_HEIGHT + 4f) {
        pIter.remove()
      } else {
        pIter.set(drop.copy(y = ny))
      }
    }
    if (newMultiBalls.isNotEmpty()) {
      balls.addAll(newMultiBalls.take(MAX_BALLS - balls.size))
    }

    // Check stage cleared (no destructible bricks left)
    val remainingDestructible = bricks.count { !it.style.indestructible }
    if (remainingDestructible == 0) {
      events += GameSoundEvent.STAGE_CLEAR
      if (state.mode == GameMode.ENDLESS) {
        val nextWave = state.levelNumber + 1
        val nextWorld =
          createInitialState(
            mode = GameMode.ENDLESS,
            levelNumber = nextWave,
            carryScore = score + 500L,
            carryLives = lives,
            carryBricksSmashed = bricksSmashed,
            carryMaxCombo = maxCombo,
          ).copy(
            phase = GamePhase.PLAYING,
            popups =
              listOf(
                FloatingPopup(
                  id = entityIdCounter++,
                  x = WORLD_WIDTH / 2f,
                  y = WORLD_HEIGHT * 0.45f,
                  text = "WAVE $nextWave!",
                  color = CyanElectric,
                  life = 1.2f,
                )
              ),
          )
        return StepResult(nextWorld, events, waveClearedEndless = true)
      } else {
        val lifeBonus = lives * 250L
        val finalScore = score + lifeBonus
        val stars =
          when {
            lives >= 3 && maxCombo >= 4 -> 3
            lives >= 2 -> 2
            else -> 1
          }
        return StepResult(
          state.copy(
            phase = GamePhase.STAGE_CLEARED,
            score = finalScore,
            lives = lives,
            combo = combo,
            maxCombo = maxCombo,
            bricksSmashed = bricksSmashed,
            comboTimer = comboTimer,
            paddle = paddle,
            balls = balls,
            bricks = bricks,
            powerUps = emptyList(),
            particles = particles,
            popups = popups,
            widePaddleRemaining = wideTimer,
            fireballRemaining = fireballTimer,
            screenShake = 0f,
            starsEarned = stars,
          ),
          events,
        )
      }
    }

    // Check if all balls lost
    if (balls.isEmpty()) {
      events += GameSoundEvent.LIFE_LOST
      val nextLives = lives - 1
      if (nextLives <= 0) {
        return StepResult(
          state.copy(
            phase = GamePhase.GAME_OVER,
            score = score,
            lives = 0,
            combo = 0,
            maxCombo = maxCombo,
            bricksSmashed = bricksSmashed,
            comboTimer = 0f,
            paddle = paddle,
            balls = emptyList(),
            bricks = bricks,
            powerUps = emptyList(),
            particles = particles,
            popups = popups,
            widePaddleRemaining = 0f,
            fireballRemaining = 0f,
            screenShake = 0.8f,
            starsEarned = 0,
          ),
          events,
        )
      } else {
        val resetPaddle = paddle.copy(width = DEFAULT_PADDLE_WIDTH)
        val respawningBall = createAttachedBall(resetPaddle, state.baseBallSpeed)
        return StepResult(
          state.copy(
            phase = GamePhase.READY_TO_LAUNCH,
            score = score,
            lives = nextLives,
            combo = 0,
            maxCombo = maxCombo,
            bricksSmashed = bricksSmashed,
            comboTimer = 0f,
            paddle = resetPaddle,
            balls = listOf(respawningBall),
            bricks = bricks,
            powerUps = emptyList(),
            particles = particles,
            popups = popups,
            widePaddleRemaining = 0f,
            fireballRemaining = 0f,
            screenShake = 0.7f,
          ),
          events,
        )
      }
    }

    return StepResult(
      state.copy(
        score = score,
        lives = lives,
        combo = combo,
        maxCombo = maxCombo,
        bricksSmashed = bricksSmashed,
        comboTimer = comboTimer,
        paddle = paddle,
        balls = balls,
        bricks = bricks,
        powerUps = powerUps,
        particles = particles,
        popups = popups,
        widePaddleRemaining = wideTimer,
        fireballRemaining = fireballTimer,
        screenShake = shake,
      ),
      events,
    )
  }
}
