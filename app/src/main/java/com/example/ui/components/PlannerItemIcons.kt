package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector

data class PlannerIconPreset(
    val key: String?,
    val label: String,
    val icon: ImageVector?
)

object PlannerItemIcons {
    val presets: List<PlannerIconPreset> = listOf(
        PlannerIconPreset(key = null, label = "Auto", icon = null),
        PlannerIconPreset(key = "work", label = "Trabajo", icon = Icons.Rounded.LaptopMac),
        PlannerIconPreset(key = "focus", label = "Foco", icon = Icons.Rounded.Bolt),
        PlannerIconPreset(key = "fitness", label = "Ejercicio", icon = Icons.Rounded.FitnessCenter),
        PlannerIconPreset(key = "book", label = "Lectura", icon = Icons.Rounded.MenuBook),
        PlannerIconPreset(key = "water", label = "Agua", icon = Icons.Rounded.WaterDrop),
        PlannerIconPreset(key = "sleep", label = "Descanso", icon = Icons.Rounded.Bedtime),
        PlannerIconPreset(key = "alarm", label = "Alarma", icon = Icons.Outlined.Alarm),
        PlannerIconPreset(key = "star", label = "Meta", icon = Icons.Rounded.Star),
        PlannerIconPreset(key = "heart", label = "Salud", icon = Icons.Rounded.Favorite),
        PlannerIconPreset(key = "shopping", label = "Compras", icon = Icons.Rounded.ShoppingCart),
        PlannerIconPreset(key = "code", label = "Código", icon = Icons.Rounded.Code)
    )

    fun resolve(key: String?): ImageVector? {
        if (key.isNullOrBlank()) return null
        return presets.firstOrNull { it.key == key }?.icon
    }
}
