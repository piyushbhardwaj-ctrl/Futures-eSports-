package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.UiState
import com.example.data.repository.EsportsRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.PlayerOnboardingScreen
import com.example.ui.auth.signOut
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MyMatchesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TeamsScreen
import com.example.ui.screens.TournamentDetailScreen
import com.example.ui.screens.TournamentsScreen
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FuturesEsportsTheme
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.EsportsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val TOURNAMENTS = "tournaments"
    const val MY_MATCHES = "my_matches"
    const val LEADERBOARD = "leaderboard"
    const val PROFILE = "profile"
    const val TOURNAMENT_DETAIL = "tournament_detail/{tournamentId}"
    const val TEAMS = "teams"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN = "admin"

    fun tournamentDetail(id: String) = "tournament_detail/$id"
}

private data class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomTabs = listOf(
    BottomNavTab(Routes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavTab(Routes.TOURNAMENTS, R.string.nav_tournaments, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_tournaments"),
    BottomNavTab(Routes.MY_MATCHES, R.string.nav_matches, Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, "nav_my_matches"),
    BottomNavTab(Routes.LEADERBOARD, R.string.nav_leaderboard, Icons.Filled.Leaderboard, Icons.Outlined.Leaderboard, "nav_leaderboard"),
    BottomNavTab(Routes.PROFILE, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            FuturesEsportsTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedEsportsRoot(currentUserId = uid)
        }
    }
}

@Composable
private fun AuthenticatedEsportsRoot(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: EsportsViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                EsportsViewModel(EsportsRepository(db), currentUserId)
            }
        }
    )

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val handleSignOut: () -> Unit = {
        signOut(credentialManager = credentialManager, scope = scope)
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = ElectricBlue)
            }
        }
        is UiState.Error -> {
            PlayerOnboardingScreen(
                isSaving = isBusy,
                errorMessage = pState.message,
                onSaveProfile = { fullName, username, mobile, dob, avatarKey, avatarData, gamingIds ->
                    viewModel.createUserProfile(fullName, username, mobile, dob, avatarKey, avatarData, gamingIds)
                },
                onSignOut = handleSignOut
            )
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                PlayerOnboardingScreen(
                    isSaving = isBusy,
                    errorMessage = actionMessage,
                    onSaveProfile = { fullName, username, mobile, dob, avatarKey, avatarData, gamingIds ->
                        viewModel.createUserProfile(fullName, username, mobile, dob, avatarKey, avatarData, gamingIds)
                    },
                    onSignOut = handleSignOut
                )
            } else {
                FuturesEsportsMainShell(
                    viewModel = viewModel,
                    profile = profile,
                    isAdmin = isAdmin,
                    isBusy = isBusy,
                    snackbarHostState = snackbarHostState,
                    onSignOut = handleSignOut
                )
            }
        }
    }
}

@Composable
private fun FuturesEsportsMainShell(
    viewModel: EsportsViewModel,
    profile: com.example.data.model.UserProfile,
    isAdmin: Boolean,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val gamesState by viewModel.games.collectAsStateWithLifecycle()
    val tournamentsState by viewModel.tournaments.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcements.collectAsStateWithLifecycle()
    val registrationsState by viewModel.myRegistrations.collectAsStateWithLifecycle()
    val playerRegistrationsState by viewModel.myPlayerRegistrations.collectAsStateWithLifecycle()
    val matchAssignmentsState by viewModel.myMatchAssignments.collectAsStateWithLifecycle()
    val publicTeamsState by viewModel.publicTeams.collectAsStateWithLifecycle()
    val myTeamsState by viewModel.myTeams.collectAsStateWithLifecycle()
    val invitesState by viewModel.teamInvites.collectAsStateWithLifecycle()
    val matchesState by viewModel.myMatches.collectAsStateWithLifecycle()
    val resultsState by viewModel.myMatchResults.collectAsStateWithLifecycle()
    val publishedResultsState by viewModel.publishedResults.collectAsStateWithLifecycle()
    val selectedTourPlayersState by viewModel.selectedTournamentPlayers.collectAsStateWithLifecycle()
    val selectedTourAllocsState by viewModel.selectedTournamentAllocations.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboard.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val credentialsCache by viewModel.credentialsCache.collectAsStateWithLifecycle()

    val adminUsersState by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminTournamentsState by viewModel.adminTournaments.collectAsStateWithLifecycle()
    val adminRegistrationsState by viewModel.adminRegistrations.collectAsStateWithLifecycle()
    val adminPlayerRegistrationsState by viewModel.adminPlayerRegistrations.collectAsStateWithLifecycle()
    val adminPlayerAllocationsState by viewModel.adminPlayerAllocations.collectAsStateWithLifecycle()
    val adminMatchesState by viewModel.adminMatches.collectAsStateWithLifecycle()
    val adminResultsState by viewModel.adminMatchResults.collectAsStateWithLifecycle()
    val adminTournamentResultsState by viewModel.adminTournamentResults.collectAsStateWithLifecycle()
    val adminAuditLogsState by viewModel.adminAuditLogs.collectAsStateWithLifecycle()
    val adminResultAuditLogsState by viewModel.adminResultAuditLogs.collectAsStateWithLifecycle()

    val myRegistrations = (registrationsState as? UiState.Success)?.data ?: emptyList()
    val myPlayerRegistrations = (playerRegistrationsState as? UiState.Success)?.data ?: emptyList()
    val myMatchAssignments = (matchAssignmentsState as? UiState.Success)?.data ?: emptyList()
    val myTeams = (myTeamsState as? UiState.Success)?.data ?: emptyList()
    val teamInvites = (invitesState as? UiState.Success)?.data ?: emptyList()
    val myResults = (resultsState as? UiState.Success)?.data ?: emptyList()
    val leaderboardList = (leaderboardState as? UiState.Success)?.data ?: emptyList()
    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadNotifCount = remember(notifications) { notifications.count { !it.readFlag } }

    val showMainNav = currentRoute in bottomTabs.map { it.route }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showMainNav && !useRail) {
                    NavigationBar(
                        containerColor = ObsidianCard
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricBlue,
                                    selectedTextColor = ElectricBlue,
                                    indicatorColor = ElectricBlue.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showMainNav && useRail) {
                    NavigationRail(
                        containerColor = ObsidianCard
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricBlue,
                                    selectedTextColor = ElectricBlue,
                                    indicatorColor = ElectricBlue.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            profile = profile,
                            isAdmin = isAdmin,
                            unreadNotificationCount = unreadNotifCount,
                            tournamentsState = tournamentsState,
                            gamesState = gamesState,
                            announcementsState = announcementsState,
                            leaderboardState = leaderboardState,
                            myRegistrations = myRegistrations,
                            myPlayerRegistrations = myPlayerRegistrations,
                            onOpenTournament = { t -> navController.navigate(Routes.tournamentDetail(t.id)) },
                            onOpenTournamentsTab = { navigateToTab(Routes.TOURNAMENTS) },
                            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                            onOpenProfile = { navigateToTab(Routes.PROFILE) },
                            onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                            onSeedCatalog = { viewModel.seedCatalog() }
                        )
                    }

                    composable(Routes.TOURNAMENTS) {
                        TournamentsScreen(
                            tournamentsState = tournamentsState,
                            gamesState = gamesState,
                            myRegistrations = myRegistrations,
                            myPlayerRegistrations = myPlayerRegistrations,
                            onOpenTournament = { t -> navController.navigate(Routes.tournamentDetail(t.id)) }
                        )
                    }

                    composable(Routes.TOURNAMENT_DETAIL) { entry ->
                        val tourId = entry.arguments?.getString("tournamentId").orEmpty()
                        LaunchedEffect(tourId) {
                            if (tourId.isNotBlank()) {
                                viewModel.selectTournamentForDetail(tourId)
                            }
                        }
                        val allTours = (tournamentsState as? UiState.Success)?.data ?: emptyList()
                        val tournament = allTours.firstOrNull { it.id == tourId }
                        val existingLegacyReg = myRegistrations.firstOrNull {
                            it.tournamentId == tourId && it.status != "CANCELLED" && it.status != "REJECTED"
                        }
                        val existingOpenReg = myPlayerRegistrations.firstOrNull {
                            it.tournamentId == tourId && it.status != "CANCELLED" && it.status != "REJECTED"
                        }
                        if (tournament != null) {
                            TournamentDetailScreen(
                                tournament = tournament,
                                profile = profile,
                                existingLegacyRegistration = existingLegacyReg,
                                existingOpenRegistration = existingOpenReg,
                                registeredPlayersState = selectedTourPlayersState,
                                allocationsState = selectedTourAllocsState,
                                isBusy = isBusy,
                                onBack = { navController.popBackStack() },
                                onConfirmOpenRegistration = { ign, gameId, onDone ->
                                    viewModel.registerOpenPlayer(
                                        tournament = tournament,
                                        playerUsername = profile.username,
                                        inGameName = ign,
                                        inGameId = gameId,
                                        onSuccess = onDone
                                    )
                                }
                            )
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = ElectricBlue)
                            }
                        }
                    }

                    composable(Routes.MY_MATCHES) {
                        MyMatchesScreen(
                            profile = profile,
                            registrationsState = registrationsState,
                            playerRegistrationsState = playerRegistrationsState,
                            matchAssignmentsState = matchAssignmentsState,
                            matchesState = matchesState,
                            resultsState = resultsState,
                            publishedResultsState = publishedResultsState,
                            myTeams = myTeams,
                            credentialsCache = credentialsCache,
                            isBusy = isBusy,
                            onRevealCredentials = { matchId -> viewModel.loadMatchCredentials(matchId) },
                            onCancelRegistration = { regId -> viewModel.cancelRegistration(regId) },
                            onCancelOpenRegistration = { regId -> viewModel.cancelOpenRegistration(regId) },
                            onSubmitResult = { match, teamId, teamName, placement, kills, screenshot, onDone ->
                                viewModel.submitMatchResult(
                                    match = match,
                                    playerUsername = profile.username,
                                    teamId = teamId,
                                    teamName = teamName,
                                    placement = placement,
                                    kills = kills,
                                    screenshotData = screenshot,
                                    onSuccess = onDone
                                )
                            },
                            onDisputeResult = { id, reason -> viewModel.disputeMatchResult(id, reason) },
                            onCopiedToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    }

                    composable(Routes.LEADERBOARD) {
                        LeaderboardScreen(
                            leaderboardState = leaderboardState,
                            teamsState = publicTeamsState,
                            gamesState = gamesState,
                            publishedResultsState = publishedResultsState
                        )
                    }

                    composable(Routes.PROFILE) {
                        ProfileScreen(
                            profile = profile,
                            isAdmin = isAdmin,
                            leaderboard = leaderboardList,
                            myTeams = myTeams,
                            teamInvitesCount = teamInvites.size,
                            myRegistrations = myRegistrations,
                            myPlayerRegistrations = myPlayerRegistrations,
                            myMatchAssignments = myMatchAssignments,
                            myMatchResults = myResults,
                            isBusy = isBusy,
                            onUpdateProfile = { fullName, username, mobile, dob, avatar, gamingIds, rememberLogin ->
                                viewModel.updateUserProfile(
                                    fullName, username, mobile, dob, profile.avatarKey, avatar, gamingIds, rememberLogin
                                )
                            },
                            onOpenTeams = { navController.navigate(Routes.TEAMS) },
                            onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                            onSignOut = onSignOut
                        )
                    }

                    composable(Routes.TEAMS) {
                        TeamsScreen(
                            currentUserId = viewModel.currentUserId,
                            profile = profile,
                            myTeamsState = myTeamsState,
                            invitesState = invitesState,
                            registeredPlayersState = leaderboardState,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onCreateTeam = { name, tag, desc, logo ->
                                viewModel.createTeam(name, tag, desc, profile.username, logo)
                            },
                            onInvitePlayer = { team, uid, uname -> viewModel.invitePlayerToTeam(team, uid, uname) },
                            onRespondInvite = { team, accept -> viewModel.respondToTeamInvite(team, profile.username, accept) },
                            onRemoveMember = { team, uid, uname -> viewModel.removeTeamMember(team, uid, uname) },
                            onDeleteTeam = { teamId -> viewModel.deleteTeam(teamId) }
                        )
                    }

                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(
                            notificationsState = notificationsState,
                            onBack = { navController.popBackStack() },
                            onMarkRead = { id -> viewModel.markNotificationRead(id) },
                            onMarkAllRead = { list -> viewModel.markAllNotificationsRead(list) }
                        )
                    }

                    composable(Routes.ADMIN) {
                        AdminScreen(
                            isAdmin = isAdmin,
                            gamesState = gamesState,
                            usersState = adminUsersState,
                            tournamentsState = adminTournamentsState,
                            registrationsState = adminRegistrationsState,
                            playerRegistrationsState = adminPlayerRegistrationsState,
                            playerAllocationsState = adminPlayerAllocationsState,
                            matchesState = adminMatchesState,
                            resultsState = adminResultsState,
                            tournamentResultsState = adminTournamentResultsState,
                            teamsState = publicTeamsState,
                            auditLogsState = adminAuditLogsState,
                            resultAuditLogsState = adminResultAuditLogsState,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onSeedCatalog = { viewModel.seedCatalog() },
                            onSaveTournament = { existingId, title, code, gameId, gameName, bannerKey, desc, rules, reqs, prize, perKill, dist, type, persp, map, mode, slots, start, deadline, status, manual, featured, published, onDone ->
                                viewModel.adminSaveTournament(
                                    existingId, title, code, gameId, gameName, bannerKey, desc, rules, reqs,
                                    prize, perKill, dist, type, persp, map, mode, slots, start, deadline,
                                    status, manual, featured, published, onDone
                                )
                            },
                            onDeleteTournament = { t -> viewModel.adminDeleteTournament(t) },
                            onReviewRegistration = { reg, st -> viewModel.adminReviewRegistration(reg, st) },
                            onReviewOpenRegistration = { reg, st -> viewModel.adminReviewOpenRegistration(reg, st) },
                            onAssignDuoOrSquad = { tour, existingAllocId, teamNum, teamName, selectedRegs, matchNum, matchRoom, onDone ->
                                viewModel.adminAssignDuoOrSquad(tour, existingAllocId, teamNum, teamName, selectedRegs, matchNum, matchRoom, onDone)
                            },
                            onRemoveAllocation = { alloc -> viewModel.adminRemoveAllocation(alloc) },
                            onSaveResultDraft = { existingId, tour, matchNum, cat, mapName, matchDate, pUid, pName, tName, allocId, igId, rank, kills, pPts, kPts, screenshot, onSaved ->
                                viewModel.adminSaveTournamentResultDraft(
                                    existingId, tour, matchNum, cat, mapName, matchDate, pUid, pName, tName,
                                    allocId, igId, rank, kills, pPts, kPts, screenshot, onSaved
                                )
                            },
                            onPublishTournamentResults = { entries, onDone ->
                                viewModel.adminPublishTournamentResults(entries, onDone)
                            },
                            onDeleteTournamentResult = { entry -> viewModel.adminDeleteTournamentResult(entry) },
                            onSaveMatchRoom = { existingMatchId, tour, matchNum, roomId, roomPass, releaseMillis, releasedNow, status, uids, teamNames, onDone ->
                                viewModel.adminSaveMatchRoom(
                                    existingMatchId, tour, matchNum, roomId, roomPass, releaseMillis, releasedNow, status, uids, teamNames, onDone
                                )
                            },
                            onVerifyResult = { res, approve, placement, kills, pts, notes ->
                                viewModel.adminVerifyResult(res, approve, placement, kills, pts, notes)
                            },
                            onUpdateUserStatus = { user, susp, admin ->
                                viewModel.adminUpdateUserStatus(user, susp, admin)
                            },
                            onPublishAnnouncement = { title, body, cat, pinned ->
                                viewModel.adminPublishAnnouncement(title, body, cat, pinned)
                            }
                        )
                    }
                }
            }
        }
    }
}
