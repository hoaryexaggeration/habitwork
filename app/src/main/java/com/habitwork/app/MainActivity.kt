package com.habitwork.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.habitwork.app.account.ui.AccountScreen
import com.habitwork.app.backup.ui.BackupScreen
import com.habitwork.app.backup.ui.BackupUploadScreen
import com.habitwork.app.backup.ui.RestoreScreen
import com.habitwork.app.analytics.ui.AnalyticsScreen
import com.habitwork.app.calendar.ui.CalendarScreen
import com.habitwork.app.friends.ui.FriendsScreen
import com.habitwork.app.contacts.ui.ContactsScreen
import com.habitwork.app.focus.ui.FocusScreen
import com.habitwork.app.home.ui.HomeScreen
import com.habitwork.app.planner.ui.PlannerScreen
import com.habitwork.app.profile.ui.ProfileScreen
import com.habitwork.app.review.ui.ReviewScreen
import com.habitwork.app.social.ui.ChallengeDetailScreen
import com.habitwork.app.social.ui.SocialScreen
import com.habitwork.app.streaks.ui.StreaksScreen
import com.habitwork.app.ui.components.AnimatedTabIcon
import com.habitwork.app.ui.theme.HabitWorkTheme

class MainActivity : ComponentActivity() {
    companion object {
        val pendingOpenFocus = mutableStateOf(false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(com.habitwork.app.alarm.FocusNotifications.EXTRA_OPEN_FOCUS, false) == true) {
            pendingOpenFocus.value = true
        }
        setContent {
            HabitWorkTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    HabitWorkNavHost()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(com.habitwork.app.alarm.FocusNotifications.EXTRA_OPEN_FOCUS, false)) {
            pendingOpenFocus.value = true
        }
    }
}

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Default.Home),
    PLANNER("planner", "Planner", Icons.AutoMirrored.Filled.EventNote),
    FOCUS("focus", "Focus", Icons.Default.PlayArrow),
    SOCIAL("social", "Social", Icons.Default.Groups)
}

const val CALENDAR_ROUTE = "calendar"
const val ANALYTICS_ROUTE = "analytics"

const val STREAKS_ROUTE = "streaks"
const val PROFILE_ROUTE = "profile"
const val ACCOUNT_ROUTE = "account?fromBackup={fromBackup}"
const val BACKUP_ROUTE = "backup"
const val BACKUP_UPLOAD_ROUTE = "backup/upload?overwrite={overwrite}"
const val RESTORE_ROUTE = "backup/restore"
private const val ACCOUNT_ROUTE_PATTERN = "account?fromBackup={fromBackup}"
private fun accountRoute(fromBackup: Boolean = false) = "account?fromBackup=$fromBackup"
const val FRIENDS_ROUTE = "friends"
const val ALLIES_ROUTE = "allies"
const val REVIEW_ROUTE = "review"
const val CHALLENGE_ROUTE = "challenge/{challengeId}"
private const val ALLIES_ROUTE_PATTERN = "allies?add={add}"

@Composable
fun HabitWorkNavHost() {
    val navController = rememberNavController()
    val openFocus by MainActivity.pendingOpenFocus
    LaunchedEffect(openFocus) {
        if (openFocus) {
            navController.navigate(Tab.FOCUS.route) { launchSingleTop = true }
            MainActivity.pendingOpenFocus.value = false
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Tab.HOME.route
    val showBottomBar = Tab.values().any { it.route == currentRoute }

    fun navigateToTab(tab: Tab) {
        if (currentRoute != tab.route) {
            navController.navigate(tab.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Tab.HOME.route,
            modifier = Modifier.weight(1f)
        ) {
            composable(Tab.HOME.route) {
                HomeScreen(
                    onOpenProfile = {
                        navController.navigate(PROFILE_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    onOpenStreaks = {
                        navController.navigate(STREAKS_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    onOpenPlanner = { navigateToTab(Tab.PLANNER) },
                    onOpenCalendar = {
                        navController.navigate(CALENDAR_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    onOpenAnalytics = {
                        navController.navigate(ANALYTICS_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    onOpenReview = {
                        navController.navigate(REVIEW_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(ANALYTICS_ROUTE) {
                AnalyticsScreen(onBack = { navController.popBackStack() })
            }
            composable(Tab.PLANNER.route) { PlannerScreen() }
            composable(CALENDAR_ROUTE) {
                CalendarScreen(onBack = { navController.popBackStack() })
            }
            composable(Tab.FOCUS.route) { FocusScreen() }
            composable(Tab.SOCIAL.route) {
                SocialScreen(
                    onOpenAccount = {
                        navController.navigate(accountRoute()) {
                            launchSingleTop = true
                        }
                    },
                    onOpenChallenge = { challengeId ->
                        navController.navigate("challenge/${android.net.Uri.encode(challengeId)}") {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(REVIEW_ROUTE) {
                ReviewScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = CHALLENGE_ROUTE,
                arguments = listOf(navArgument("challengeId") { type = NavType.StringType }),
            ) { entry ->
                ChallengeDetailScreen(
                    challengeId = entry.arguments?.getString("challengeId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable(STREAKS_ROUTE) {
                StreaksScreen(onBack = { navController.popBackStack() })
            }
            composable(PROFILE_ROUTE) {
                ProfileScreen(
                    onBack = { navController.popBackStack() },
                    onAddAlly = {
                        navController.navigate("$ALLIES_ROUTE?add=true") {
                            launchSingleTop = true
                        }
                    },
                    onManageAllies = {
                        navController.navigate("$ALLIES_ROUTE?add=false") {
                            launchSingleTop = true
                        }
                    },
                    onOpenAnalytics = {
                        navController.navigate(ANALYTICS_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    onOpenAccount = {
                        navController.navigate(accountRoute()) {
                            launchSingleTop = true
                        }
                    },
                    onOpenFriends = {
                        navController.navigate(FRIENDS_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    onOpenReview = {
                        navController.navigate(REVIEW_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    onOpenBackup = {
                        navController.navigate(BACKUP_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(
                route = ACCOUNT_ROUTE,
                arguments = listOf(
                    navArgument("fromBackup") {
                        type = NavType.BoolType
                        defaultValue = false
                    }
                )
            ) { entry ->
                AccountScreen(
                    onBack = { navController.popBackStack() },
                    fromBackup = entry.arguments?.getBoolean("fromBackup") ?: false,
                    onOpenFriends = {
                        navController.navigate(FRIENDS_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    onOpenBackup = {
                        navController.navigate(BACKUP_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(BACKUP_ROUTE) {
                BackupScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAccount = {
                        navController.navigate(accountRoute(fromBackup = true)) {
                            launchSingleTop = true
                        }
                    },
                    onOpenUpload = { overwrite ->
                        navController.navigate("backup/upload?overwrite=$overwrite") {
                            launchSingleTop = true
                        }
                    },
                    onOpenRestore = {
                        navController.navigate(RESTORE_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(
                route = BACKUP_UPLOAD_ROUTE,
                arguments = listOf(
                    navArgument("overwrite") {
                        type = NavType.BoolType
                        defaultValue = false
                    }
                )
            ) { entry ->
                BackupUploadScreen(
                    overwrite = entry.arguments?.getBoolean("overwrite") ?: false,
                    onBack = { navController.popBackStack() },
                    onOpenRestore = {
                        navController.navigate(RESTORE_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    onOpenAccount = {
                        navController.navigate(accountRoute(fromBackup = true)) {
                            launchSingleTop = true
                        }
                    },
                    onDone = { navController.popBackStack() },
                )
            }
            composable(RESTORE_ROUTE) {
                RestoreScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAccount = {
                        navController.navigate(accountRoute(fromBackup = true)) {
                            launchSingleTop = true
                        }
                    },
                    onTurnOnBackup = {
                        navController.navigate(BACKUP_ROUTE) {
                            popUpTo(BACKUP_ROUTE) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onDone = {
                        if (!navController.popBackStack(PROFILE_ROUTE, false)) {
                            navController.popBackStack()
                        }
                    },
                )
            }
            composable(FRIENDS_ROUTE) {
                FriendsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAccount = {
                        navController.navigate(accountRoute()) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(
                route = ALLIES_ROUTE_PATTERN,
                arguments = listOf(
                    navArgument("add") {
                        type = NavType.BoolType
                        defaultValue = false
                    }
                )
            ) { entry ->
                ContactsScreen(
                    onBack = { navController.popBackStack() },
                    openAddOnStart = entry.arguments?.getBoolean("add") ?: false
                )
            }
        }

        if (showBottomBar) {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Tab.values().forEach { tab ->
                    val selected = currentRoute == tab.route
                    val colors = tabColors(tab)
                    NavigationBarItem(
                        icon = {
                            AnimatedTabIcon(
                                icon = tab.icon,
                                colors = colors,
                                selected = selected,
                                contentDescription = tab.label,
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            )
                        },
                        selected = selected,
                        onClick = { navigateToTab(tab) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = colors.first(),
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = Color.Transparent,
                        )
                    )
                }
            }
        }
    }
}

private fun tabColors(tab: Tab): List<Color> = when (tab) {
    Tab.HOME -> listOf(Color(0xFFFFB703), Color(0xFFFF7A1A))
    Tab.PLANNER -> listOf(Color(0xFF4D8BFF), Color(0xFF22D3EE))

    Tab.FOCUS -> listOf(Color(0xFFA77BFF), Color(0xFFFF5C8A))
    Tab.SOCIAL -> listOf(Color(0xFF22C55E), Color(0xFF22D3EE))
}
