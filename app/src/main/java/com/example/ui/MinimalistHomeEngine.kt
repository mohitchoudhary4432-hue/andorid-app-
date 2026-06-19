package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.theme.*
import com.example.ui.AppViewModel
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput

// Simple layout navigation state mapping
enum class LauncherState { HOME, MESSAGES, ALL_APPS }

data class FavoriteApp(val displayName: String, val packageName: String)

@Composable
fun MinimalistHomeEngine(
    viewModel: AppViewModel,
    onAppBlocked: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentState by remember { mutableStateOf(LauncherState.HOME) }
    
    // Core friction state variables
    var activeDelayTarget by remember { mutableStateOf<FavoriteApp?>(null) }
    var delayTicksRemaining by remember { mutableIntStateOf(0) }

    // Coroutine tracking loop for the mindful pause countdown
    if (activeDelayTarget != null && delayTicksRemaining > 0) {
        LaunchedEffect(delayTicksRemaining) {
            delay(1000L)
            delayTicksRemaining -= 1
            if (delayTicksRemaining == 0) {
                // Time window cleared out. Fire launcher sequence via central viewmodel
                viewModel.launchApp(context, activeDelayTarget!!.packageName) { pkg, cat ->
                    onAppBlocked(activeDelayTarget!!.displayName, pkg, cat)
                }
                activeDelayTarget = null // Clear interaction lock state
            }
        }
    }

    // Absolute pure black parent canvas preserving OLED resources
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("minimalist_home_engine")
            .pointerInput(currentState) {
                if (currentState == LauncherState.HOME) {
                    detectVerticalDragGestures(
                        onDragEnd = { /* Checked on complete drag swipe cycle */ },
                        onVerticalDrag = { change, dragAmount ->
                            // Negative dragAmount corresponds directly to upward motion vectors
                            if (dragAmount < -20f) {
                                change.consume()
                                currentState = LauncherState.ALL_APPS
                            }
                        }
                    )
                }
            }
    ) {
        if (activeDelayTarget != null) {
            // Friction Interface Overrides normal layout blocks
            MindfulDelayScreen(
                targetAppName = activeDelayTarget!!.displayName,
                ticksRemaining = delayTicksRemaining,
                onCancelEnforced = { activeDelayTarget = null }
            )
        } else {
            // Clean view switching platform execution
            Crossfade(targetState = currentState, label = "EngineStateTransition") { state ->
                when (state) {
                    LauncherState.HOME -> HomeScreenLayout(
                        onNavigateToMessages = { currentState = LauncherState.MESSAGES },
                        onNavigateToAllApps = { currentState = LauncherState.ALL_APPS },
                        onAppLaunchTriggered = { app ->
                            // Intercept launch request to enforce a 5-second mindful delay
                            activeDelayTarget = app
                            delayTicksRemaining = 5
                        }
                    )
                    LauncherState.MESSAGES -> Box(modifier = Modifier.fillMaxSize()) {
                        // Import our live typographic secure activity list
                        MotoMinimalMessageScreen(viewModel = viewModel)
                        
                        // Back system vector drawn cleanly as simple raw text anchor line
                        Text(
                            text = "← back to focus",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Light,
                            color = AegisPrimary,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 32.dp, bottom = 24.dp)
                                .testTag("btn_back_to_focus")
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { currentState = LauncherState.HOME }
                        )
                    }
                    LauncherState.ALL_APPS -> AllAppsTrayLayout(
                        viewModel = viewModel,
                        onBackEnforced = { currentState = LauncherState.HOME },
                        onAppLaunchTriggered = { app ->
                            activeDelayTarget = app
                            delayTicksRemaining = 5
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun HomeScreenLayout(
    onNavigateToMessages: () -> Unit,
    onNavigateToAllApps: () -> Unit,
    onAppLaunchTriggered: (FavoriteApp) -> Unit
) {
    // Whitelist configuration matrix mapping
    val whitelistedFavorites = remember {
        listOf(
            FavoriteApp("phone", "com.google.android.dialer"),
            FavoriteApp("whatsapp", "com.whatsapp"),
            FavoriteApp("chatgpt", "com.openai.chatgpt"),
            FavoriteApp("zoho books", "com.zoho.books"),
            FavoriteApp("chrome", "com.android.chrome")
        )
    }

    var liveTime by remember { mutableStateOf(getFormattedSystemTime()) }
    var liveDate by remember { mutableStateOf(getFormattedSystemDate()) }

    // Live clock update loop running independently
    LaunchedEffect(Unit) {
        while (true) {
            delay(10000L) // Refresh text allocation strings every 10 seconds safely
            liveTime = getFormattedSystemTime()
            liveDate = getFormattedSystemDate()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp)
    ) {
        // Precise Time & Date Typography Matrix
        Text(
            text = liveTime,
            fontSize = 54.sp,
            fontWeight = FontWeight.Thin,
            color = Color(0xFFE5E5EA),
            fontFamily = FontFamily.SansSerif,
            modifier = Modifier.padding(top = 40.dp).testTag("launcher_live_time")
        )
        Text(
            text = liveDate.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = AegisTextSecondary,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 44.dp).testTag("launcher_live_date")
        )

        // Native Stream Entry Proxy Vector
        Text(
            text = "open message stream",
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            color = AegisSecondary,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .padding(bottom = 36.dp)
                .testTag("open_messages_button")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onNavigateToMessages() }
        )

        // Text App List Element Tree
        Text(
            text = "favorites",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            color = Color(0xFF8E8E93),
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.weight(1f).testTag("favorites_list")
        ) {
            items(whitelistedFavorites) { app ->
                Text(
                    text = app.displayName.lowercase(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Light,
                    color = Color(0xFFAEAEB2),
                    fontFamily = FontFamily.SansSerif,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("favorite_item_" + app.displayName)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onAppLaunchTriggered(app) }
                )
            }
        }

        // Search trigger at bottom
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
                .testTag("swipe_up_indicator")
                .clickable { onNavigateToAllApps() }
        ) {
            Text(
                "↑ swipe up or tap for all apps",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Light,
                color = AegisPrimary,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
fun MindfulDelayScreen(
    targetAppName: String,
    ticksRemaining: Int,
    onCancelEnforced: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 32.dp)
            .testTag("mindful_delay_screen"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "taking a mindful pause...",
            fontSize = 13.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = 1.sp,
            color = AegisTextSecondary,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        Text(
            text = "opening $targetAppName in $ticksRemaining seconds",
            fontSize = 20.sp,
            fontWeight = FontWeight.Light,
            lineHeight = 28.sp,
            color = Color(0xFFE5E5EA),
            modifier = Modifier.padding(bottom = 48.dp).testTag("mindful_delay_text")
        )
        Text(
            text = "cancel request",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AegisPrimary,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .testTag("mindful_delay_cancel")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onCancelEnforced() }
        )
    }
}

@Composable
fun MotoMinimalMessageScreen(viewModel: AppViewModel) {
    val auditLogs by viewModel.auditLogs.collectAsState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 32.dp, vertical = 24.dp)
            .testTag("moto_minimal_message_screen")
    ) {
        Text(
            text = "aegis secure activity stream",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AegisPrimary,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(top = 24.dp, bottom = 4.dp)
        )
        
        Text(
            text = "chronological action & policy intercepts",
            fontSize = 10.sp,
            fontWeight = FontWeight.Light,
            color = AegisTextSecondary,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 24.dp)
        )
        
        if (auditLogs.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No recorded events in log vault.",
                    color = AegisTextDim,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(auditLogs.take(50)) { log ->
                    val timeStr = remember(log.timestamp) {
                        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp))
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "[$timeStr] ${log.eventType.lowercase()}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (log.eventType in listOf("TAMPER_DETECTED", "LAUNCH_BLOCKED")) AegisError else AegisSecondary,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = log.details.lowercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Light,
                            color = Color(0xFFAEAEB2),
                            fontFamily = FontFamily.SansSerif,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(64.dp))
    }
}

private fun getFormattedSystemTime(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
private fun getFormattedSystemDate(): String = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
