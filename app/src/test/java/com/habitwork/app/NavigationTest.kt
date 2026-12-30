package com.habitwork.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationTest {

    @Test
    fun bottomTabsAreHomeHabitsPlanFocusSocial() {
        assertEquals(
            listOf("Home", "Habits", "Plan", "Focus", "Social"),
            Tab.values().map { it.label },
        )
        assertEquals(
            listOf("home", "habits", "plan", "focus", "social"),
            Tab.values().map { it.route },
        )
    }

    @Test
    fun tabRoutesAreUnique() {
        val routes = Tab.values().map { it.route }
        assertEquals(routes.size, routes.toSet().size)
        assertTrue(routes.all { it.isNotBlank() })
    }

    @Test
    fun secondaryRoutesStayReachable() {
        val routes = listOf(
            CALENDAR_ROUTE,
            ANALYTICS_ROUTE,
            PROFILE_ROUTE,
            SETTINGS_ROUTE,
            ACCOUNT_ROUTE,
            BACKUP_ROUTE,
            RESTORE_ROUTE,
            FRIENDS_ROUTE,
            ALLIES_ROUTE,
            REVIEW_ROUTE,
            CHALLENGE_ROUTE,
        )
        assertEquals(routes.size, routes.toSet().size)
        assertTrue(routes.all { it.isNotBlank() })
        assertTrue(Tab.values().map { it.route }.none { it in routes })
    }
}
