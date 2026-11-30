package com.example.breakbuddy.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalDining
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SoupKitchen
import androidx.compose.material.icons.outlined.SportsBaseball
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.breakbuddy.data.CareArea

/** Picture for a mission's icon key (see data/Care.kt). Unknown keys get a star. */
fun careIcon(key: String): ImageVector = when (key) {
    "water" -> Icons.Outlined.WaterDrop
    "stretch" -> Icons.Outlined.SelfImprovement
    "book" -> Icons.AutoMirrored.Outlined.MenuBook
    "snack" -> Icons.Outlined.Restaurant
    "kids" -> Icons.Outlined.ChildCare
    "hug" -> Icons.Outlined.VolunteerActivism
    "call" -> Icons.Outlined.Call
    "chat" -> Icons.AutoMirrored.Outlined.Chat
    "dishes" -> Icons.Outlined.LocalDining
    "laundry" -> Icons.Outlined.LocalLaundryService
    "cook" -> Icons.Outlined.SoupKitchen
    "tidy" -> Icons.Outlined.CleaningServices
    "feed", "paw" -> Icons.Outlined.Pets
    "play" -> Icons.Outlined.SportsBaseball
    "walk" -> Icons.AutoMirrored.Outlined.DirectionsWalk
    "heart" -> Icons.Outlined.FavoriteBorder
    "people" -> Icons.Outlined.FamilyRestroom
    "home" -> Icons.Outlined.Home
    else -> Icons.Outlined.Star
}

/** The area's own icon (Me = heart, My people = family, My home = house, My pets = paw). */
val CareArea.icon: ImageVector get() = careIcon(com.example.breakbuddy.data.CareSetup.defaultIcon(this))

val CareArea.petal: Color get() = Color(color)
val CareArea.softColor: Color get() = Color(soft)
