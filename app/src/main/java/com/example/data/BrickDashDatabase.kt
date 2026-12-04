package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import kotlin.math.max

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
  @PrimaryKey val id: Int = SINGLETON_ID,
  val displayName: String = PlayerProfile.DEFAULT_PLAYER_NAME,
  val highScore: Long = 0L,
  val highestLevel: Long = 1L,
  val totalGamesPlayed: Long = 0L,
  val totalBricksSmashed: Long = 0L,
  val bestCombo: Long = 0L,
  val totalStars: Long = 0L,
) {
  fun toDomain(): PlayerProfile =
    PlayerProfile(
      id = PlayerProfile.LOCAL_PROFILE_ID,
      displayName = displayName,
      highScore = highScore,
      highestLevel = highestLevel,
      totalGamesPlayed = totalGamesPlayed,
      totalBricksSmashed = totalBricksSmashed,
      bestCombo = bestCombo,
      totalStars = totalStars,
    )

  companion object {
    const val SINGLETON_ID = 1
  }
}

@Entity(tableName = "level_records")
data class LevelRecordEntity(
  @PrimaryKey val levelNumber: Long,
  val bestScore: Long = 0L,
  val stars: Long = 1L,
  val completedCount: Long = 1L,
) {
  fun toDomain(): LevelRecord =
    LevelRecord(
      levelNumber = levelNumber,
      bestScore = bestScore,
      stars = stars,
      completedCount = completedCount,
    )
}

@Entity(tableName = "game_runs")
data class GameRunEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val mode: String,
  val levelReached: Long,
  val score: Long,
  val bricksSmashed: Long,
  val maxCombo: Long,
  val starsEarned: Long,
  val won: Boolean,
  val createdAtMillis: Long,
) {
  fun toDomain(): GameRun =
    GameRun(
      id = id,
      mode = mode,
      levelReached = levelReached,
      score = score,
      bricksSmashed = bricksSmashed,
      maxCombo = maxCombo,
      starsEarned = starsEarned,
      won = won,
      createdAtMillis = createdAtMillis,
    )
}

@Dao
interface BrickDashDao {
  @Query("SELECT * FROM player_profile WHERE id = 1 LIMIT 1")
  fun observeProfile(): Flow<PlayerProfileEntity?>

  @Query("SELECT * FROM player_profile WHERE id = 1 LIMIT 1")
  suspend fun getProfileOnce(): PlayerProfileEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProfile(profile: PlayerProfileEntity)

  @Query("SELECT * FROM level_records ORDER BY levelNumber ASC")
  fun observeLevelRecords(): Flow<List<LevelRecordEntity>>

  @Query("SELECT * FROM level_records WHERE levelNumber = :levelNumber LIMIT 1")
  suspend fun getLevelRecordOnce(levelNumber: Long): LevelRecordEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertLevelRecord(record: LevelRecordEntity)

  @Query("SELECT COALESCE(SUM(stars), 0) FROM level_records")
  suspend fun getTotalStarsOnce(): Long

  @Query("SELECT * FROM game_runs ORDER BY createdAtMillis DESC, id DESC LIMIT :limit")
  fun observeRecentRuns(limit: Int = 15): Flow<List<GameRunEntity>>

  @Insert
  suspend fun insertRun(run: GameRunEntity)

  @Transaction
  suspend fun ensureProfileExists(defaultDisplayName: String) {
    if (getProfileOnce() == null) {
      upsertProfile(
        PlayerProfileEntity(
          id = PlayerProfileEntity.SINGLETON_ID,
          displayName = defaultDisplayName,
        )
      )
    }
  }

  @Transaction
  suspend fun recordCompletedRunTransaction(
    displayName: String,
    mode: GameMode,
    levelNumber: Int,
    score: Long,
    bricksSmashed: Long,
    maxCombo: Long,
    starsEarned: Int,
    won: Boolean,
    maxCampaignLevels: Int,
  ) {
    val safeScore = score.coerceIn(0L, 10_000_000L)
    val safeLevel = levelNumber.coerceIn(1, 999).toLong()
    val safeBricks = bricksSmashed.coerceIn(0L, 100_000L)
    val safeCombo = maxCombo.coerceIn(0L, 10_000L)
    val safeStars = starsEarned.coerceIn(0, 3).toLong()

    val currentProfile =
      getProfileOnce() ?: PlayerProfileEntity(displayName = displayName)

    if (mode == GameMode.CAMPAIGN && won && safeStars >= 1L) {
      val existingLevel = getLevelRecordOnce(safeLevel)
      if (existingLevel == null) {
        upsertLevelRecord(
          LevelRecordEntity(
            levelNumber = safeLevel,
            bestScore = safeScore,
            stars = safeStars,
            completedCount = 1L,
          )
        )
      } else {
        upsertLevelRecord(
          existingLevel.copy(
            bestScore = max(existingLevel.bestScore, safeScore),
            stars = max(existingLevel.stars, safeStars).coerceIn(1L, 3L),
            completedCount = (existingLevel.completedCount + 1L).coerceAtMost(100_000L),
          )
        )
      }
    }

    val nextHighestLevel =
      if (mode == GameMode.CAMPAIGN && won) {
        max(
          currentProfile.highestLevel,
          (safeLevel + 1L).coerceAtMost(maxCampaignLevels.toLong()),
        )
      } else {
        currentProfile.highestLevel
      }

    val updatedTotalStars = getTotalStarsOnce().coerceIn(0L, 10_000L)

    upsertProfile(
      currentProfile.copy(
        displayName = displayName,
        highScore = max(currentProfile.highScore, safeScore),
        highestLevel = nextHighestLevel,
        totalGamesPlayed = (currentProfile.totalGamesPlayed + 1L).coerceAtMost(1_000_000L),
        totalBricksSmashed =
          (currentProfile.totalBricksSmashed + safeBricks).coerceAtMost(10_000_000L),
        bestCombo = max(currentProfile.bestCombo, safeCombo),
        totalStars = updatedTotalStars,
      )
    )

    insertRun(
      GameRunEntity(
        mode = mode.wireValue,
        levelReached = safeLevel,
        score = safeScore,
        bricksSmashed = safeBricks,
        maxCombo = safeCombo,
        starsEarned = safeStars,
        won = won,
        createdAtMillis = System.currentTimeMillis(),
      )
    )
  }
}

@Database(
  entities = [PlayerProfileEntity::class, LevelRecordEntity::class, GameRunEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class BrickDashDatabase : RoomDatabase() {
  abstract fun brickDashDao(): BrickDashDao

  companion object {
    @Volatile private var INSTANCE: BrickDashDatabase? = null

    fun getInstance(context: Context): BrickDashDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                BrickDashDatabase::class.java,
                "brick_dash_local.db",
              )
              .build()
              .also { INSTANCE = it }
        }
  }
}
