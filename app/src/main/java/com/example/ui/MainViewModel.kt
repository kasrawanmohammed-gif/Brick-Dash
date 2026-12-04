package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ArcadeSettings
import com.example.data.GameMode
import com.example.data.GameRepository
import com.example.data.GameRun
import com.example.data.LevelRecord
import com.example.data.PlayerProfile
import com.example.data.SettingsPreferences
import com.example.data.UiState
import com.example.game.BrickDashEngine
import com.example.game.GamePhase
import com.example.game.GameSoundEvent
import com.example.game.GameWorldState
import com.example.game.LevelCatalog
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
  private val repository: GameRepository,
  private val settingsPreferences: SettingsPreferences,
  private val currentUserId: String,
  private val currentDisplayName: String?,
) : ViewModel() {

  val profileState: StateFlow<UiState<PlayerProfile?>> =
    repository
      .observeProfile(currentUserId)
      .map<PlayerProfile?, UiState<PlayerProfile?>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing profile", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load player profile"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val levelRecordsState: StateFlow<UiState<List<LevelRecord>>> =
    repository
      .observeLevelRecords(currentUserId)
      .map<List<LevelRecord>, UiState<List<LevelRecord>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing level records", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load stage progress"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val recentRunsState: StateFlow<UiState<List<GameRun>>> =
    repository
      .observeRecentRuns(currentUserId)
      .map<List<GameRun>, UiState<List<GameRun>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing recent runs", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load run history"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val settings: StateFlow<ArcadeSettings> =
    settingsPreferences.settings.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = ArcadeSettings(),
    )

  private val _worldState = MutableStateFlow<GameWorldState?>(null)
  val worldState: StateFlow<GameWorldState?> = _worldState.asStateFlow()

  private val _soundEvents = MutableSharedFlow<GameSoundEvent>(extraBufferCapacity = 16)
  val soundEvents: SharedFlow<GameSoundEvent> = _soundEvents.asSharedFlow()

  private val _syncNotice = MutableStateFlow<String?>(null)
  val syncNotice: StateFlow<String?> = _syncNotice.asStateFlow()

  init {
    viewModelScope.launch {
      val result = repository.ensureProfileExists(currentDisplayName)
      result.onFailure { err ->
        _syncNotice.value = err.localizedMessage ?: "Cloud profile sync pending"
      }
    }
  }

  fun startCampaignLevel(levelNumber: Int) {
    _syncNotice.value = null
    _worldState.value =
      BrickDashEngine.createInitialState(
        mode = GameMode.CAMPAIGN,
        levelNumber = levelNumber.coerceIn(1, LevelCatalog.TOTAL_CAMPAIGN_LEVELS),
      )
  }

  fun startEndlessMode() {
    _syncNotice.value = null
    _worldState.value =
      BrickDashEngine.createInitialState(
        mode = GameMode.ENDLESS,
        levelNumber = 1,
      )
  }

  fun exitGame() {
    _worldState.value = null
  }

  fun movePaddle(worldX: Float) {
    val current = _worldState.value ?: return
    _worldState.value = BrickDashEngine.movePaddle(current, worldX)
  }

  fun launchBall() {
    val current = _worldState.value ?: return
    if (current.phase == GamePhase.READY_TO_LAUNCH) {
      _worldState.value = BrickDashEngine.launchBall(current)
      _soundEvents.tryEmit(GameSoundEvent.PADDLE_BOUNCE)
    }
  }

  fun togglePause() {
    val current = _worldState.value ?: return
    _worldState.value = BrickDashEngine.togglePause(current)
  }

  fun stepFrame(dtSeconds: Float) {
    val current = _worldState.value ?: return
    if (current.phase != GamePhase.PLAYING) return

    val result = BrickDashEngine.step(current, dtSeconds)
    var nextState = result.state

    result.events.forEach { _soundEvents.tryEmit(it) }

    val finished =
      (nextState.phase == GamePhase.STAGE_CLEARED || nextState.phase == GamePhase.GAME_OVER) &&
        !nextState.runSubmitted

    if (finished) {
      nextState = nextState.copy(runSubmitted = true)
      submitRun(nextState)
    }

    _worldState.value = nextState
  }

  private fun submitRun(endedState: GameWorldState) {
    viewModelScope.launch {
      val won = endedState.phase == GamePhase.STAGE_CLEARED
      val result =
        repository.recordCompletedRun(
          displayName = currentDisplayName,
          mode = endedState.mode,
          levelNumber = endedState.levelNumber,
          score = endedState.score,
          bricksSmashed = endedState.bricksSmashed,
          maxCombo = endedState.maxCombo.toLong(),
          starsEarned = endedState.starsEarned,
          won = won,
          maxCampaignLevels = LevelCatalog.TOTAL_CAMPAIGN_LEVELS,
        )
      result.onFailure { err ->
        _syncNotice.value = err.localizedMessage ?: "Failed to save score to cloud"
      }
    }
  }

  fun clearSyncNotice() {
    _syncNotice.value = null
  }

  fun setSoundEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsPreferences.setSoundEnabled(enabled) }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsPreferences.setHapticsEnabled(enabled) }
  }

  private companion object {
    const val TAG = "MainViewModel"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
