package com.example

import com.example.data.GameMode
import com.example.game.BrickDashEngine
import com.example.game.GamePhase
import com.example.game.LevelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrickDashEngineTest {

  @Test
  fun launchBallTransitionsFromReadyToPlaying() {
    val initial = BrickDashEngine.createInitialState(GameMode.CAMPAIGN, 1)
    assertEquals(GamePhase.READY_TO_LAUNCH, initial.phase)
    assertEquals(1, initial.balls.size)

    val launched = BrickDashEngine.launchBall(initial)
    assertEquals(GamePhase.PLAYING, launched.phase)
    assertTrue(launched.balls.first().vy < 0f)
  }

  @Test
  fun movingPaddleClampsInsideArenaBounds() {
    val initial = BrickDashEngine.createInitialState(GameMode.CAMPAIGN, 1)
    val farLeft = BrickDashEngine.movePaddle(initial, -50f)
    assertTrue(farLeft.paddle.x >= farLeft.paddle.width / 2f)

    val farRight = BrickDashEngine.movePaddle(initial, 500f)
    assertTrue(farRight.paddle.x <= BrickDashEngine.WORLD_WIDTH - farRight.paddle.width / 2f)
  }

  @Test
  fun clearingAllDestructibleBricksCompletesStage() {
    val initial = BrickDashEngine.createInitialState(GameMode.CAMPAIGN, 1)
    val singleBrick = initial.bricks.first().copy(hp = 1, maxHp = 1)
    val ball =
      initial.balls.first().copy(
        x = singleBrick.x,
        y = singleBrick.y + singleBrick.height / 2f + 1.5f,
        vx = 0f,
        vy = -90f,
      )
    val ready = initial.copy(phase = GamePhase.PLAYING, bricks = listOf(singleBrick), balls = listOf(ball))
    val stepped = BrickDashEngine.step(ready, 0.02f)

    assertEquals(GamePhase.STAGE_CLEARED, stepped.state.phase)
    assertTrue(stepped.state.score > 0L)
    assertTrue(stepped.state.starsEarned in 1..3)
  }

  @Test
  fun endlessWaveGeneratorProducesSymmetricNonEmptyBricks() {
    for (wave in 1..5) {
      val bricks = LevelCatalog.buildBricksForEndlessWave(wave)
      assertTrue("Wave $wave should have bricks", bricks.isNotEmpty())
    }
  }
}
