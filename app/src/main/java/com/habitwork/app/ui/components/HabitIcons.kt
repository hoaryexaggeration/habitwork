package com.habitwork.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector

data class HabitIconOption(val name: String, val icon: ImageVector)

object HabitIconCatalog {
    val options: List<HabitIconOption> = listOf(
        HabitIconOption("fire", Icons.Default.LocalFireDepartment),
        HabitIconOption("star", Icons.Default.Star),
        HabitIconOption("heart", Icons.Default.Favorite),
        HabitIconOption("check", Icons.Default.CheckCircle),
        HabitIconOption("fitness", Icons.Default.FitnessCenter),
        HabitIconOption("run", Icons.Default.DirectionsRun),
        HabitIconOption("self", Icons.Default.SelfImprovement),
        HabitIconOption("mind", Icons.Default.Psychology),
        HabitIconOption("book", Icons.Default.Book),
        HabitIconOption("study", Icons.Default.AutoStories),
        HabitIconOption("water", Icons.Default.WaterDrop),
        HabitIconOption("food", Icons.Default.Restaurant),
        HabitIconOption("sleep", Icons.Default.Bedtime),
        HabitIconOption("money", Icons.Default.Savings),
        HabitIconOption("work", Icons.Default.Work),
        HabitIconOption("music", Icons.Default.MusicNote),
        HabitIconOption("art", Icons.Default.Brush),
        HabitIconOption("code", Icons.Default.Code),
    )

    fun iconFor(name: String?, isAbstinence: Boolean): ImageVector {
        val found = options.firstOrNull { it.name == name }?.icon
        if (found != null) return found
        return if (isAbstinence) Icons.Default.CheckCircle else Icons.Default.LocalFireDepartment
    }
}