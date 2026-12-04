package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class GameRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  private fun sanitizeDisplayName(raw: String?): String =
    raw?.trim()?.ifBlank { "Player" }?.take(50) ?: "Player"

  fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$userId"
    emitAll(
      db.collection("users")
        .document(userId)
        .snapshots()
        .map { snap ->
          if (snap.exists()) {
            snap.toObject(
              PlayerProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeLevelRecords(userId: String): Flow<List<LevelRecord>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$userId/level_records"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("level_records")
        .orderBy("levelNumber", Query.Direction.ASCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            LevelRecord::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeRecentRuns(userId: String, limitCount: Long = 15L): Flow<List<GameRun>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$userId/runs"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("runs")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(limitCount)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            GameRun::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun ensureProfileExists(displayName: String?): Result<Unit> {
    val fallbackUid = auth.currentUser?.uid ?: "unauthenticated"
    var docPath = "users/$fallbackUid"
    return try {
      val uid = requireUserId()
      val userRef = db.collection("users").document(uid)
      docPath = userRef.path
      val snap = userRef.get().await()
      if (!snap.exists()) {
        val cleanName = sanitizeDisplayName(displayName)
        val payload =
          mapOf(
            "userId" to uid,
            "displayName" to cleanName,
            "highScore" to 0L,
            "highestLevel" to 1L,
            "totalGamesPlayed" to 0L,
            "totalBricksSmashed" to 0L,
            "bestCombo" to 0L,
            "totalStars" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        userRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun recordCompletedRun(
    displayName: String?,
    mode: GameMode,
    levelNumber: Int,
    score: Long,
    bricksSmashed: Long,
    maxCombo: Long,
    starsEarned: Int,
    won: Boolean,
    maxCampaignLevels: Int,
  ): Result<Unit> {
    val fallbackUid = auth.currentUser?.uid ?: "unauthenticated"
    var activePath = "users/$fallbackUid"
    return try {
      val uid = requireUserId()
      val safeScore = score.coerceIn(0L, 10_000_000L)
      val safeLevel = levelNumber.coerceIn(1, 999).toLong()
      val safeBricks = bricksSmashed.coerceIn(0L, 100_000L)
      val safeCombo = maxCombo.coerceIn(0L, 10_000L)
      val safeStars = starsEarned.coerceIn(0, 3).toLong()
      val cleanName = sanitizeDisplayName(displayName)

      val userRef = db.collection("users").document(uid)
      activePath = userRef.path
      val userSnap = userRef.get().await()

      val existingHighScore = (userSnap.getLong("highScore") ?: 0L).coerceIn(0L, 10_000_000L)
      val existingHighestLevel = (userSnap.getLong("highestLevel") ?: 1L).coerceIn(1L, 999L)
      val existingGames = (userSnap.getLong("totalGamesPlayed") ?: 0L).coerceIn(0L, 999_999L)
      val existingBricks =
        (userSnap.getLong("totalBricksSmashed") ?: 0L).coerceIn(0L, 10_000_000L)
      val existingBestCombo = (userSnap.getLong("bestCombo") ?: 0L).coerceIn(0L, 10_000L)
      val existingTotalStars = (userSnap.getLong("totalStars") ?: 0L).coerceIn(0L, 10_000L)

      var starDelta = 0L
      val batch = db.batch()

      if (mode == GameMode.CAMPAIGN && won && safeStars >= 1L) {
        val levelDocId = "level_$safeLevel"
        val levelRef = userRef.collection("level_records").document(levelDocId)
        activePath = levelRef.path
        val levelSnap = levelRef.get().await()

        if (!levelSnap.exists()) {
          starDelta = safeStars
          batch.set(
            levelRef,
            mapOf(
              "userId" to uid,
              "levelNumber" to safeLevel,
              "bestScore" to safeScore,
              "stars" to safeStars,
              "completedCount" to 1L,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        } else {
          val prevBest = (levelSnap.getLong("bestScore") ?: 0L).coerceIn(0L, 10_000_000L)
          val prevStars = (levelSnap.getLong("stars") ?: 1L).coerceIn(1L, 3L)
          val prevCount = (levelSnap.getLong("completedCount") ?: 0L).coerceIn(0L, 99_999L)
          val newStars = max(prevStars, safeStars).coerceIn(1L, 3L)
          starDelta = (newStars - prevStars).coerceAtLeast(0L)
          batch.update(
            levelRef,
            mapOf(
              "bestScore" to max(prevBest, safeScore),
              "stars" to newStars,
              "completedCount" to (prevCount + 1L).coerceAtMost(100_000L),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }

      val nextHighestLevel =
        if (mode == GameMode.CAMPAIGN && won) {
          max(existingHighestLevel, (safeLevel + 1L).coerceAtMost(maxCampaignLevels.toLong()))
        } else {
          existingHighestLevel
        }

      val newHighScore = max(existingHighScore, safeScore)
      val newGames = (existingGames + 1L).coerceAtMost(1_000_000L)
      val newBricks = (existingBricks + safeBricks).coerceAtMost(10_000_000L)
      val newCombo = max(existingBestCombo, safeCombo)
      val newStarsTotal = (existingTotalStars + starDelta).coerceAtMost(10_000L)

      if (!userSnap.exists()) {
        batch.set(
          userRef,
          mapOf(
            "userId" to uid,
            "displayName" to cleanName,
            "highScore" to newHighScore,
            "highestLevel" to nextHighestLevel,
            "totalGamesPlayed" to newGames,
            "totalBricksSmashed" to newBricks,
            "bestCombo" to newCombo,
            "totalStars" to newStarsTotal,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else {
        batch.update(
          userRef,
          mapOf(
            "displayName" to cleanName,
            "highScore" to newHighScore,
            "highestLevel" to nextHighestLevel,
            "totalGamesPlayed" to newGames,
            "totalBricksSmashed" to newBricks,
            "bestCombo" to newCombo,
            "totalStars" to newStarsTotal,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      val runRef = userRef.collection("runs").document()
      activePath = runRef.path
      batch.set(
        runRef,
        mapOf(
          "userId" to uid,
          "mode" to mode.wireValue,
          "levelReached" to safeLevel,
          "score" to safeScore,
          "bricksSmashed" to safeBricks,
          "maxCombo" to safeCombo,
          "starsEarned" to safeStars,
          "won" to won,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, activePath)
      Result.failure(e)
    }
  }
}
