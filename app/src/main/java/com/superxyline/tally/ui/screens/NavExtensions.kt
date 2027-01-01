package com.superxyline.tally.ui.screens

import androidx.navigation.NavController

fun androidx.navigation.NavController.navigateSingle(route: String) {
    navigate(route) { launchSingleTop = true }
}
