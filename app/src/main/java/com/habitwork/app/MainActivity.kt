package com.habitwork.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.habitwork.app.contacts.ui.ContactsScreen
import com.habitwork.app.planner.ui.PlannerScreen
import com.habitwork.app.review.ui.ReviewScreen
import com.habitwork.app.streaks.ui.StreaksScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
}

private val HabitWorkColorScheme = darkColorScheme(
    primary = Color(0xFF7C5CFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2D2440),
    onPrimaryContainer = Color(0xFFD9CCFF),
    secondary = Color(0xFF00D4AA),
    onSecondary = Color(0xFF0E1116),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFE8E8E8),
    surface = Color(0xFF14181F),
    onSurface = Color(0xFFE8E8E8),
    surfaceVariant = Color(0xFF1E242D),
    onSurfaceVariant = Color(0xFFA0A8B8),
    outline = Color(0xFF2D3440),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF0E1116),
)

@Composable
fun HabitWorkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HabitWorkColorScheme,
        content = content
    )
}

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    STREAKS("streaks", "Streaks", Icons.Default.LocalFireDepartment),
    PLANNER("planner", "Planner", Icons.Default.EventNote),
    REVIEW("review", "Review", Icons.Default.Checklist),
    CONTACTS("contacts", "Allies", Icons.Default.Group)
}

@Composable
fun HabitWorkNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Tab.STREAKS.route

    Column(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Tab.STREAKS.route,
            modifier = Modifier.weight(1f)
        ) {
            composable(Tab.STREAKS.route) { StreaksScreen() }
            composable(Tab.PLANNER.route) { PlannerScreen() }
            composable(Tab.REVIEW.route) { ReviewScreen() }
            composable(Tab.CONTACTS.route) { ContactsScreen() }
        }

        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            Tab.values().forEach { tab ->
                NavigationBarItem(
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    label = { Text(tab.label, fontSize = 12.sp) },
                    selected = currentRoute == tab.route,
                    onClick = {
                        if (currentRoute != tab.route) {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }
        }
    }
}
