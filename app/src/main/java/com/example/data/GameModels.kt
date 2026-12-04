package com.example.data

enum class GameMode(val wireValue: String) {
  CAMPAIGN("CAMPAIGN"),
  ENDLESS("ENDLESS");

  companion object {
    fun fromWire(raw: String?): GameMode =
      entries.firstOrNull { it.wireValue == raw } ?: CAMPAIGN
  }
}

data class PlayerProfile(
  val id: String = LOCAL_PROFILE_ID,
  val displayName: String = DEFAULT_PLAYER_NAME,
  val highScore: Long = 0L,
  val highestLevel: Long = 1L,
  val totalGamesPlayed: Long = 0L,
  val totalBricksSmashed: Long = 0L,
  val bestCombo: Long = 0L,
  val totalStars: Long = 0L,
) {
  companion object {
    const val LOCAL_PROFILE_ID = "local_player"
    const val DEFAULT_PLAYER_NAME = "Arcade Pilot"
  }
}

data class LevelRecord(
  val levelNumber: Long = 1L,
  val bestScore: Long = 0L,
  val stars: Long = 1L,
  val completedCount: Long = 1L,
)

data class GameRun(
  val id: Long = 0L,
  val mode: String = GameMode.CAMPAIGN.wireValue,
  val levelReached: Long = 1L,
  val score: Long = 0L,
  val bricksSmashed: Long = 0L,
  val maxCombo: Long = 0L,
  val starsEarned: Long = 0L,
  val won: Boolean = false,
  val createdAtMillis: Long = System.currentTimeMillis(),
)

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}
