package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GameMode(val wireValue: String) {
  CAMPAIGN("CAMPAIGN"),
  ENDLESS("ENDLESS");

  companion object {
    fun fromWire(raw: String?): GameMode =
      entries.firstOrNull { it.wireValue == raw } ?: CAMPAIGN
  }
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "Player",
  val highScore: Long = 0L,
  val highestLevel: Long = 1L,
  val totalGamesPlayed: Long = 0L,
  val totalBricksSmashed: Long = 0L,
  val bestCombo: Long = 0L,
  val totalStars: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LevelRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val levelNumber: Long = 1L,
  val bestScore: Long = 0L,
  val stars: Long = 1L,
  val completedCount: Long = 1L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRun(
  @DocumentId val id: String = "",
  val userId: String = "",
  val mode: String = GameMode.CAMPAIGN.wireValue,
  val levelReached: Long = 1L,
  val score: Long = 0L,
  val bricksSmashed: Long = 0L,
  val maxCombo: Long = 0L,
  val starsEarned: Long = 0L,
  val won: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}
