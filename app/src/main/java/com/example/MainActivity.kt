package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.attemptAutoSignIn
import com.example.data.FootballRepository
import com.example.ui.FootballViewModel
import com.example.ui.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.LeagueDetailScreen
import com.example.ui.screens.LeaguesListScreen
import com.example.ui.screens.MatchDetailScreen
import com.example.ui.screens.MatchesHubScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TeamDetailScreen
import com.example.ui.screens.TeamsListScreen
import com.example.ui.theme.FootballLiveTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings

object Routes {
  const val MATCHES = "matches"
  const val LEAGUES = "leagues"
  const val TEAMS = "teams"
  const val PROFILE = "profile"
  const val TEAM_DETAIL = "team/{teamId}"
  const val LEAGUE_DETAIL = "league/{leagueId}"
  const val MATCH_DETAIL = "match/{matchId}"

  fun teamDetail(teamId: String) = "team/$teamId"
  fun leagueDetail(leagueId: String) = "league/$leagueId"
  fun matchDetail(matchId: String) = "match/$matchId"
}

private data class TopTab(
  val route: String,
  val labelRes: Int,
  val icon: ImageVector,
  val tag: String,
)

private val TOP_TABS =
  listOf(
    TopTab(Routes.MATCHES, R.string.nav_matches, Icons.Filled.SportsSoccer, "tab_matches"),
    TopTab(Routes.LEAGUES, R.string.nav_leagues, Icons.Filled.EmojiEvents, "tab_leagues"),
    TopTab(Routes.TEAMS, R.string.nav_teams, Icons.Filled.Shield, "tab_teams"),
    TopTab(Routes.PROFILE, R.string.nav_profile, Icons.Filled.Person, "tab_profile"),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      FootballLiveTheme {
        AppContent()
      }
    }
  }
}

@Composable
fun AppContent() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  var checkedAutoSignIn by remember { mutableStateOf(currentUser != null) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  LaunchedEffect(Unit) {
    if (!checkedAutoSignIn) {
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
          currentUser = Firebase.auth.currentUser
          checkedAutoSignIn = true
        },
        onUnauthenticated = { checkedAutoSignIn = true },
        scope = scope,
      )
    }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(
      onAuthSuccess = { currentUser = Firebase.auth.currentUser }
    )
  } else {
    val uid = user.uid
    key(uid) {
      val viewModel: FootballViewModel =
        viewModel(
          key = uid,
          factory =
            viewModelFactory {
              initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                  "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                try {
                  db.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(
                      persistentCacheSettings {
                        setSizeBytes(100L * 1024L * 1024L)
                      }
                    )
                  }
                } catch (_: IllegalStateException) {
                  // Firestore instance already active with settings configured
                }
                FootballViewModel(FootballRepository(db), uid)
              }
            },
        )
      FootballAppShell(viewModel = viewModel)
    }
  }
}

@Composable
private fun FootballAppShell(viewModel: FootballViewModel) {
  val context = LocalContext.current
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val showTopLevelNav = currentRoute in TOP_TABS.map { it.route }

  val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
  val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(viewModel) {
    viewModel.snackbarMessages.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  LaunchedEffect(dashboardState, notificationsEnabled) {
    val state = dashboardState
    if (state is UiState.Success) {
      viewModel.checkMatchNotifications(context, state.data.matches)
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 600.dp

    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      contentWindowInsets = WindowInsets.navigationBars,
      bottomBar = {
        if (showTopLevelNav && !isExpanded) {
          NavigationBar(windowInsets = WindowInsets.navigationBars) {
            TOP_TABS.forEach { tab ->
              val selected = currentRoute == tab.route
              val label = stringResource(tab.labelRes)
              NavigationBarItem(
                selected = selected,
                onClick = {
                  navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                      saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = { Icon(tab.icon, contentDescription = label) },
                label = { Text(label) },
                modifier = Modifier.testTag(tab.tag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (showTopLevelNav && isExpanded) {
          NavigationRail {
            TOP_TABS.forEach { tab ->
              val selected = currentRoute == tab.route
              val label = stringResource(tab.labelRes)
              NavigationRailItem(
                selected = selected,
                onClick = {
                  navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                      saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = { Icon(tab.icon, contentDescription = label) },
                label = { Text(label) },
                modifier = Modifier.testTag(tab.tag),
              )
            }
          }
        }

        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Column(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            when (val ui = dashboardState) {
              UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
              }
              is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                  EmptyStateCard(
                    icon = Icons.Filled.SportsSoccer,
                    title = "Ошибка загрузки",
                    subtitle = ui.message,
                  )
                }
              }
              is UiState.Success -> {
                val data = ui.data
                NavHost(
                  navController = navController,
                  startDestination = Routes.MATCHES,
                  modifier = Modifier.fillMaxSize(),
                ) {
                  composable(Routes.MATCHES) {
                    MatchesHubScreen(
                      data = data,
                      viewModel = viewModel,
                      notificationsEnabled = notificationsEnabled,
                      onOpenMatch = { id -> navController.navigate(Routes.matchDetail(id)) },
                      onOpenTeam = { id -> navController.navigate(Routes.teamDetail(id)) },
                      onOpenLeague = { id -> navController.navigate(Routes.leagueDetail(id)) },
                    )
                  }
                  composable(Routes.LEAGUES) {
                    LeaguesListScreen(
                      data = data,
                      viewModel = viewModel,
                      onOpenLeague = { id -> navController.navigate(Routes.leagueDetail(id)) },
                    )
                  }
                  composable(Routes.TEAMS) {
                    TeamsListScreen(
                      data = data,
                      viewModel = viewModel,
                      onOpenTeam = { id -> navController.navigate(Routes.teamDetail(id)) },
                    )
                  }
                  composable(Routes.PROFILE) {
                    ProfileScreen(
                      data = data,
                      viewModel = viewModel,
                      onOpenTeam = { id -> navController.navigate(Routes.teamDetail(id)) },
                    )
                  }
                  composable(
                    route = Routes.TEAM_DETAIL,
                    arguments = listOf(navArgument("teamId") { type = NavType.StringType }),
                  ) { entry ->
                    val teamId = entry.arguments?.getString("teamId") ?: ""
                    TeamDetailScreen(
                      teamId = teamId,
                      data = data,
                      viewModel = viewModel,
                      onBack = { navController.popBackStack() },
                      onOpenMatch = { id -> navController.navigate(Routes.matchDetail(id)) },
                    )
                  }
                  composable(
                    route = Routes.LEAGUE_DETAIL,
                    arguments = listOf(navArgument("leagueId") { type = NavType.StringType }),
                  ) { entry ->
                    val leagueId = entry.arguments?.getString("leagueId") ?: ""
                    LeagueDetailScreen(
                      leagueId = leagueId,
                      data = data,
                      viewModel = viewModel,
                      onBack = { navController.popBackStack() },
                      onOpenMatch = { id -> navController.navigate(Routes.matchDetail(id)) },
                      onOpenTeam = { id -> navController.navigate(Routes.teamDetail(id)) },
                    )
                  }
                  composable(
                    route = Routes.MATCH_DETAIL,
                    arguments = listOf(navArgument("matchId") { type = NavType.StringType }),
                  ) { entry ->
                    val matchId = entry.arguments?.getString("matchId") ?: ""
                    MatchDetailScreen(
                      matchId = matchId,
                      data = data,
                      viewModel = viewModel,
                      onBack = { navController.popBackStack() },
                      onOpenTeam = { id -> navController.navigate(Routes.teamDetail(id)) },
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
