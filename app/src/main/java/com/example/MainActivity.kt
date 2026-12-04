package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.GameMode
import com.example.data.GameRepository
import com.example.data.SettingsPreferences
import com.example.game.ArcadeSoundPlayer
import com.example.ui.GameScreen
import com.example.ui.HomeScreen
import com.example.ui.MainViewModel
import com.example.ui.StatsScreen
import com.example.ui.theme.BrickDashTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent { BrickDashTheme { BrickDashApp() } }
  }
}

private enum class HubTab {
  PLAY,
  STATS,
}

@Composable
fun BrickDashApp() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val currentUser by
    Firebase.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

  LaunchedEffect(Unit) {
    if (Firebase.auth.currentUser == null) {
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {},
        onUnauthenticated = {},
        scope = scope,
      )
    }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(onAuthSuccess = {})
  } else {
    key(user.uid) {
      AuthenticatedShell(
        user = user,
        onSignOut = {
          signOutUser(credentialManager = credentialManager, scope = scope)
        },
      )
    }
  }
}

@Composable
private fun AuthenticatedShell(
  user: FirebaseUser,
  onSignOut: () -> Unit,
) {
  val viewModel: MainViewModel =
    viewModel(
      key = user.uid,
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val repository = GameRepository(db = db)
            val prefs = SettingsPreferences(app)
            MainViewModel(
              repository = repository,
              settingsPreferences = prefs,
              currentUserId = user.uid,
              currentDisplayName = user.displayName ?: user.email?.substringBefore('@') ?: "Player",
            )
          }
        },
    )

  val profileState by viewModel.profileState.collectAsStateWithLifecycle()
  val levelRecordsState by viewModel.levelRecordsState.collectAsStateWithLifecycle()
  val recentRunsState by viewModel.recentRunsState.collectAsStateWithLifecycle()
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val worldState by viewModel.worldState.collectAsStateWithLifecycle()
  val syncNotice by viewModel.syncNotice.collectAsStateWithLifecycle()

  val soundPlayer = remember { ArcadeSoundPlayer() }
  DisposableEffect(Unit) { onDispose { soundPlayer.release() } }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(syncNotice) {
    val msg = syncNotice
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSyncNotice()
    }
  }

  val activeWorld = worldState
  if (activeWorld != null) {
    GameScreen(
      worldState = activeWorld,
      soundEvents = viewModel.soundEvents,
      settings = settings,
      soundPlayer = soundPlayer,
      onStepFrame = viewModel::stepFrame,
      onMovePaddle = viewModel::movePaddle,
      onLaunchBall = viewModel::launchBall,
      onTogglePause = viewModel::togglePause,
      onReplay = {
        if (activeWorld.mode == GameMode.CAMPAIGN) {
          viewModel.startCampaignLevel(activeWorld.levelNumber)
        } else {
          viewModel.startEndlessMode()
        }
      },
      onNextLevel = { nextLvl -> viewModel.startCampaignLevel(nextLvl) },
      onExitGame = viewModel::exitGame,
    )
    return
  }

  var selectedTab by rememberSaveable { mutableStateOf(HubTab.PLAY) }
  if (selectedTab != HubTab.PLAY) {
    BackHandler { selectedTab = HubTab.PLAY }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      containerColor = Color.Transparent,
      bottomBar = {
        if (!useRail) {
          NavigationBar {
            NavigationBarItem(
              selected = selectedTab == HubTab.PLAY,
              onClick = { selectedTab = HubTab.PLAY },
              icon = {
                Icon(
                  imageVector =
                    if (selectedTab == HubTab.PLAY) Icons.Filled.SportsEsports
                    else Icons.Outlined.SportsEsports,
                  contentDescription = null,
                )
              },
              label = { Text(stringResource(R.string.nav_play)) },
              modifier = Modifier.testTag("nav_play"),
            )
            NavigationBarItem(
              selected = selectedTab == HubTab.STATS,
              onClick = { selectedTab = HubTab.STATS },
              icon = {
                Icon(
                  imageVector =
                    if (selectedTab == HubTab.STATS) Icons.Filled.BarChart
                    else Icons.Outlined.BarChart,
                  contentDescription = null,
                )
              },
              label = { Text(stringResource(R.string.nav_stats)) },
              modifier = Modifier.testTag("nav_stats"),
            )
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail {
            NavigationRailItem(
              selected = selectedTab == HubTab.PLAY,
              onClick = { selectedTab = HubTab.PLAY },
              icon = {
                Icon(
                  imageVector =
                    if (selectedTab == HubTab.PLAY) Icons.Filled.SportsEsports
                    else Icons.Outlined.SportsEsports,
                  contentDescription = null,
                )
              },
              label = { Text(stringResource(R.string.nav_play)) },
              modifier = Modifier.testTag("nav_play_rail"),
            )
            NavigationRailItem(
              selected = selectedTab == HubTab.STATS,
              onClick = { selectedTab = HubTab.STATS },
              icon = {
                Icon(
                  imageVector =
                    if (selectedTab == HubTab.STATS) Icons.Filled.BarChart
                    else Icons.Outlined.BarChart,
                  contentDescription = null,
                )
              },
              label = { Text(stringResource(R.string.nav_stats)) },
              modifier = Modifier.testTag("nav_stats_rail"),
            )
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          when (selectedTab) {
            HubTab.PLAY ->
              HomeScreen(
                profileState = profileState,
                levelRecordsState = levelRecordsState,
                onPlayCampaignLevel = viewModel::startCampaignLevel,
                onPlayEndless = viewModel::startEndlessMode,
              )

            HubTab.STATS ->
              StatsScreen(
                userDisplayName = user.displayName ?: "Player",
                userEmail = user.email,
                profileState = profileState,
                recentRunsState = recentRunsState,
                settings = settings,
                onToggleSound = viewModel::setSoundEnabled,
                onToggleHaptics = viewModel::setHapticsEnabled,
                onSignOut = onSignOut,
              )
          }
        }
      }
    }
  }
}
