package com.example

import com.example.data.BrickDashDao
import com.example.data.GameMode
import com.example.data.GameRepository
import com.example.data.GameRunEntity
import com.example.data.LevelRecordEntity
import com.example.data.PlayerProfile
import com.example.data.PlayerProfileEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeBrickDashDao : BrickDashDao {
  private val profileFlow = MutableStateFlow<PlayerProfileEntity?>(null)
  private val levelsFlow = MutableStateFlow<Map<Long, LevelRecordEntity>>(emptyMap())
  private val runsFlow = MutableStateFlow<List<GameRunEntity>>(emptyList())
  private var nextRunId = 1L

  override fun observeProfile(): Flow<PlayerProfileEntity?> = profileFlow

  override suspend fun getProfileOnce(): PlayerProfileEntity? = profileFlow.value

  override suspend fun upsertProfile(profile: PlayerProfileEntity) {
    profileFlow.value = profile
  }

  override fun observeLevelRecords(): Flow<List<LevelRecordEntity>> =
    levelsFlow.map { map -> map.values.sortedBy { it.levelNumber } }

  override suspend fun getLevelRecordOnce(levelNumber: Long): LevelRecordEntity? =
    levelsFlow.value[levelNumber]

  override suspend fun upsertLevelRecord(record: LevelRecordEntity) {
    levelsFlow.value = levelsFlow.value + (record.levelNumber to record)
  }

  override suspend fun getTotalStarsOnce(): Long =
    levelsFlow.value.values.sumOf { it.stars }

  override fun observeRecentRuns(limit: Int): Flow<List<GameRunEntity>> =
    runsFlow.map { list ->
      list.sortedWith(compareByDescending<GameRunEntity> { it.createdAtMillis }.thenByDescending { it.id })
        .take(limit)
    }

  override suspend fun insertRun(run: GameRunEntity) {
    val persisted = if (run.id == 0L) run.copy(id = nextRunId++) else run
    runsFlow.value = runsFlow.value + persisted
  }
}

class GameRepositoryTest {

  @Test
  fun ensureProfileExistsCreatesDefaultLocalProfile() = runBlocking {
    val repo = GameRepository(FakeBrickDashDao())
    val result = repo.ensureProfileExists()
    assertTrue(result.isSuccess)

    val profile = repo.observeProfile().first()
    assertNotNull(profile)
    assertEquals(PlayerProfile.DEFAULT_PLAYER_NAME, profile!!.displayName)
    assertEquals(1L, profile.highestLevel)
    assertEquals(0L, profile.totalStars)
  }

  @Test
  fun recordCompletedRunSavesStarsUnlocksNextStageAndUpdatesHighScore() = runBlocking {
    val repo = GameRepository(FakeBrickDashDao())
    repo.ensureProfileExists()

    val firstClear =
      repo.recordCompletedRun(
        mode = GameMode.CAMPAIGN,
        levelNumber = 1,
        score = 3200L,
        bricksSmashed = 20L,
        maxCombo = 5L,
        starsEarned = 2,
        won = true,
        maxCampaignLevels = 6,
      )
    assertTrue(firstClear.isSuccess)

    // Replaying stage 1 with fewer stars should not downgrade stars or bestScore.
    repo.recordCompletedRun(
      mode = GameMode.CAMPAIGN,
      levelNumber = 1,
      score = 2100L,
      bricksSmashed = 18L,
      maxCombo = 4L,
      starsEarned = 1,
      won = true,
      maxCampaignLevels = 6,
    )

    // Replaying stage 1 with 3 stars upgrades stars from 2 -> 3.
    repo.recordCompletedRun(
      mode = GameMode.CAMPAIGN,
      levelNumber = 1,
      score = 5400L,
      bricksSmashed = 24L,
      maxCombo = 9L,
      starsEarned = 3,
      won = true,
      maxCampaignLevels = 6,
    )

    // Endless loss still logs score, bricks, and run history without changing campaign level unlock.
    repo.recordCompletedRun(
      mode = GameMode.ENDLESS,
      levelNumber = 3,
      score = 7800L,
      bricksSmashed = 40L,
      maxCombo = 12L,
      starsEarned = 0,
      won = false,
      maxCampaignLevels = 6,
    )

    val profile = repo.observeProfile().first()!!
    assertEquals(7800L, profile.highScore)
    assertEquals(2L, profile.highestLevel)
    assertEquals(3L, profile.totalStars)
    assertEquals(12L, profile.bestCombo)
    assertEquals(102L, profile.totalBricksSmashed)
    assertEquals(4L, profile.totalGamesPlayed)

    val records = repo.observeLevelRecords().first()
    assertEquals(1, records.size)
    assertEquals(3L, records.first().stars)
    assertEquals(5400L, records.first().bestScore)
    assertEquals(3L, records.first().completedCount)

    val runs = repo.observeRecentRuns().first()
    assertEquals(4, runs.size)
    assertEquals(GameMode.ENDLESS.wireValue, runs.first().mode)
  }
}
