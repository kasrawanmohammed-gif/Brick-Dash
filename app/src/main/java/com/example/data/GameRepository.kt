package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GameRepository(private val dao: BrickDashDao) {
  constructor(context: Context) : this(BrickDashDatabase.getInstance(context).brickDashDao())

  private fun sanitizeDisplayName(raw: String?): String =
    raw?.trim()?.ifBlank { PlayerProfile.DEFAULT_PLAYER_NAME }?.take(50)
      ?: PlayerProfile.DEFAULT_PLAYER_NAME

  fun observeProfile(): Flow<PlayerProfile?> =
    dao.observeProfile().map { entity -> entity?.toDomain() }

  fun observeLevelRecords(): Flow<List<LevelRecord>> =
    dao.observeLevelRecords().map { list -> list.map { it.toDomain() } }

  fun observeRecentRuns(limitCount: Int = 15): Flow<List<GameRun>> =
    dao.observeRecentRuns(limitCount).map { list -> list.map { it.toDomain() } }

  suspend fun ensureProfileExists(displayName: String? = null): Result<Unit> =
    try {
      dao.ensureProfileExists(sanitizeDisplayName(displayName))
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun recordCompletedRun(
    displayName: String? = null,
    mode: GameMode,
    levelNumber: Int,
    score: Long,
    bricksSmashed: Long,
    maxCombo: Long,
    starsEarned: Int,
    won: Boolean,
    maxCampaignLevels: Int,
  ): Result<Unit> =
    try {
      dao.recordCompletedRunTransaction(
        displayName = sanitizeDisplayName(displayName),
        mode = mode,
        levelNumber = levelNumber,
        score = score,
        bricksSmashed = bricksSmashed,
        maxCombo = maxCombo,
        starsEarned = starsEarned,
        won = won,
        maxCampaignLevels = maxCampaignLevels,
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
}
