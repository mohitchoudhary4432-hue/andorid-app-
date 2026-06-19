package com.example.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.AppViewModel

@Composable
fun AllAppsTrayLayout(
    viewModel: AppViewModel,
    onBackEnforced: () -> Unit,
    onAppLaunchTriggered: (FavoriteApp) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    
    // Collect launchable applications from the central viewmodel flow state
    val launchableApps by viewModel.launchableApps.collectAsState()
    
    // Map and strip favorites out to protect focus allocation boundaries
    val installedAppsList = remember(launchableApps) {
        launchableApps.map {
            FavoriteApp(
                displayName = it.appName,
                packageName = it.packageName
            )
        }
        .filter { it.displayName.lowercase() != "minimalist phone" }
        .sortedBy { it.displayName.lowercase() }
    }

    // Filter matching active search parameters
    val filteredApps = remember(searchQuery, installedAppsList) {
        if (searchQuery.trim().isEmpty()) {
            installedAppsList
        } else {
            installedAppsList.filter { it.displayName.lowercase().contains(searchQuery.trim().lowercase()) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 32.dp, vertical = 24.dp)
            .testTag("all_apps_tray_layout")
    ) {
        
        // Plain Search Field Intermediary View State - Stripped of Material borders/boxes
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 40.dp)
        ) {
            if (searchQuery.isEmpty()) {
                Text(
                    text = "type to search app...",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraLight,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF48484A)
                )
            }
            
            BasicTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                textStyle = TextStyle(
                    color = Color(0xFFE5E5EA),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Light,
                    fontFamily = FontFamily.Monospace
                ),
                cursorBrush = SolidColor(AegisPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_tray_search_field")
            )
        }

        // Alphabetical List Output Panel
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("all_apps_list")
        ) {
            items(filteredApps) { app ->
                Text(
                    text = app.displayName.lowercase(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Light,
                    color = Color(0xFFAEAEB2),
                    fontFamily = FontFamily.SansSerif,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_tray_item_" + app.packageName)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onAppLaunchTriggered(app) }
                )
            }
        }

        // Typographic Back Button
        Text(
            text = "← close tray",
            fontSize = 13.sp,
            fontWeight = FontWeight.Light,
            color = AegisPrimary,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .align(Alignment.Start)
                .padding(top = 16.dp, bottom = 8.dp)
                .testTag("btn_close_tray")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onBackEnforced() }
        )
    }
}
