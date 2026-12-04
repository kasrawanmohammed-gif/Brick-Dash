package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BrickDashDatabase
import com.example.data.GameMode
import com.example.data.GameRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Brick Dash", appName)
  }

  @Test
  fun `startup bypasses google sign in and opens game hub directly`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("play_endless_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("level_card_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_stats").assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_sign_in_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("auth_error_card").assertDoesNotExist()
  }

  @Test
  fun `tapping stage 1 opens gameplay arena directly`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("level_card_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("game_arena_canvas").assertIsDisplayed()
    composeTestRule.onNodeWithTag("launch_ball_button").assertIsDisplayed()
  }

  @Test
  fun `local room repository persists stars scores and unlocked progress`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db =
      Room.inMemoryDatabaseBuilder(context, BrickDashDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val repo = GameRepository(db.brickDashDao())
      repo.ensureProfileExists()

      val result =
        repo.recordCompletedRun(
          mode = GameMode.CAMPAIGN,
          levelNumber = 1,
          score = 4200L,
          bricksSmashed = 24L,
          maxCombo = 7L,
          starsEarned = 2,
          won = true,
          maxCampaignLevels = 6,
        )
      assert(result.isSuccess)

      // Replay with higher score and 3 stars; stars should upgrade and totalStars should be 3.
      repo.recordCompletedRun(
        mode = GameMode.CAMPAIGN,
        levelNumber = 1,
        score = 5800L,
        bricksSmashed = 26L,
        maxCombo = 10L,
        starsEarned = 3,
        won = true,
        maxCampaignLevels = 6,
      )

      val profile = repo.observeProfile().first()
      assertNotNull(profile)
      assertEquals(5800L, profile!!.highScore)
      assertEquals(2L, profile.highestLevel)
      assertEquals(3L, profile.totalStars)
      assertEquals(10L, profile.bestCombo)
      assertEquals(2L, profile.totalGamesPlayed)

      val records = repo.observeLevelRecords().first()
      assertEquals(1, records.size)
      assertEquals(3L, records.first().stars)
      assertEquals(5800L, records.first().bestScore)

      val runs = repo.observeRecentRuns().first()
      assertEquals(2, runs.size)
    } finally {
      db.close()
    }
  }
}
