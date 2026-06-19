package com.example.ui

import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.widget.ImageView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

// ==================== 1. EXECUTIVE TAB ====================
@Composable
fun DashboardScreen(viewModel: AppViewModel) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val systemMessage by viewModel.uiFlowMessage.collectAsState()

    // Handle system feedback toast via snackbars
    LaunchedEffect(systemMessage) {
        systemMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearUiMessage()
        }
    }

    // --- State and Collections ---
    val contracts by viewModel.contracts.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    val focusSessions by viewModel.focusSessions.collectAsState()
    val screenTimes by viewModel.screenTimeLogs.collectAsState()
    val habits by viewModel.habits.collectAsState()
    val assets by viewModel.assetsState.collectAsState()
    val liabilities by viewModel.liabilitiesState.collectAsState()
    val launchableApps by viewModel.launchableApps.collectAsState()
    val appClassifications by viewModel.appClassifications.collectAsState()

    var launcherQuery by remember { mutableStateOf("") }
    var showBypassLockdownDialog by remember { mutableStateOf(false) }
    var blockedAppLabel by remember { mutableStateOf("") }
    var blockedAppPackage by remember { mutableStateOf("") }
    var blockedAppCategory by remember { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current

    // Launcher Lock states collected from central viewmodel flow state
    val isHardwareKioskLocked by viewModel.isHardwareKioskLocked.collectAsState()
    val isPersistentHomeGuardActive by viewModel.isPersistentHomeGuardActive.collectAsState()
    var isDefaultLauncherApp by remember { mutableStateOf(true) }
    var temporaryBypassLauncherLock by remember { mutableStateOf(false) }

    // Days completed in cycle indicator state - interactive & styled large
    var completedDaysInCycle by remember { mutableStateOf(2) }

    // Sliding App Drawer Overlay state
    var isAppDrawerOpen by remember { mutableStateOf(false) }

    // Real-time ticker
    var presentMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(1000)
            presentMs = System.currentTimeMillis()
        }
    }

    // Reactively check default launcher status every ticker increment or state switch
    LaunchedEffect(isPersistentHomeGuardActive, presentMs) {
        isDefaultLauncherApp = viewModel.isDefaultLauncher(context)
    }

    // Determine target countdown date based on furthest locked contract, or default Oct 31, 2026 (expected exam date).
    val lockedContracts = contracts.filter { it.isLocked }
    val targetMs = remember(lockedContracts) {
        if (lockedContracts.isNotEmpty()) {
            lockedContracts.maxOf { it.endDate }
        } else {
            val calendar = java.util.Calendar.getInstance()
            calendar.set(2026, java.util.Calendar.OCTOBER, 31, 23, 59, 59)
            calendar.timeInMillis
        }
    }

    val targetDateLocal = remember(targetMs) {
        val sdf = java.text.SimpleDateFormat("dd MMMM yyyy", java.util.Locale.US)
        sdf.format(java.util.Date(targetMs))
    }

    // Calculate diff units
    val diff = (targetMs - presentMs).coerceAtLeast(0L)
    val seconds = diff / 1000L
    val minutes = seconds / 60
    val hours = minutes / 60
    val days = hours / 24

    val weeksRemaining = days / 7
    val monthsRemaining = (days / 30.437).toLong()
    val hoursRemaining = hours

    // Unified Distraction Budget metrics
    val totalTimeSeconds = screenTimes.filter { it.category in listOf("Social Media", "Gaming", "Entertainment") }.sumOf { it.usageTimeSeconds }
    val totalTimeMins = totalTimeSeconds / 60
    val limitMins = 30L
    val ratio = (totalTimeMins.toFloat() / limitMins.toFloat()).coerceIn(0f, 1f)
    val budgetRemainingMins = (limitMins - totalTimeMins).coerceAtLeast(0L)

    // Gesture pager setup - 3 main panels
    // Page 0: Swipe right reveals Usage and Block data
    // Page 1: Immersive Pure Black Minimalist launcher dashboard
    // Page 2: Swipe left reveals Personal Finance Decree Ledger
    val pagerState = rememberPagerState(initialPage = 1) { 3 }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Black
    ) { padValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padValues)
                .background(Color.Black)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> {
                        // --- PAGE 0: COHESIVE SYSTEM METRICS AND SECURITY SAFEGUARDS (Usage & Block Data) ---
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Screen Title
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Usage Track",
                                    tint = AegisSecondary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "AEGIS SECURE METRICS",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AegisSecondary,
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        "Live distraction audits and core policy monitors",
                                        fontSize = 10.sp,
                                        color = AegisTextSecondary
                                    )
                                }
                            }

                            // Combined Distraction Budget progress
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AegisSurface),
                                border = BorderStroke(1.dp, AegisBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("UNIFIED DISTRACTION LIMIT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, fontFamily = FontFamily.Monospace)
                                        Text("${totalTimeMins}m / ${limitMins}m USED", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (ratio > 0.8f) AegisError else AegisSecondary, fontFamily = FontFamily.Monospace)
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        color = if (ratio > 0.8f) AegisError else AegisSecondary,
                                        trackColor = AegisBorder,
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = if (budgetRemainingMins > 0) "$budgetRemainingMins minutes of distraction loop remaining." else "Safeguard locked. Access threshold violated.",
                                        fontSize = 10.sp,
                                        color = AegisTextSecondary
                                    )
                                }
                            }

                            // Dynamic Screen Time category details list
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AegisSurface),
                                border = BorderStroke(1.dp, AegisBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("APPLICATION USAGE REPORT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AegisSecondary)
                                    val categories = listOf("Social Media", "Gaming", "Entertainment", "Productivity")
                                    categories.forEach { cat ->
                                        val catSeconds = screenTimes.filter { it.category == cat }.sumOf { it.usageTimeSeconds }
                                        val catMins = catSeconds / 60
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(
                                                    when(cat) {
                                                        "Social Media" -> AegisSecondary
                                                        "Gaming" -> AegisError
                                                        "Entertainment" -> Color(0xFFFF9800)
                                                        else -> Color(0xFF4CAF50)
                                                    }
                                                ))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(cat, fontSize = 12.sp, color = Color.White)
                                            }
                                            Text("${catMins}m", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }
                            }

                            // Core Active Commitments list from Contracts screen
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AegisSurface),
                                border = BorderStroke(1.dp, AegisBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("ACTIVE SAFEGUARD DECREES", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AegisSecondary, modifier = Modifier.padding(bottom = 10.dp))
                                    if (contracts.isEmpty()) {
                                        Text("No locked legal contracts are active.", fontSize = 11.sp, color = AegisTextDim)
                                    } else {
                                        contracts.forEach { contract ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text(contract.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                    Text("Expires: " + SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(contract.endDate)), fontSize = 10.sp, color = AegisTextSecondary)
                                                }
                                                if (contract.isLocked) {
                                                    Badge(containerColor = AegisPrimary.copy(alpha = 0.2f), contentColor = AegisPrimary) {
                                                        Text("LOCKED", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(2.dp))
                                                    }
                                                } else {
                                                    Badge(containerColor = AegisTextDim.copy(alpha = 0.2f), contentColor = AegisTextSecondary) {
                                                        Text("DRAFT", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(2.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Security Audits / intercepts logs
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AegisSurface),
                                border = BorderStroke(1.dp, AegisBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("SECURITY INTERCEPT HISTORY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AegisPrimary, modifier = Modifier.padding(bottom = 8.dp))
                                    val auditLogs by viewModel.auditLogs.collectAsState(initial = emptyList())
                                    if (auditLogs.isEmpty()) {
                                        Text("Compliance audit is currently perfect.", fontSize = 11.sp, color = AegisTextDim)
                                    } else {
                                        auditLogs.take(5).forEach { log ->
                                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                    Text(log.eventType, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (log.eventType == "LAUNCH_BLOCKED") AegisError else AegisSecondary, fontFamily = FontFamily.Monospace)
                                                    Text(SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(log.timestamp)), fontSize = 9.sp, color = AegisTextDim)
                                                }
                                                Text(log.details, fontSize = 10.sp, color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(40.dp))
                        }
                    }

                    1 -> {
                        // --- PAGE 1: IMMERSIVE AM_OLED BLACK MINIMALIST LAUNCHER HOMEPAGE (Main screen) ---
                        MinimalistHomeEngine(
                            viewModel = viewModel,
                            onAppBlocked = { appLabel, pkg, cat ->
                                blockedAppLabel = appLabel
                                blockedAppPackage = pkg
                                blockedAppCategory = cat
                                showBypassLockdownDialog = true
                            }
                        )
                    }

                    2 -> {
                        // --- PAGE 2: PERSONAL DECREE FINANCIAL LEDGER (Finance Details) ---
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        ) {
                            LedgerTab(viewModel)
                        }
                    }
                }
            }

            // Minimalist capsule floating page/horizontal indicators
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 54.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .border(0.5.dp, AegisBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left screen dot (Metrics)
                Box(
                    modifier = Modifier
                        .size(if (pagerState.currentPage == 0) 10.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (pagerState.currentPage == 0) AegisSecondary else AegisBorder)
                        .clickable { coroutineScope.launch { pagerState.animateScrollToPage(0) } }
                )
                // Center screen dot (Launch Center)
                Box(
                    modifier = Modifier
                        .size(if (pagerState.currentPage == 1) 10.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (pagerState.currentPage == 1) AegisPrimary else AegisBorder)
                        .clickable { coroutineScope.launch { pagerState.animateScrollToPage(1) } }
                )
                // Right screen dot (Finance Ledger)
                Box(
                    modifier = Modifier
                        .size(if (pagerState.currentPage == 2) 10.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (pagerState.currentPage == 2) Color(0xFF4CAF50) else AegisBorder)
                        .clickable { coroutineScope.launch { pagerState.animateScrollToPage(2) } }
                )
            }

            // --- FULL SCREEN SLIDE-UP APP DRAWER LAUNCHER OVERLAY ---
            AnimatedVisibility(
                visible = isAppDrawerOpen,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp)
                    ) {
                        // Title header & dismiss
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "AEGIS SECURE SYSTEM DECK",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AegisPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    "Showing sandbox compliance verified launchables",
                                    fontSize = 9.sp,
                                    color = AegisTextSecondary
                                )
                            }
                            IconButton(
                                onClick = { isAppDrawerOpen = false },
                                modifier = Modifier
                                    .border(width = 1.dp, color = AegisPrimary.copy(alpha = 0.5f), shape = CircleShape)
                                    .size(36.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = AegisPrimary, modifier = Modifier.size(16.dp))
                            }
                        }

                        // Search Input Bar
                        OutlinedTextField(
                            value = launcherQuery,
                            onValueChange = { launcherQuery = it },
                            placeholder = { Text("Search packages or services...", fontSize = 12.sp, color = AegisTextDim) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp), tint = AegisTextDim) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = AegisSurface,
                                unfocusedContainerColor = AegisSurface,
                                focusedBorderColor = AegisPrimary,
                                unfocusedBorderColor = AegisBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("drawer_search_input")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Launcher Package Vertical single-column List layout (Flow Launcher minimalist style)
                        val filteredApps = remember(launchableApps, launcherQuery) {
                            fun isSocialBrowserOrGame(appName: String, packageName: String): Boolean {
                                val nameLower = appName.lowercase()
                                val pkgLower = packageName.lowercase()
                                
                                val isBrowser = pkgLower.contains("browser") || pkgLower.contains("chrome") || pkgLower.contains("firefox") || 
                                                 pkgLower.contains("safari") || pkgLower.contains("opera") || pkgLower.contains("edge") || 
                                                 pkgLower.contains("brave") || nameLower.contains("chrome") || nameLower.contains("browser") ||
                                                 nameLower.contains("firefox") || nameLower.contains("opera") || nameLower.contains("safari")
                                                 
                                val isGame = pkgLower.contains("game") || pkgLower.contains("clash") || pkgLower.contains("supercell") || 
                                             pkgLower.contains("rovio") || pkgLower.contains("pubg") || pkgLower.contains("bgmi") || 
                                             pkgLower.contains("angrybirds") || pkgLower.contains("poker") || pkgLower.contains("casino") || 
                                             pkgLower.contains("bet") || pkgLower.contains("slot") || nameLower.contains("game") || 
                                             nameLower.contains("poker") || nameLower.contains("casino") || nameLower.contains("clash") || 
                                             nameLower.contains("bet") || nameLower.contains("slot") || nameLower.contains("puzzle") || 
                                             nameLower.contains("arcade") || nameLower.contains("chess") || nameLower.contains("sudoku")
                                             
                                val isSocial = pkgLower.contains("instagram") || pkgLower.contains("facebook") || pkgLower.contains("snapchat") || 
                                               pkgLower.contains("twitter") || pkgLower.contains("threads") || pkgLower.contains("tiktok") || 
                                               pkgLower.contains("pinterest") || nameLower.contains("instagram") || nameLower.contains("facebook") || 
                                               nameLower.contains("snapchat") || nameLower.contains("twitter") || nameLower.contains("threads") || 
                                               nameLower.contains("tiktok") || nameLower.contains("pinterest") || nameLower.contains("insta") || 
                                               nameLower.contains("fb")
                                               
                                return isBrowser || isGame || isSocial
                            }

                            launchableApps.filter {
                                val queryTrimmed = launcherQuery.trim()
                                val isQueryEmpty = queryTrimmed.isEmpty()
                                val isDistractionApp = isSocialBrowserOrGame(it.appName, it.packageName)
                                
                                if (isDistractionApp) {
                                    // Hidden entirely unless precise, accurate name is searched (case-insensitive full match)
                                    !isQueryEmpty && it.appName.equals(queryTrimmed, ignoreCase = true)
                                } else {
                                    // Other apps show by default or standard contains matching
                                    isQueryEmpty || it.appName.contains(launcherQuery, ignoreCase = true) || it.packageName.contains(launcherQuery, ignoreCase = true)
                                }
                            }.sortedBy { it.appName.lowercase() }
                        }

                        if (filteredApps.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Zero signature matches in system registry.",
                                    color = AegisTextDim,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                items(filteredApps) { app ->
                                    val classification = appClassifications.find { it.packageName == app.packageName }
                                    val category = classification?.category ?: "Other"
                                    val categoryColor = when (category) {
                                        "Gaming" -> AegisError
                                        "Social Media" -> AegisSecondary
                                        "Entertainment" -> Color(0xFFFF9800)
                                        "Productivity" -> Color(0xFF4CAF50)
                                        "AI Tools" -> AegisPrimary
                                        else -> AegisTextDim
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                viewModel.launchApp(context, app.packageName) { pkg, cat ->
                                                    blockedAppLabel = app.appName
                                                    blockedAppPackage = pkg
                                                    blockedAppCategory = cat
                                                    showBypassLockdownDialog = true
                                                }
                                            }
                                            .padding(vertical = 10.dp, horizontal = 12.dp)
                                            .testTag("drawer_app_" + app.packageName),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Standard launcher icon on the left, but very clean/small size
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(AegisSurface, RoundedCornerShape(6.dp))
                                                .padding(4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AppIconImage(
                                                packageName = app.packageName,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(14.dp))

                                        // Left Aligned Name & Sub-name
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = app.appName,
                                                fontSize = 15.sp,
                                                color = Color.White,
                                                fontWeight = FontWeight.Normal
                                            )
                                            Text(
                                                text = app.packageName,
                                                fontSize = 9.sp,
                                                color = AegisTextDim,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        // Right Aligned Category Badge-text
                                        Text(
                                            text = category.uppercase(),
                                            fontSize = 9.sp,
                                            color = categoryColor,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Aegis Sentinel Launcher Integrity Control Panel (For standard Motorola Edge 70 safe bounds)
                        Divider(color = AegisBorder, thickness = 0.5.dp, modifier = Modifier.padding(vertical = 4.dp))
                        
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AegisSurfaceElevated, RoundedCornerShape(8.dp))
                                .border(1.dp, AegisBorder, RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Status Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "AEGIS HOME RUNTIME SECURITY",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = AegisTextDim,
                                    letterSpacing = 0.5.sp
                                )
                                
                                Box(
                                    modifier = Modifier
                                        .background(if (isDefaultLauncherApp) AegisPrimary.copy(alpha = 0.15f) else AegisError.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                        .border(0.5.dp, if (isDefaultLauncherApp) AegisPrimary else AegisError, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isDefaultLauncherApp) "ENFORCED DEFAULT" else "VIOLATED / OTHER",
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (isDefaultLauncherApp) AegisPrimary else AegisError
                                    )
                                }
                            }

                            Text(
                                text = "Calibrated for Motorola Edge 70 display bounds to prevent system launcher escapes. Secure Sentinel blocks access to external processes if home signature is modified.",
                                fontSize = 8.sp,
                                color = AegisTextSecondary,
                                lineHeight = 11.sp
                            )

                            // Quick Action Buttons Grid
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Enforce Home System Button
                                Button(
                                    onClick = {
                                        viewModel.triggerSetDefaultHome(context)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f).height(32.dp)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color.Black, modifier = Modifier.size(10.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("ENFORCE DEFAULT", fontSize = 8.sp, color = Color.Black, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }

                                // Hardware App Pinning (Kiosk) Mode Toggle Button
                                Button(
                                    onClick = {
                                        viewModel.toggleHardwareKioskLock(!isHardwareKioskLocked)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isHardwareKioskLocked) AegisSecondary else AegisSurface
                                    ),
                                    border = BorderStroke(1.dp, if (isHardwareKioskLocked) AegisSecondary else AegisBorder),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1.5f).height(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isHardwareKioskLocked) Icons.Default.Check else Icons.Default.CheckCircle,
                                        contentDescription = null, 
                                        tint = if (isHardwareKioskLocked) Color.Black else AegisTextSecondary, 
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isHardwareKioskLocked) "PINNING ACTIVE" else "ACTIVATE PINNING", 
                                        fontSize = 8.sp, 
                                        color = if (isHardwareKioskLocked) Color.Black else AegisTextPrimary, 
                                        fontWeight = FontWeight.Bold, 
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            // Sentinel Active Toggle Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.togglePersistentHomeGuard(!isPersistentHomeGuardActive)
                                    }
                                    .border(1.dp, AegisBorder, RoundedCornerShape(4.dp))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isPersistentHomeGuardActive) AegisTertiary else AegisTextDim)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "UN-ESCAPABLE BACKSTAGE GUARDIAN",
                                        fontSize = 7.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (isPersistentHomeGuardActive) Color.White else AegisTextSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = if (viewModel.isLauncherGuardLockedPreExpiry()) "CONTRACT LOCKED (UNTIL 31/12/2026)" else (if (isPersistentHomeGuardActive) "ARMED" else "DISARMED"),
                                    fontSize = 7.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (viewModel.isLauncherGuardLockedPreExpiry() || isPersistentHomeGuardActive) AegisTertiary else AegisTextDim,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        
                        // Config button
                        Row(
                            modifier = Modifier
                                .clickable {
                                    isAppDrawerOpen = false
                                    // Slide directly to Left Metrics page to configure
                                    coroutineScope.launch { pagerState.animateScrollToPage(0) }
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Config", tint = AegisPrimary, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CONFIGURE SYSTEM AUDITS", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = AegisPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Aegis Default Home Defender Lockdown Fullscreen Blocker
    if (isPersistentHomeGuardActive && !isDefaultLauncherApp && !temporaryBypassLauncherLock) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Shield Guard",
                    tint = AegisError,
                    modifier = Modifier.size(72.dp)
                )

                Text(
                    text = "AEGIS COVENANT HARD LOCK",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Aegis Control has detected that another launcher is currently configured as the system default. Under terms of active commitment contracts, this launcher must remain fixed as your primary home launcher.\n\nPlease tap the button below to re-establish Aegis Control as your default launcher now.",
                    fontSize = 12.sp,
                    color = AegisTextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.triggerSetDefaultHome(context) },
                    colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "RESTORE AEGIS AS DEFAULT",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                TextButton(
                    onClick = {
                        // Request setting Home Chooser
                        viewModel.launchHomeChooser(context)
                    }
                ) {
                    Text(
                        text = "LAUNCH CHOOSE CHOOSER DIALOG",
                        color = AegisSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "POLICIES DECREED BY COVENANT METADATA.",
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        color = AegisTextDim
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "BYPASS LOCK",
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        color = AegisSecondary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable {
                                temporaryBypassLauncherLock = true
                                viewModel.showUiMessage("Launcher Lock Bypassed (Temporary view). Ensure default launcher is restored permanently!")
                            }
                            .padding(4.dp)
                    )
                }
            }
        }
    }

    if (showBypassLockdownDialog) {
        AlertDialog(
            onDismissRequest = { showBypassLockdownDialog = false },
            containerColor = AegisSurface,
            icon = {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = AegisError,
                    modifier = Modifier.size(40.dp)
                )
            },
            title = {
                Text(
                    text = "POLICY ENFORCEMENT SHIELD",
                    color = AegisError,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ACCESS TO '$blockedAppLabel' IS LOCKED",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (blockedAppCategory == "RESTRICTED") {
                            "Aegis Secure Core has intercepted the launch request for package signature '$blockedAppPackage'.\n\n" +
                            "This application has been hardware-restricted based on distracting name keywords, package metadata, or direct Gemini AI safety classification matching active restriction rules.\n\n" +
                            "Compliance lock rules are presently seal-restricted by Accountability Partner Sarah Connor."
                        } else {
                            "Aegis Secure Core has intercepted the launch request for package signature '$blockedAppPackage' classification level: [$blockedAppCategory].\n\n" +
                            "Your daily combined Distraction Loop Allowance budget (30 minutes) is completely exhausted.\n\n" +
                            "Compliance lock rules are presently seal-restricted by Accountability Partner Sarah Connor."
                        },
                        color = AegisTextSecondary,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showBypassLockdownDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = AegisError),
                    modifier = Modifier.fillMaxWidth().testTag("unblock_acknowledge_ack")
                ) {
                    Text("Acknowledge Safeguard Restrict", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun MinimalistAppGoalIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val center = androidx.compose.ui.geometry.Offset(width / 2, height / 2)
        
        // Render 1: Atmospheric grid matrix (Disciplined Structure)
        val gridLines = 5
        val gridSpacing = width / (gridLines + 1)
        for (i in 1..gridLines) {
            val offset = i * gridSpacing
            // Horizontal lines
            drawLine(
                color = AegisBorder.copy(alpha = 0.15f),
                start = androidx.compose.ui.geometry.Offset(0f, offset),
                end = androidx.compose.ui.geometry.Offset(width, offset),
                strokeWidth = 1f
            )
            // Vertical lines
            drawLine(
                color = AegisBorder.copy(alpha = 0.15f),
                start = androidx.compose.ui.geometry.Offset(offset, 0f),
                end = androidx.compose.ui.geometry.Offset(offset, height),
                strokeWidth = 1f
            )
        }
        
        // Render 2: Glowing infinite golden time spiral
        val path = androidx.compose.ui.graphics.Path()
        val rMax = size.minDimension * 0.40f
        var first = true
        for (thetaDegrees in 0..1080 step 5) {
            val r = (thetaDegrees.toFloat() / 1080f) * rMax
            val theta = Math.toRadians(thetaDegrees.toDouble())
            val x = center.x + (r * Math.cos(theta)).toFloat()
            val y = center.y + (r * Math.sin(theta)).toFloat()
            if (first) {
                path.moveTo(x, y)
                first = false
            } else {
                path.lineTo(x, y)
            }
        }
        drawPath(
            path = path,
            color = AegisPrimary.copy(alpha = 0.3f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 2.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            )
        )
        
        // Render 3: Core secure vault circle intersecting a shield
        drawCircle(
            color = AegisSecondary.copy(alpha = 0.08f),
            radius = size.minDimension * 0.28f,
            center = center
        )
        drawCircle(
            color = AegisPrimary,
            radius = size.minDimension * 0.22f,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
        )
        
        // Inner stylized protective lock arch
        val arcPath = androidx.compose.ui.graphics.Path().apply {
            val radius = size.minDimension * 0.12f
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(
                    center.x - radius, center.y - radius - 15f,
                    center.x + radius, center.y + radius - 15f
                ),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            lineTo(center.x + radius, center.y + 15f)
            lineTo(center.x - radius, center.y + 15f)
            close()
        }
        drawPath(
            path = arcPath,
            color = AegisTertiary.copy(alpha = 0.8f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
        )
    }
}















@Composable
fun AppIconImage(packageName: String, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx ->
            ImageView(ctx).apply {
                try {
                    val icon = ctx.packageManager.getApplicationIcon(packageName)
                    setImageDrawable(icon)
                } catch (e: Exception) {
                    setImageResource(android.R.drawable.sym_def_app_icon)
                }
            }
        },
        update = { view ->
            try {
                val icon = view.context.packageManager.getApplicationIcon(packageName)
                view.setImageDrawable(icon)
            } catch (e: Exception) {
                view.setImageResource(android.R.drawable.sym_def_app_icon)
            }
        },
        modifier = modifier
    )
}

@Composable
fun CountdownItem(label: String, value: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Text(text = value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White, fontFamily = FontFamily.Monospace)
        Text(text = label.uppercase(), fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = AegisTextSecondary)
    }
}

@Composable
fun ScoreIndicatorCard(title: String, score: Int, subtitle: String, accentColor: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AegisSurface),
        border = BorderStroke(1.dp, AegisBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontSize = 11.sp, color = AegisTextSecondary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$score",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    color = accentColor,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "/100",
                    fontSize = 14.sp,
                    color = AegisTextSecondary,
                    modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { score / 100f },
                color = accentColor,
                trackColor = AegisBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(subtitle, fontSize = 10.sp, color = AegisTextDim, maxLines = 1)
        }
    }
}

@Composable
fun InsightBullet(title: String, text: String) {
    Column {
        Text(title.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary, letterSpacing = 0.5.sp)
        Text(text, fontSize = 12.sp, color = AegisTextPrimary)
    }
}

// ==================== 2. CONTRACTS TAB ====================
@Composable
fun ContractsTab(viewModel: AppViewModel) {
    val contracts by viewModel.contracts.collectAsState()
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeLockFlowContract by remember { mutableStateOf<DisciplineContract?>(null) }

    var inputTitle by remember { mutableStateOf("") }
    var inputDesc by remember { mutableStateOf("") }
    var inputTerms by remember { mutableStateOf("") }
    var inputDuration by remember { mutableStateOf("30") }
    var inputLockImmediately by remember { mutableStateOf(false) }

    val dateForm = SimpleDateFormat("MMM dd, yyyy", Locale.US)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "DISCIPLINE CONTRACTS",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = AegisPrimary,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Self-enforced immutable restricting parameters",
                    fontSize = 11.sp,
                    color = AegisTextSecondary
                )
            }

            IconButton(
                onClick = { showCreateDialog = true },
                colors = IconButtonDefaults.iconButtonColors(containerColor = AegisPrimary.copy(alpha = 0.15f)),
                modifier = Modifier.testTag("add_contract_fab")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "New Contract", tint = AegisPrimary)
            }
        }

        if (contracts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text("No contracts initialized.", color = AegisTextSecondary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(contracts) { contract ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AegisSurface),
                        border = BorderStroke(
                            1.dp,
                            if (contract.isLocked) AegisPrimary.copy(alpha = 0.8f) else AegisBorder
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("contract_card_${contract.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contract.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AegisTextPrimary
                                    )
                                    Text(
                                        text = "Expires: ${dateForm.format(Date(contract.endDate))}",
                                        fontSize = 11.sp,
                                        color = AegisTextSecondary
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (contract.isLocked) {
                                        Badge(containerColor = AegisPrimary.copy(alpha = 0.15f), contentColor = AegisPrimary) {
                                            Row(modifier = Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(10.dp))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("IMMUTABLE", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else {
                                        Badge(containerColor = AegisSecondary.copy(alpha = 0.15f), contentColor = AegisSecondary) {
                                            Row(modifier = Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(10.dp))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("UNSECURED", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = contract.description, fontSize = 12.sp, color = AegisTextSecondary)
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(AegisBackground, shape = RoundedCornerShape(4.dp))
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "RESTRICION KEY: ${contract.termsAndRestrictions}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = AegisTextPrimary
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!contract.isLocked) {
                                    Button(
                                        onClick = { activeLockFlowContract = contract },
                                        colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                                        modifier = Modifier.weight(1f).testTag("lock_action_${contract.id}")
                                    ) {
                                        Text("Seal Contract", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                } else {
                                    Button(
                                        onClick = { viewModel.triggerTamperAttempt(contract) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AegisBorder),
                                        modifier = Modifier.weight(1f).testTag("tamper_action_${contract.id}")
                                    ) {
                                        Text("Attempt Bypass", color = AegisError, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }

                                    Button(
                                        onClick = { viewModel.requestEmergencyUnlock(contract) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AegisSecondary),
                                        modifier = Modifier.weight(1f).testTag("emergency_unlock_${contract.id}")
                                    ) {
                                        Text("Partner Override", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = AegisSurface,
            title = { Text("Generate Discipline Contract", color = AegisPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = inputTitle,
                        onValueChange = { inputTitle = it },
                        label = { Text("Contract Title") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inputDesc,
                        onValueChange = { inputDesc = it },
                        label = { Text("Objective / Purpose") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inputTerms,
                        onValueChange = { inputTerms = it },
                        label = { Text("Restrictions (e.g. Block Twitch; Max 30m)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inputDuration,
                        onValueChange = { inputDuration = it },
                        label = { Text("Duration (Days)") },
                        supportingText = { Text("Maximum focus cycle allowed is 30 days (one month)", color = AegisSecondary, fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = inputLockImmediately,
                            onCheckedChange = { inputLockImmediately = it },
                            colors = CheckboxDefaults.colors(checkedColor = AegisPrimary)
                        )
                        Text("Apply Immutable Seal Now", color = AegisTextPrimary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val duration = (inputDuration.toIntOrNull() ?: 30).coerceIn(1, 30)
                        viewModel.addContract(inputTitle, inputDesc, inputTerms, duration, inputLockImmediately)
                        showCreateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary)
                ) {
                    Text("Register", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel", color = AegisTextSecondary)
                }
            }
        )
    }

    if (activeLockFlowContract != null) {
        val targetContract = activeLockFlowContract!!
        var step by remember { mutableStateOf(1) }

        // Step 1: Warning checkboxes
        var warningA by remember { mutableStateOf(false) }
        var warningB by remember { mutableStateOf(false) }

        // Step 2: PIN and Biometrics state
        var safetyPin by remember { mutableStateOf("") }
        var biometricScanProgress by remember { mutableStateOf(0f) }
        var isScanningBiometric by remember { mutableStateOf(false) }
        var biometricSuccess by remember { mutableStateOf(false) }

        // Step 3: Countdown state
        var confirmCountdown by remember { mutableStateOf(5) }
        var isCountdownActive by remember { mutableStateOf(false) }

        LaunchedEffect(isScanningBiometric) {
            if (isScanningBiometric) {
                biometricScanProgress = 0f
                while(biometricScanProgress < 1.0f) {
                    kotlinx.coroutines.delay(100)
                    biometricScanProgress += 0.1f
                }
                biometricSuccess = true
                isScanningBiometric = false
            }
        }

        LaunchedEffect(step) {
            if (step == 3) {
                confirmCountdown = 5
                isCountdownActive = true
                while(confirmCountdown > 0) {
                    kotlinx.coroutines.delay(1000)
                    confirmCountdown -= 1
                }
                isCountdownActive = false
            }
        }

        AlertDialog(
            onDismissRequest = { activeLockFlowContract = null },
            containerColor = AegisSurface,
            title = {
                Text(
                    text = when(step) {
                        1 -> "SAFETY DECREE [STEP 1/3]"
                        2 -> "BIOMETRIC HASH [STEP 2/3]"
                        else -> "IMMUTABLE COGNITIVE SEAL [3/3]"
                    },
                    color = if (step == 1) AegisError else if (step == 2) AegisSecondary else AegisPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when(step) {
                        1 -> {
                            Text(
                                text = "You are entering an irreversible discipline contract. Restrictions cannot be weakened, removed, bypassed, disabled, edited, or modified until the selected expiry date.",
                                fontSize = 13.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AegisBackground),
                                border = BorderStroke(1.dp, AegisError.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("RESTRICTIONS TO SEAL IN METADATA:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AegisError)
                                    Text(targetContract.termsAndRestrictions, fontSize = 12.sp, color = AegisTextPrimary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("EXPIRY ENFORCED: ${dateForm.format(Date(targetContract.endDate))}", fontSize = 11.sp, color = AegisTextSecondary, fontWeight = FontWeight.Bold)
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = warningA,
                                    onCheckedChange = { warningA = it },
                                    colors = CheckboxDefaults.colors(checkedColor = AegisError),
                                    modifier = Modifier.testTag("warning_check_a")
                                )
                                Text("I accept that there are NO resets or overrides.", fontSize = 11.sp, color = AegisTextPrimary)
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = warningB,
                                    onCheckedChange = { warningB = it },
                                    colors = CheckboxDefaults.colors(checkedColor = AegisError),
                                    modifier = Modifier.testTag("warning_check_b")
                                )
                                Text("I authorize continuous lock policies.", fontSize = 11.sp, color = AegisTextPrimary)
                            }
                        }
                        2 -> {
                            Text(
                                "Define a 4-digit discipline PIN and scan safety credentials to sign binding accord.",
                                fontSize = 12.sp,
                                color = AegisTextSecondary
                            )

                            OutlinedTextField(
                                value = safetyPin,
                                onValueChange = { if (it.length <= 4) safetyPin = it },
                                label = { Text("4-Digit Security PIN") },
                                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword).keyboardType),
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                                modifier = Modifier.fillMaxWidth().testTag("safety_pin_input")
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            Text("BIOMETRIC SCAN SIGNATURE:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AegisSecondary)

                            if (biometricSuccess) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AegisPrimary, modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("BIOMETRICS VERIFIED. Compliances enabled.", fontSize = 11.sp, color = AegisPrimary, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = { isScanningBiometric = true },
                                    enabled = !isScanningBiometric,
                                    colors = ButtonDefaults.buttonColors(containerColor = AegisSurfaceElevated),
                                    border = BorderStroke(1.dp, AegisSecondary),
                                    modifier = Modifier.fillMaxWidth().testTag("scan_biometric_button")
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.AccountBox, contentDescription = null, tint = AegisSecondary, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            if (isScanningBiometric) "Scanning sensor: ${(biometricScanProgress * 100).toInt()}%" else "SIMULATE BIOMETRIC LOGON",
                                            color = AegisSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (isScanningBiometric) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { biometricScanProgress },
                                        color = AegisSecondary,
                                        trackColor = AegisBorder,
                                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }
                        3 -> {
                            Text(
                                "Safety release lock period ticking. Ensure absolute resolve before commitment.",
                                fontSize = 12.sp,
                                color = AegisTextSecondary
                            )

                            Card(
                                colors = CardDefaults.cardColors(containerColor = AegisBackground),
                                border = BorderStroke(1.dp, AegisPrimary.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("SYSTEM SEAL countdown TIMER", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AegisPrimary)
                                    Text(
                                        text = if (confirmCountdown > 0) "00:0$confirmCountdown" else "COMPLIANCE READY",
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Black,
                                        color = AegisPrimary,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            Text(
                                "Closing this loop applies absolute restrictions immediately, restricting distractions to standard allowances.",
                                fontSize = 11.sp,
                                color = AegisTextDim,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (step < 3) {
                            step += 1
                        } else {
                            viewModel.lockContract(targetContract)
                            activeLockFlowContract = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (step == 3) AegisPrimary else AegisSecondary
                    ),
                    enabled = when(step) {
                        1 -> warningA && warningB
                        2 -> safetyPin.length == 4 && biometricSuccess
                        else -> !isCountdownActive
                    },
                    modifier = Modifier.testTag("confirm_seal_step_button")
                ) {
                    Text(
                        text = when(step) {
                            1 -> "PROCEED"
                            2 -> "AUTHORIZE PIN"
                            else -> "SEAL DECREE IMMUTABLE"
                        },
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { activeLockFlowContract = null }, modifier = Modifier.testTag("abort_seal_button")) {
                    Text("ABORT", color = AegisError)
                }
            }
        )
    }
}

// ==================== 3. LEDGER TAB ====================
@Composable
fun LedgerTab(viewModel: AppViewModel) {
    val txs by viewModel.transactions.collectAsState()
    val budgets by viewModel.budgets.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var smsInput by remember { mutableStateOf("") }

    var inputType by remember { mutableStateOf("EXPENSE") }
    var inputAmt by remember { mutableStateOf("") }
    var inputCat by remember { mutableStateOf("Food") }
    var inputNote by remember { mutableStateOf("") }

    val dateForm = SimpleDateFormat("MMM dd, HH:mm", Locale.US)

    // Sub-segment navigation
    var ledgerSubTab by remember { mutableStateOf(0) }
    val subTabs = listOf("General Ledger", "Budget Blueprint", "Investments", "AI Consultant")

    // Dynamic budgeting analyst states
    var incomeVal by remember { mutableStateOf("5000") }
    var fixedExpVal by remember { mutableStateOf("1800") }
    var savingsGoalVal by remember { mutableStateOf("1500") }
    var investGoalVal by remember { mutableStateOf("1000") }
    var debtVal by remember { mutableStateOf("300") }
    var ranAnalysis by remember { mutableStateOf(true) }

    // Portfolio asset lists (Local interactive state matching assets in standard view)
    val portfolioAssets = remember {
        mutableStateListOf(
            AssetLiabilityItem("Domestic Stocks", "Stocks", 6200.00, true),
            AssetLiabilityItem("Vanguard Growth ETF", "ETFs", 3400.00, true),
            AssetLiabilityItem("Treasury Fixed Receipt", "Bonds", 2000.00, true),
            AssetLiabilityItem("National Pension (NPS)", "Retirement", 1500.00, true),
            AssetLiabilityItem("Physical Gold ETF", "Gold", 1150.00, true),
            AssetLiabilityItem("Aegis Bitcoin Vault", "Crypto", 800.00, true)
        )
    }

    var showAddAssetDialog by remember { mutableStateOf(false) }
    var newAssetLabel by remember { mutableStateOf("") }
    var newAssetType by remember { mutableStateOf("Stocks") }
    var newAssetAmt by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 0.dp)
    ) {
        // Sub Tab Selector capsules
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            subTabs.forEachIndexed { index, title ->
                Button(
                    onClick = { ledgerSubTab = index },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (ledgerSubTab == index) AegisPrimary else AegisSurface,
                        contentColor = if (ledgerSubTab == index) Color.Black else AegisTextSecondary
                    ),
                    border = BorderStroke(1.dp, if (ledgerSubTab == index) AegisPrimary else AegisBorder),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .testTag("ledger_sub_tab_$index")
                ) {
                    Text(title, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // ==================== SUBTAB 0: GENERAL LEDGER ====================
        if (ledgerSubTab == 0) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "PERSONAL DECREE LEDGER",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = AegisPrimary,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "Dual audit finance system & direct budgeting",
                            fontSize = 11.sp,
                            color = AegisTextSecondary
                        )
                    }

                    IconButton(
                        onClick = { showAddDialog = true },
                        colors = IconButtonDefaults.iconButtonColors(containerColor = AegisPrimary.copy(alpha = 0.15f)),
                        modifier = Modifier.testTag("add_transaction_button").size(36.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Transaction", tint = AegisPrimary)
                    }
                }

                // SMS Importing Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = AegisSurface),
                    border = BorderStroke(1.dp, AegisPrimary.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("INTELLIGENCE SMS PARSER", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AegisPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = smsInput,
                                onValueChange = { smsInput = it },
                                placeholder = { Text("Paste bank transaction SMS here...", fontSize = 11.sp) },
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    viewModel.launchSmsParser(smsInput)
                                    smsInput = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("parse_sms_button")
                            ) {
                                Text("Parse", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Try: 'Charged INR 450.00 on Zomato' or 'Salary of Rs. 45000 received'",
                            fontSize = 9.sp,
                            color = AegisTextDim
                        )
                    }
                }

                // Envelope Budgets
                if (budgets.isNotEmpty()) {
                    Text("ACTIVE ENVELOPE BUDGETS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AegisSecondary, letterSpacing = 0.8.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 130.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(budgets) { budget ->
                            val ratio = (budget.spentAmount / budget.limitAmount).toFloat()
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AegisSurface),
                                border = BorderStroke(1.dp, AegisBorder)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(budget.category, fontSize = 11.sp, color = AegisTextPrimary, fontWeight = FontWeight.Bold)
                                        Text("₹${budget.spentAmount} of ₹${budget.limitAmount}", fontSize = 11.sp, color = AegisTextSecondary)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { ratio.coerceAtMost(1.0f) },
                                        color = if (ratio > 1.0f) AegisError else AegisSecondary,
                                        trackColor = AegisBorder,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Transactions history list
                Text("TRANSACTION HISTORY LEDGER", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary, letterSpacing = 0.8.sp)
                Spacer(modifier = Modifier.height(6.dp))

                if (txs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("No ledger records posted.", color = AegisTextSecondary)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(txs) { tx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(AegisSurface, shape = RoundedCornerShape(8.dp))
                                    .border(1.dp, AegisBorder, shape = RoundedCornerShape(8.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.note, fontSize = 13.sp, color = AegisTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${tx.category} • ${dateForm.format(Date(tx.timestamp))}", fontSize = 11.sp, color = AegisTextSecondary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (tx.type == "INCOME") "+₹${tx.amount}" else "-₹${tx.amount}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (tx.type == "INCOME") AegisPrimary else AegisError,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    IconButton(
                                        onClick = { viewModel.deleteTransaction(tx) },
                                        modifier = Modifier
                                            .size(24.dp)
                                            .testTag("delete_tx_${tx.id}")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AegisTextDim, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ==================== SUBTAB 1: BUDGET BLUEPRINT ANALYST ====================
        if (ledgerSubTab == 1) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = AegisSecondary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "DYNAMIC BUDGET STRATEGY BLUEPRINT",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = AegisSecondary,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Text(
                    "Calibrate your monetary streams to formulate compliance envelope suggestions adhering to the 50/30/20 Rule limits.",
                    fontSize = 11.sp,
                    color = AegisTextSecondary
                )

                // Calibration Inputs Box
                Card(
                    colors = CardDefaults.cardColors(containerColor = AegisSurface),
                    border = BorderStroke(1.dp, AegisBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("STRATEGIC CALIBRATION COEFFICIENTS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary)

                        OutlinedTextField(
                            value = incomeVal,
                            onValueChange = { incomeVal = it },
                            label = { Text("Monthly Inflow (Income)") },
                            leadingIcon = { Text("₹", color = AegisSecondary, fontWeight = FontWeight.Bold) },
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("income_calibration_input")
                        )

                        OutlinedTextField(
                            value = fixedExpVal,
                            onValueChange = { fixedExpVal = it },
                            label = { Text("Fixed Vital Outflows (Needs / Rent)") },
                            leadingIcon = { Text("₹", color = AegisSecondary, fontWeight = FontWeight.Bold) },
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = savingsGoalVal,
                                onValueChange = { savingsGoalVal = it },
                                label = { Text("Savings Goal") },
                                leadingIcon = { Text("₹", color = AegisSecondary, fontWeight = FontWeight.Bold) },
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                                modifier = Modifier.weight(1f).height(52.dp)
                            )
                            OutlinedTextField(
                                value = investGoalVal,
                                onValueChange = { investGoalVal = it },
                                label = { Text("Investment Target") },
                                leadingIcon = { Text("₹", color = AegisSecondary, fontWeight = FontWeight.Bold) },
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                                modifier = Modifier.weight(1f).height(52.dp)
                            )
                        }

                        OutlinedTextField(
                            value = debtVal,
                            onValueChange = { debtVal = it },
                            label = { Text("Monthly Debt Servicing Balance") },
                            leadingIcon = { Text("₹", color = AegisSecondary, fontWeight = FontWeight.Bold) },
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        )

                        Button(
                            onClick = { ranAnalysis = true },
                            colors = ButtonDefaults.buttonColors(containerColor = AegisSecondary),
                            modifier = Modifier.fillMaxWidth().testTag("generate_blueprint_button")
                        ) {
                            Text("RE-COMPUTE BUDGET BLUEPRINT DECREE", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }

                if (ranAnalysis) {
                    val inc = incomeVal.toDoubleOrNull() ?: 5000.0
                    val needs = fixedExpVal.toDoubleOrNull() ?: 1800.0
                    val savGoal = savingsGoalVal.toDoubleOrNull() ?: 1500.0
                    val invGoal = investGoalVal.toDoubleOrNull() ?: 1000.0
                    val debt = debtVal.toDoubleOrNull() ?: 300.0

                    val targetNeedsVal = inc * 0.50
                    val targetWantsVal = inc * 0.30
                    val targetSaveVal = inc * 0.20

                    val isNeedsOverLimit = needs > targetNeedsVal
                    val forecastSavingsRate = if (inc > 0) ((savGoal + invGoal) / inc * 100).toInt() else 0

                    Card(
                        colors = CardDefaults.cardColors(containerColor = AegisSurface),
                        border = BorderStroke(1.dp, AegisPrimary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("COMPLIANCE ENVELOPE DECREES", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AegisPrimary)
                                Badge(
                                    containerColor = if (isNeedsOverLimit) AegisError.copy(alpha = 0.15f) else AegisPrimary.copy(alpha = 0.15f),
                                    contentColor = if (isNeedsOverLimit) AegisError else AegisPrimary
                                ) {
                                    Text(
                                        text = if (isNeedsOverLimit) "OVEREXPOSURE RISK" else "COMPLIANT STATUS",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(4.dp)
                                    )
                                }
                            }

                            // Needs analysis
                            BlueprintMetricItem(
                                title = "Essential Needs Allocation (50%)",
                                targetStr = "₹${String.format("%.0f", targetNeedsVal)} Target",
                                actualStr = "₹${String.format("%.0f", needs)} Actual",
                                complianceText = if (isNeedsOverLimit) "Action Required: Cut subscription overheads." else "Secure status bounds.",
                                color = if (isNeedsOverLimit) AegisError else AegisPrimary
                            )

                            // Wants analysis
                            BlueprintMetricItem(
                                title = "Wants Allowance limit (30%)",
                                targetStr = "₹${String.format("%.0f", targetWantsVal)} Target limit",
                                actualStr = "Max allowed daily limits",
                                complianceText = "Auto-restricted by Unified allowance pool.",
                                color = AegisSecondary
                            )

                            // Savings Portion
                            BlueprintMetricItem(
                                title = "Target Investments & Reserves (20%)",
                                targetStr = "₹${String.format("%.0f", targetSaveVal)} Target",
                                actualStr = "₹${String.format("%.0f", savGoal + invGoal)} Planned",
                                complianceText = "Savings rate index: $forecastSavingsRate% of cash inflows.",
                                color = AegisSecondary
                            )

                            Divider(color = AegisBorder, thickness = 1.dp)

                            // Emergency Fund Predictors
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = AegisSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("VITAL FORECAST METRICS:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AegisSecondary)
                            }
                            Text(
                                text = "• Minimum 6-Months Cash Vault Reserve Target: ₹${String.format("%,.2f", needs * 6)}.\n" +
                                        "• Unchecked end-of-month Free Cash flow limit: ₹${String.format("%,.2f", (inc - needs - savGoal - invGoal - debt).coerceAtLeast(0.0))}.\n" +
                                        "• Multi-month risk level: LOW. Solid liquid retention forecasted.",
                                fontSize = 11.sp,
                                color = AegisTextPrimary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // ==================== SUBTAB 2: INVESTMENTS ====================
        if (ledgerSubTab == 2) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ThumbUp, contentDescription = null, tint = AegisPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "AEGIS SECURED INVESTMENT PORTFOLIO",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AegisPrimary,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    IconButton(
                        onClick = { showAddAssetDialog = true },
                        colors = IconButtonDefaults.iconButtonColors(containerColor = AegisPrimary.copy(alpha = 0.15f)),
                        modifier = Modifier.size(28.dp).testTag("add_portfolio_asset_action")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Asset", tint = AegisPrimary, modifier = Modifier.size(16.dp))
                    }
                }

                // Balance allocations calculations
                val totalPortSum = portfolioAssets.sumOf { it.value }
                val eqVal = portfolioAssets.filter { it.typeName in listOf("Stocks", "ETFs") }.sumOf { it.value }
                val bondVal = portfolioAssets.filter { it.typeName in listOf("Bonds", "Retirement") }.sumOf { it.value }
                val goldVal = portfolioAssets.filter { it.typeName == "Gold" }.sumOf { it.value }
                val cryVal = portfolioAssets.filter { it.typeName == "Crypto" }.sumOf { it.value }

                val pctEq = if (totalPortSum > 0) (eqVal / totalPortSum) else 0.0
                val pctBond = if (totalPortSum > 0) (bondVal / totalPortSum) else 0.0
                val pctGold = if (totalPortSum > 0) (goldVal / totalPortSum) else 0.0
                val pctCry = if (totalPortSum > 0) (cryVal / totalPortSum) else 0.0

                Card(
                    colors = CardDefaults.cardColors(containerColor = AegisSurface),
                    border = BorderStroke(1.dp, AegisPrimary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("PORTFOLIO ASSET ALLOCATION", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary)
                            Text(
                                "Total: ₹${String.format("%,.2f", totalPortSum)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                color = AegisPrimary,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Custom dynamic Allocation Progress track bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        ) {
                            if (pctEq > 0) Box(modifier = Modifier.weight(pctEq.toFloat()).fillMaxHeight().background(AegisPrimary))
                            if (pctBond > 0) Box(modifier = Modifier.weight(pctBond.toFloat()).fillMaxHeight().background(AegisSecondary))
                            if (pctGold > 0) Box(modifier = Modifier.weight(pctGold.toFloat()).fillMaxHeight().background(AegisTertiary))
                            if (pctCry > 0) Box(modifier = Modifier.weight(pctCry.toFloat()).fillMaxHeight().background(AegisError))
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Labels with colors
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AllocationLabel(color = AegisPrimary, label = "Equity", pct = (pctEq * 100).toInt())
                            AllocationLabel(color = AegisSecondary, label = "Debt", pct = (pctBond * 100).toInt())
                            AllocationLabel(color = AegisTertiary, label = "Gold", pct = (pctGold * 100).toInt())
                            AllocationLabel(color = AegisError, label = "Crypto", pct = (pctCry * 100).toInt())
                        }
                    }
                }

                // Benchmarks Analytics Card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AegisSurface),
                        border = BorderStroke(1.dp, AegisBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("SIMULATED CAGR", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary)
                            Text("11.20%", fontSize = 18.sp, fontWeight = FontWeight.Black, color = AegisPrimary, fontFamily = FontFamily.Monospace)
                            Text("Historical index backing", fontSize = 9.sp, color = AegisTextDim)
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AegisSurface),
                        border = BorderStroke(1.dp, AegisBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("EST TIMED XIRR", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary)
                            Text("12.85%", fontSize = 18.sp, fontWeight = FontWeight.Black, color = AegisSecondary, fontFamily = FontFamily.Monospace)
                            Text("Internal return estimate", fontSize = 9.sp, color = AegisTextDim)
                        }
                    }
                }

                // Interactive Assets list grid
                Text("INDIVIDUAL SECURITY TRACKER", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary, letterSpacing = 0.5.sp)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(portfolioAssets) { asset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AegisSurface, shape = RoundedCornerShape(8.dp))
                                .border(1.dp, AegisBorder, shape = RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(asset.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Badge(
                                    containerColor = when(asset.typeName) {
                                        "Stocks", "ETFs" -> AegisPrimary.copy(alpha = 0.15f)
                                        "Bonds", "Retirement" -> AegisSecondary.copy(alpha = 0.15f)
                                        "Gold" -> AegisTertiary.copy(alpha = 0.15f)
                                        else -> AegisError.copy(alpha = 0.15f)
                                    },
                                    contentColor = when(asset.typeName) {
                                        "Stocks", "ETFs" -> AegisPrimary
                                        "Bonds", "Retirement" -> AegisSecondary
                                        "Gold" -> AegisTertiary
                                        else -> AegisError
                                    }
                                ) {
                                    Text(asset.typeName, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "₹${String.format("%,.2f", asset.value)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = { portfolioAssets.remove(asset) },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Delete", tint = AegisError, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // ==================== SUBTAB 3: AI DEEP CONSULTANT ====================
        if (ledgerSubTab == 3) {
            AiConsultantTab(viewModel = viewModel)
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = AegisSurface,
            title = { Text("Log Transaction", color = AegisPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { inputType = "EXPENSE" },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (inputType == "EXPENSE") AegisError else AegisBorder
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Expense", color = Color.White)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { inputType = "INCOME" },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (inputType == "INCOME") AegisPrimary else AegisBorder
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Income", color = Color.Black)
                        }
                    }

                    OutlinedTextField(
                        value = inputAmt,
                        onValueChange = { inputAmt = it },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("transaction_amount_input")
                    )

                    OutlinedTextField(
                        value = inputCat,
                        onValueChange = { inputCat = it },
                        label = { Text("Category (e.g. Food, Salary, Housing)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = inputNote,
                        onValueChange = { inputNote = it },
                        label = { Text("Note / Short description") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = inputAmt.toDoubleOrNull() ?: 0.0
                        if (amount > 0) {
                            viewModel.addTransaction(inputType, inputCat, amount, inputNote)
                        }
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                    modifier = Modifier.testTag("transaction_submit_button")
                ) {
                    Text("Add", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel", color = AegisTextSecondary)
                }
            }
        )
    }

    if (showAddAssetDialog) {
        val assetTypes = listOf("Stocks", "ETFs", "Bonds", "Gold", "Crypto")
        AlertDialog(
            onDismissRequest = { showAddAssetDialog = false },
            containerColor = AegisSurface,
            title = { Text("Register Security Asset", color = AegisPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newAssetLabel,
                        onValueChange = { newAssetLabel = it },
                        label = { Text("Asset Target Label (e.g. BTC)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("asset_label_input")
                    )

                    OutlinedTextField(
                        value = newAssetAmt,
                        onValueChange = { newAssetAmt = it },
                        label = { Text("Asset Appraisal Valuation (₹)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("asset_value_input")
                    )

                    Text("Classification Type", fontSize = 11.sp, color = AegisTextSecondary, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        assetTypes.forEach { type ->
                            Button(
                                onClick = { newAssetType = type },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (newAssetType == type) AegisPrimary else AegisBorder,
                                    contentColor = if (newAssetType == type) Color.Black else Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp)
                            ) {
                                Text(type, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val valD = newAssetAmt.toDoubleOrNull() ?: 0.0
                        if (newAssetLabel.isNotEmpty() && valD > 0) {
                            portfolioAssets.add(AssetLiabilityItem(newAssetLabel, newAssetType, valD, true))
                        }
                        showAddAssetDialog = false
                        newAssetLabel = ""
                        newAssetAmt = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                    modifier = Modifier.testTag("submit_asset_button")
                ) {
                    Text("Register", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddAssetDialog = false }) {
                    Text("Dismiss", color = AegisTextSecondary)
                }
            }
        )
    }
}

@Composable
fun BlueprintMetricItem(title: String, targetStr: String, actualStr: String, complianceText: String, color: Color) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(actualStr, fontSize = 11.sp, color = color, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(complianceText, fontSize = 9.sp, color = AegisTextDim)
            Text(targetStr, fontSize = 9.sp, color = AegisTextSecondary)
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
fun AllocationLabel(color: Color, label: String, pct: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("$label ($pct%)", fontSize = 8.sp, color = AegisTextSecondary)
    }
}

// ==================== 4. GROWTH TAB (HABITS, DEEP WORK TIMER) ====================
@Composable
fun GrowthTab(viewModel: AppViewModel) {
    val habits by viewModel.habits.collectAsState()
    val goals by viewModel.goals.collectAsState()
    
    // Timer state
    val timerMin by viewModel.focusTimerMinutes.collectAsState()
    val timerSec by viewModel.focusTimerSeconds.collectAsState()
    val timerRunning by viewModel.isFocusTimerRunning.collectAsState()
    val activeMode by viewModel.activeFocusMode.collectAsState()

    var showCreateHabitDialog by remember { mutableStateOf(false) }
    var hName by remember { mutableStateOf("") }
    var hCat by remember { mutableStateOf("Focus") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "GROWTH HUB & TIMER",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = AegisPrimary,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Track active habit chains and deep focus sessions",
                    fontSize = 11.sp,
                    color = AegisTextSecondary
                )
            }
        }

        // Focus Block Timer Controller
        Card(
            colors = CardDefaults.cardColors(containerColor = AegisSurface),
            border = BorderStroke(1.dp, AegisPrimary.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("DEEP WORK PRODUCTIVIY LAB", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AegisPrimary)
                    Badge(containerColor = AegisPrimary.copy(alpha = 0.1f), contentColor = AegisPrimary) {
                        Text(activeMode, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(2.dp))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // The Clock Display
                Text(
                    text = String.format("%02d:%02d", timerMin, timerSec),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    color = AegisPrimary
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Preset options
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15, 25, 45).forEach { mins ->
                        Button(
                            onClick = { viewModel.selectFocusMinutes(mins) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (timerMin == mins && !timerRunning) AegisPrimary else AegisBorder
                            ),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("${mins}m", fontSize = 11.sp, color = if (timerMin == mins && !timerRunning) Color.Black else Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (timerRunning) viewModel.pauseFocusTimer() else viewModel.startFocusTimer()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                        modifier = Modifier.weight(1f).testTag("start_timer_button")
                    ) {
                        Icon(
                            imageVector = if (timerRunning) Icons.Default.Close else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (timerRunning) "Pause Block" else "Activate Block", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    // Mode toggles
                    Button(
                        onClick = {
                            val nextMode = when (activeMode) {
                                "DEEP WORK" -> "STUDY"
                                "STUDY" -> "EXAM"
                                else -> "DEEP WORK"
                            }
                            viewModel.setFocusMode(nextMode)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AegisBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Change State", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }

        // Habits section
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SELF-DISCIPLINE STREAKS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary, letterSpacing = 0.5.sp)
            IconButton(onClick = { showCreateHabitDialog = true }, modifier = Modifier.size(24.dp).testTag("add_habit_button")) {
                Icon(Icons.Default.Add, contentDescription = "Add Habit", tint = AegisPrimary)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(habits) { habit ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AegisSurface, shape = RoundedCornerShape(8.dp))
                        .border(1.dp, AegisBorder, shape = RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(habit.name, fontSize = 13.sp, color = AegisTextPrimary, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Streak: ", fontSize = 11.sp, color = AegisTextSecondary)
                            Text("${habit.streak} days", fontSize = 11.sp, color = AegisPrimary, fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = { viewModel.completeHabit(habit) },
                        colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(32.dp).testTag("complete_habit_${habit.id}")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Log Chain", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showCreateHabitDialog) {
        AlertDialog(
            onDismissRequest = { showCreateHabitDialog = false },
            containerColor = AegisSurface,
            title = { Text("Establish Habit Chain", color = AegisPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = hName,
                        onValueChange = { hName = it },
                        label = { Text("Habit Statement") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hCat,
                        onValueChange = { hCat = it },
                        label = { Text("Category (e.g. Focus, Finance, Health)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (hName.isNotEmpty()) {
                            viewModel.createHabit(hName, hCat)
                        }
                        showCreateHabitDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary)
                ) {
                    Text("Establish", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateHabitDialog = false }) {
                    Text("Cancel", color = AegisTextSecondary)
                }
            }
        )
    }
}

// ==================== 5. SYSTEM & SECURITY TAB ====================
@Composable
fun SystemTab(viewModel: AppViewModel) {
    val auditLogs by viewModel.auditLogs.collectAsState()
    val blockwebsites by viewModel.webBlocklist.collectAsState()
    val partner by viewModel.accountabilityPartner.collectAsState()
    val classifications by viewModel.appClassifications.collectAsState()

    var showEditPartner by remember { mutableStateOf(false) }
    var partName by remember { mutableStateOf(partner.name) }
    var partEmail by remember { mutableStateOf(partner.email) }
    var partPhone by remember { mutableStateOf(partner.phone) }

    var searchQuery by remember { mutableStateOf("") }

    val dateForm = SimpleDateFormat("MMM dd, HH:mm:ss", Locale.US)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        // 1. Header Shield
        item {
            Column {
                Text(
                    text = "SYSTEM & INTEGRITY",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = AegisPrimary,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Compliance logs, locks, and partner credentials",
                    fontSize = 11.sp,
                    color = AegisTextSecondary
                )
            }
        }

        // 2. Accountability Section Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AegisSurface),
                border = BorderStroke(1.dp, AegisBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("PRIMARY ACCOUNTABILITY PARTNER", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AegisPrimary)
                        IconButton(onClick = { showEditPartner = true }, modifier = Modifier.size(24.dp).testTag("edit_partner_button")) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Partner", tint = AegisPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Name: ${partner.name}", fontSize = 13.sp, color = AegisTextPrimary, fontWeight = FontWeight.Bold)
                    Text("Secured Endpoint: ${partner.email}", fontSize = 12.sp, color = AegisTextSecondary)
                    Text("Phone/SMS Gateway: ${partner.phone}", fontSize = 12.sp, color = AegisTextSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        partner.groupsList.forEach { grp ->
                            Badge(containerColor = AegisPrimary.copy(alpha = 0.1f), contentColor = AegisPrimary) {
                                Text(grp, fontSize = 9.sp, modifier = Modifier.padding(2.dp))
                            }
                        }
                    }
                }
            }
        }

        // 2.5 Aegis Content Shield (Parental Protection / Adult content filters / Manga blocking)
        item {
            val bannedKeywords by viewModel.bannedKeywords.collectAsState()
            val dnsShieldEnabled by viewModel.dnsShieldEnabled.collectAsState()
            var newKeywordText by remember { mutableStateOf("") }
            var showAddDomainDialog by remember { mutableStateOf(false) }
            var newDomainName by remember { mutableStateOf("") }
            var newDomainCategory by remember { mutableStateOf("Adult Content") }

            Card(
                colors = CardDefaults.cardColors(containerColor = AegisSurface),
                border = BorderStroke(1.dp, AegisPrimary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("adult_shield_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Active Adult Shield",
                                tint = AegisPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "AEGIS ADULT & MANGA PROTECT",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = AegisTextPrimary,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.5.sp
                            )
                        }
                        
                        Badge(
                            containerColor = if (dnsShieldEnabled) AegisPrimary.copy(alpha = 0.15f) else AegisError.copy(alpha = 0.15f),
                            contentColor = if (dnsShieldEnabled) AegisPrimary else AegisError
                        ) {
                            Text(
                                text = if (dnsShieldEnabled) "ACTIVE INTEGRITY" else "SHIELD OFF",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Hardware-enforced content shield intercepting pornographic portals, x-rated manga / manhua hubs, and explicit search query loops.",
                        fontSize = 11.sp,
                        color = AegisTextSecondary,
                        lineHeight = 15.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // DNS Protection Block
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AegisSurfaceElevated, shape = RoundedCornerShape(8.dp))
                            .border(1.dp, AegisBorder, shape = RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Enforce Network-Level DNS Filter",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = AegisTextPrimary
                            )
                            Text(
                                "Routes traffic over CleanBrowsing secure filters to intercept 100% of porn, strip, and toxic domains device-wide.",
                                fontSize = 9.sp,
                                color = AegisTextDim,
                                lineHeight = 12.sp
                            )
                        }
                        Switch(
                            checked = dnsShieldEnabled,
                            onCheckedChange = { viewModel.toggleDnsShield() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AegisPrimary,
                                checkedTrackColor = AegisPrimary.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.testTag("dns_shield_switch")
                        )
                    }

                    if (dnsShieldEnabled) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "💡 Tactical Setup: For bulletproof absolute protection, Sarah recommends configuring Private DNS on this device to: adult-filter-dns.cleanbrowsing.org",
                            fontSize = 9.sp,
                            color = AegisPrimary,
                            lineHeight = 12.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        "BANNED ADULT KEYWORDS & METADATA SEALS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = AegisSecondary,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    // Banned keywords input elements
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = newKeywordText,
                            onValueChange = { newKeywordText = it },
                            placeholder = { Text("Add banned word...", fontSize = 11.sp, color = AegisTextDim) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = AegisSurfaceElevated,
                                unfocusedContainerColor = AegisSurfaceElevated,
                                focusedBorderColor = AegisSecondary.copy(alpha = 0.6f),
                                unfocusedBorderColor = AegisBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("keyword_input_field")
                        )
                        Button(
                            onClick = {
                                if (newKeywordText.isNotBlank()) {
                                    viewModel.addBannedKeyword(newKeywordText)
                                    newKeywordText = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AegisSecondary),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.height(46.dp).testTag("add_keyword_button")
                        ) {
                            Text("Seal", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Chip/Badge list of banned keywords
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        bannedKeywords.forEach { kw ->
                            Row(
                                modifier = Modifier
                                    .background(AegisSurfaceElevated, shape = RoundedCornerShape(12.dp))
                                    .border(1.dp, AegisBorder, shape = RoundedCornerShape(12.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(kw, fontSize = 10.sp, color = AegisTextPrimary)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove",
                                    tint = AegisError,
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clickable { viewModel.removeBannedKeyword(kw) }
                                        .testTag("remove_keyword_$kw")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { showAddDomainDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("add_custom_block_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary.copy(alpha = 0.15f), contentColor = AegisPrimary)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Custom Web Domain Interception", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Dialog for adding custom domain
            if (showAddDomainDialog) {
                AlertDialog(
                    onDismissRequest = { showAddDomainDialog = false },
                    title = {
                        Text(
                            "ADD SECURED DOMAIN INTERCEPT",
                            color = AegisPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    },
                    text = {
                        Column {
                            Text(
                                "Register domain to block list.",
                                fontSize = 11.sp,
                                color = AegisTextSecondary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = newDomainName,
                                onValueChange = { newDomainName = it },
                                label = { Text("Domain (e.g. sketchy-site.org)", fontSize = 11.sp) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = AegisPrimary,
                                    unfocusedBorderColor = AegisBorder
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("new_domain_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = newDomainCategory,
                                onValueChange = { newDomainCategory = it },
                                label = { Text("Category (e.g. Manga/NSFW)", fontSize = 11.sp) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = AegisPrimary,
                                    unfocusedBorderColor = AegisBorder
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("new_domain_cat_input")
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (newDomainName.isNotBlank()) {
                                    viewModel.addNewWebsiteToBlock(newDomainName.trim(), newDomainCategory.trim())
                                    newDomainName = ""
                                    showAddDomainDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary)
                        ) {
                            Text("Add Filter")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddDomainDialog = false }) {
                            Text("Cancel", color = AegisTextSecondary)
                        }
                    },
                    containerColor = AegisSurface,
                    textContentColor = AegisTextPrimary
                )
            }
        }

        // 3. Web Filter Section Header
        item {
            Text("WEB BLOCK FILTER STATUS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary, letterSpacing = 0.5.sp)
        }

        // 4. Web Block Website Items
        items(blockwebsites) { web ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AegisSurface, shape = RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(web.domain, fontSize = 12.sp, color = AegisTextPrimary, fontWeight = FontWeight.Bold)
                    Text(web.category, fontSize = 10.sp, color = AegisTextSecondary)
                }

                Switch(
                    checked = web.isEnabled,
                    onCheckedChange = { viewModel.toggleWebsiteBlocked(web) },
                    colors = SwitchDefaults.colors(checkedThumbColor = AegisPrimary, checkedTrackColor = AegisPrimary.copy(alpha = 0.3f))
                )
            }
        }

        // 5. Automatic App Classification Section Header
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI APP CLASSIFIER (GEMINI CORE)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AegisPrimary,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "Scans package signatures and classifies category",
                            fontSize = 9.sp,
                            color = AegisTextSecondary
                        )
                    }
                    Button(
                        onClick = { viewModel.triggerPackageScannerIfNeeded(force = true) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.height(28.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary.copy(alpha = 0.15f), contentColor = AegisPrimary)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rescan", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                // Search bar for packages
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter package signatures...", fontSize = 11.sp, color = AegisTextDim) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = AegisSurface,
                        unfocusedContainerColor = AegisSurface,
                        focusedBorderColor = AegisPrimary.copy(alpha = 0.6f),
                        unfocusedBorderColor = AegisBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                )
            }
        }

        // 6. Classified App Items
        val filteredClassifications = classifications.filter {
            it.appName.contains(searchQuery, ignoreCase = true) || it.packageName.contains(searchQuery, ignoreCase = true)
        }

        if (filteredClassifications.isEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AegisSurface, shape = RoundedCornerShape(8.dp))
                        .border(1.dp, AegisBorder, shape = RoundedCornerShape(8.dp))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = AegisPrimary, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Auto-classifying packages via Gemini API model...", fontSize = 11.sp, color = AegisTextSecondary)
                }
            }
        } else {
            items(filteredClassifications) { cl ->
                val badgeColor = when (cl.category) {
                    "Gaming" -> AegisError
                    "Social Media" -> AegisSecondary
                    "AI Tools" -> AegisPrimary
                    "Productivity" -> Color(0xFF4CAF50)
                    "Communication" -> Color(0xFF03A9F4)
                    "Finance" -> Color(0xFFFFC107)
                    "Education" -> Color(0xFF9C27B0)
                    else -> AegisTextSecondary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AegisSurface, shape = RoundedCornerShape(8.dp))
                        .border(1.dp, AegisBorder, shape = RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(cl.appName, fontSize = 12.sp, color = AegisTextPrimary, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "AI",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = AegisPrimary,
                                modifier = Modifier
                                    .background(AegisPrimary.copy(alpha = 0.15f), shape = RoundedCornerShape(3.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                        Text(cl.packageName, fontSize = 10.sp, color = AegisTextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Certainty: ${(cl.confidence * 100).toInt()}%", fontSize = 8.sp, color = AegisTextSecondary)
                    }

                    Badge(
                        containerColor = badgeColor.copy(alpha = 0.15f),
                        contentColor = badgeColor
                    ) {
                        Text(
                            cl.category.uppercase(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 7. Audit Logs Section Header
        item {
            Text("SECURE POSTURE AUDIT RECORDS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary, letterSpacing = 0.5.sp)
        }

        // 8. Audit Log Items
        items(auditLogs) { log ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AegisSurface, shape = RoundedCornerShape(6.dp))
                    .border(1.dp, AegisBorder, shape = RoundedCornerShape(6.dp))
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = log.eventType,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (log.eventType in listOf("TAMPER_DETECTED", "BUDGET_EXCEEDED")) AegisError else AegisPrimary,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = dateForm.format(Date(log.timestamp)),
                        fontSize = 9.sp,
                        color = AegisTextDim
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = log.details, fontSize = 11.sp, color = AegisTextSecondary)
            }
        }
    }

    if (showEditPartner) {
        AlertDialog(
            onDismissRequest = { showEditPartner = false },
            containerColor = AegisSurface,
            title = { Text("Accountability Configuration", color = AegisPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = partName,
                        onValueChange = { partName = it },
                        label = { Text("Name") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = partEmail,
                        onValueChange = { partEmail = it },
                        label = { Text("Partner Email") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = partPhone,
                        onValueChange = { partPhone = it },
                        label = { Text("Partner Phone") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.configurePartner(partName, partEmail, partPhone)
                        showEditPartner = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary)
                ) {
                    Text("Sync settings", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditPartner = false }) {
                    Text("Dismiss", color = AegisTextSecondary)
                }
            }
        )
    }
}

enum class MarkerType {
    Pill,
    DotGrid,
    MiniSquareGrid,
    HourBar
}

@Composable
fun ProgressIndicatorRow(
    label: String,
    count: Int,
    passedCount: Int,
    markerType: MarkerType
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                color = AegisTextSecondary,
                letterSpacing = 0.5.sp
            )
            Text(
                text = "$passedCount / $count",
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                color = AegisPrimary,
                letterSpacing = 0.5.sp
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        when (markerType) {
            MarkerType.Pill -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(count) { idx ->
                        val isPassed = idx < passedCount
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(2.5.dp))
                                .background(if (isPassed) Color.White else Color.White.copy(alpha = 0.12f))
                                .border(
                                    width = if (isPassed) 0.dp else 0.5.dp,
                                    color = if (isPassed) Color.Transparent else Color.White.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(2.5.dp)
                                )
                        )
                    }
                }
            }
            MarkerType.DotGrid -> {
                val columns = if (count == 52) 13 else 10
                val rows = (count + columns - 1) / columns
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    for (r in 0 until rows) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (c in 0 until columns) {
                                val idx = r * columns + c
                                if (idx < count) {
                                    val isPassed = idx < passedCount
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (isPassed) Color.White else Color.White.copy(alpha = 0.12f))
                                            .border(
                                                width = if (isPassed) 0.dp else 0.5.dp,
                                                color = if (isPassed) Color.Transparent else Color.White.copy(alpha = 0.25f),
                                                shape = CircleShape
                                            )
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(5.dp))
                                }
                            }
                        }
                    }
                }
            }
            MarkerType.MiniSquareGrid -> {
                val columns = if (count > 20) 16 else 10
                val rows = (count + columns - 1) / columns
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    for (r in 0 until rows) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (c in 0 until columns) {
                                val idx = r * columns + c
                                if (idx < count) {
                                    val isPassed = idx < passedCount
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(
                                                if (isPassed) Color.White else Color.White.copy(alpha = 0.12f),
                                                RoundedCornerShape(1.dp)
                                            )
                                            .border(
                                                width = if (isPassed) 0.dp else 0.5.dp,
                                                color = if (isPassed) Color.Transparent else Color.White.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(1.dp)
                                            )
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(6.dp))
                                }
                            }
                        }
                    }
                }
            }
            MarkerType.HourBar -> {
                Row(
                    modifier = Modifier.fillMaxWidth().height(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    repeat(count) { idx ->
                        val isPassed = idx < passedCount
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (idx % 6 == 0) 14.dp else if (idx % 2 == 0) 10.dp else 7.dp)
                                .background(
                                    if (isPassed) Color.White else Color.White.copy(alpha = 0.12f),
                                    RoundedCornerShape(0.5.dp)
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TemporalProgressMatrix(
    contracts: List<DisciplineContract>,
    presentMs: Long
) {
    val activeContract = contracts.firstOrNull { it.isLocked }
    
    val calendar = remember(presentMs) {
        java.util.Calendar.getInstance().apply {
            timeInMillis = presentMs
        }
    }
    
    val currentMonth = calendar.get(java.util.Calendar.MONTH) // 0 to 11
    val currentWeekOfYear = calendar.get(java.util.Calendar.WEEK_OF_YEAR) // 1 to 52
    val currentDayOfMonth = calendar.get(java.util.Calendar.DAY_OF_MONTH) // 1 to 31
    val maxDaysInMonth = calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    val currentHourOfDay = calendar.get(java.util.Calendar.HOUR_OF_DAY) // 0 to 23

    val (totalMonths, passedMonths, labelMonths) = remember(activeContract, currentMonth) {
        if (activeContract != null) {
            val total = (((activeContract.endDate - activeContract.startDate) / (30.437 * 24 * 3600 * 1000L)).toInt()).coerceIn(1, 12)
            val elapsed = (((System.currentTimeMillis() - activeContract.startDate) / (30.437 * 24 * 3600 * 1000L)).toInt()).coerceIn(0, total)
            Triple(total, elapsed, "MONTHS (DECREE)")
        } else {
            Triple(12, currentMonth, "MONTHS (YEAR)")
        }
    }

    val (totalWeeks, passedWeeks, labelWeeks) = remember(activeContract, currentWeekOfYear) {
        if (activeContract != null) {
            val total = (((activeContract.endDate - activeContract.startDate) / (7 * 24 * 3600 * 1000L)).toInt()).coerceIn(1, 52)
            val elapsed = (((System.currentTimeMillis() - activeContract.startDate) / (7 * 24 * 3600 * 1000L)).toInt()).coerceIn(0, total)
            Triple(total, elapsed, "WEEKS (DECREE)")
        } else {
            Triple(52, currentWeekOfYear, "WEEKS (YEAR)")
        }
    }

    val (totalDays, passedDays, labelDays) = remember(activeContract, currentDayOfMonth, maxDaysInMonth) {
        if (activeContract != null) {
            val total = (((activeContract.endDate - activeContract.startDate) / (24 * 3600 * 1000L)).toInt()).coerceIn(1, 31)
            val elapsed = (((System.currentTimeMillis() - activeContract.startDate) / (24 * 3600 * 1000L)).toInt()).coerceIn(0, total)
            Triple(total, elapsed, "DAYS (DECREE)")
        } else {
            Triple(maxDaysInMonth, currentDayOfMonth - 1, "DAYS (MONTH)")
        }
    }

    val totalHours = 24
    val passedHours = currentHourOfDay
    val labelHours = "HOURS (TODAY)"

    Card(
        colors = CardDefaults.cardColors(containerColor = AegisSurface),
        border = BorderStroke(1.dp, AegisBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "TEMPORAL COMPLIANCE MATRIX",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AegisPrimary,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.5.sp,
                modifier = Modifier.padding(bottom = 2.dp)
            )

            // MONTHS Row
            ProgressIndicatorRow(
                label = labelMonths,
                count = totalMonths,
                passedCount = passedMonths,
                markerType = MarkerType.Pill
            )

            // WEEKS Row
            ProgressIndicatorRow(
                label = labelWeeks,
                count = totalWeeks,
                passedCount = passedWeeks,
                markerType = MarkerType.DotGrid
            )

            // DAYS Row
            ProgressIndicatorRow(
                label = labelDays,
                count = totalDays,
                passedCount = passedDays,
                markerType = if (totalDays > 15) MarkerType.MiniSquareGrid else MarkerType.Pill
            )

            // HOURS Row
            ProgressIndicatorRow(
                label = labelHours,
                count = totalHours,
                passedCount = passedHours,
                markerType = MarkerType.HourBar
            )
        }
    }
}

@Composable
fun CommitmentContractTimelineWidget(
    contracts: List<DisciplineContract>,
    presentMs: Long,
    onShowMessage: (String) -> Unit = {}
) {
    // Determine active locked contract vs simulation
    val activeContract = contracts.firstOrNull { it.isLocked }
    
    // Configurable state
    var isCalibratedForEdge70 by remember { mutableStateOf(true) }
    var selectedStyleIndex by remember { mutableStateOf(0) } // 0: Grid Matrix, 1: Linear Chip Rail, 2: Radial Compliance Arc
    var isSimulationMode by remember { mutableStateOf(false) }
    var simulatedValue by remember { mutableStateOf(0.45f) } // slider 0.0 to 1.0

    val context = androidx.compose.ui.platform.LocalContext.current
    var customTargetMs by remember { mutableStateOf(presentMs) }

    val wellbeingPrefs = remember { context.getSharedPreferences("discipline_wellbeing_prefs", android.content.Context.MODE_PRIVATE) }
    var lastResetTimestamp by remember {
        val saved = wellbeingPrefs.getLong("last_reset_timestamp", 0L)
        if (saved == 0L) {
            val now = System.currentTimeMillis()
            wellbeingPrefs.edit().putLong("last_reset_timestamp", now).apply()
            mutableStateOf(now)
        } else {
            mutableStateOf(saved)
        }
    }
    
    val thirtyDaysMs = 30 * 24 * 3600 * 1000L
    
    val isWithin30DayFocus = remember(lastResetTimestamp, presentMs) {
        val elapsed = presentMs - lastResetTimestamp
        elapsed < thirtyDaysMs && elapsed >= 0L
    }
    
    val daysRemainingInFocusCycle = remember(lastResetTimestamp, presentMs) {
        val elapsed = presentMs - lastResetTimestamp
        val remMs = thirtyDaysMs - elapsed
        if (remMs <= 0L) 0 else (remMs / (24 * 3600 * 1000L)).toInt()
    }
    
    val daysPassedInFocusCycle = remember(lastResetTimestamp, presentMs) {
        val elapsed = presentMs - lastResetTimestamp
        if (elapsed <= 0L) 0 else (elapsed / (24 * 3600 * 1000L)).toInt().coerceAtMost(30)
    }

    var showLockedReminderDialog by remember { mutableStateOf(false) }
    var showMaintenanceUnlockDialog by remember { mutableStateOf(false) }
    
    val customDaysDiff = remember(customTargetMs, presentMs) {
        val targetCal = java.util.Calendar.getInstance().apply { timeInMillis = customTargetMs }
        val presentCal = java.util.Calendar.getInstance().apply { timeInMillis = presentMs }
        
        targetCal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        targetCal.set(java.util.Calendar.MINUTE, 0)
        targetCal.set(java.util.Calendar.SECOND, 0)
        targetCal.set(java.util.Calendar.MILLISECOND, 0)
        
        presentCal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        presentCal.set(java.util.Calendar.MINUTE, 0)
        presentCal.set(java.util.Calendar.SECOND, 0)
        presentCal.set(java.util.Calendar.MILLISECOND, 0)
        
        val diffMs = targetCal.timeInMillis - presentCal.timeInMillis
        (diffMs / (24 * 3600 * 1000L)).toInt()
    }

    val customTargetFormatted = remember(customTargetMs) {
        val sdf = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US)
        sdf.format(java.util.Date(customTargetMs))
    }
    
    // Contract metrics
    val contractTitle = activeContract?.title ?: "AEGIS FOCUS SENTINEL COVENANT"
    val contractDesc = activeContract?.description ?: "Default visual simulated 30-day focus commitment"
    
    val totalDurationMs = activeContract?.let { it.endDate - it.startDate } ?: (30 * 24 * 3600 * 1000L)
    val elapsedMs = activeContract?.let { (presentMs - it.startDate).coerceAtLeast(0L) } ?: (14 * 24 * 3600 * 1000L)
    
    val realRatio = (elapsedMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    val finalRatio = if (isSimulationMode) simulatedValue else realRatio
    
    val totalDays = (totalDurationMs / (24 * 3600 * 1000L)).toInt().coerceIn(1, 100)
    val passedDays = (totalDays * finalRatio).toInt().coerceIn(0, totalDays)
    val daysRemaining = totalDays - passedDays
    
    // Calibration parameters optimized for Motorola Edge 70 coordinates & curved waterfall edges
    val horizontalPadding = if (isCalibratedForEdge70) 28.dp else 14.dp
    val verticalItemSpacing = if (isCalibratedForEdge70) 18.dp else 10.dp
    val markerSize = if (isCalibratedForEdge70) 7.5.dp else 6.dp
    val textSpacingMultiplier = if (isCalibratedForEdge70) 1.25f else 1.0f

    Card(
        colors = CardDefaults.cardColors(containerColor = AegisSurface),
        border = BorderStroke(1.dp, AegisBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(verticalItemSpacing),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live Status Line
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (activeContract != null) AegisPrimary else AegisSecondary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (activeContract != null) "LOCKED RESOLVE ACTIVE" else "MOCK DESIGN ACTIVE (SIM)",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (activeContract != null) AegisPrimary else AegisSecondary,
                        letterSpacing = 1.sp
                    )
                }
                
                // Calibration indicator watermark for Motorola Edge 70
                if (isCalibratedForEdge70) {
                    Box(
                        modifier = Modifier
                            .background(AegisPrimary.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .border(0.5.dp, AegisPrimary, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "MOTO EDGE 70 PRECISE FIT",
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = AegisPrimary
                        )
                    }
                }
            }

            // Contract Info Block
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = contractTitle.uppercase(),
                    fontSize = (13f * textSpacingMultiplier).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = contractDesc,
                    fontSize = 9.sp,
                    color = AegisTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Switchable visual timeline marker styles
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .border(0.5.dp, AegisBorder, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                when (selectedStyleIndex) {
                    0 -> {
                        // STYLE 0: GRID MATRIX (passed = solid white, future = hollow outlined segment)
                        val columns = if (totalDays > 30) 12 else 10
                        val rows = (totalDays + columns - 1) / columns
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "COMMITMENT CHRONO GRID : $passedDays OF $totalDays DAYS SEAFARING",
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                color = AegisTextDim,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                for (r in 0 until rows) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        for (c in 0 until columns) {
                                            val idx = r * columns + c
                                            if (idx < totalDays) {
                                                val isPassed = idx < passedDays
                                                Box(
                                                    modifier = Modifier
                                                        .size(markerSize)
                                                        .clip(RoundedCornerShape(1.dp))
                                                        .background(if (isPassed) Color.White else Color.Transparent)
                                                        .border(
                                                            width = if (isPassed) 0.dp else 0.5.dp,
                                                            color = if (isPassed) Color.Transparent else Color.White.copy(alpha = 0.3f),
                                                            shape = RoundedCornerShape(1.dp)
                                                        )
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.size(markerSize))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        // STYLE 1: LINEAR CHIP RAIL
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "LINEAR COMPLIANCE RAIL PROGRESS",
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                color = AegisTextDim,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().height(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(totalDays) { idx ->
                                    val isPassed = idx < passedDays
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(if (idx % 5 == 0) 14.dp else 8.dp)
                                            .background(
                                                if (isPassed) Color.White else Color.White.copy(alpha = 0.12f),
                                                RoundedCornerShape(0.5.dp)
                                            )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("LAUNCH: 0%", fontSize = 7.sp, fontFamily = FontFamily.Monospace, color = AegisTextSecondary)
                                Text("CURRENT: ${(finalRatio * 100).toInt()}%", fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = Color.White)
                                Text("RELEASE: 100%", fontSize = 7.sp, fontFamily = FontFamily.Monospace, color = AegisTextSecondary)
                            }
                        }
                    }
                    2 -> {
                        // STYLE 2: SEGMENTED RADIAL CANVAS RING
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.foundation.Canvas(modifier = Modifier.size(80.dp)) {
                                val strokeWidth = 5.dp.toPx()
                                val gapAngle = 4f
                                val totalSegments = totalDays
                                val sweepArc = (360f - (gapAngle * totalSegments)) / totalSegments
                                
                                for (i in 0 until totalSegments) {
                                    val isPassed = i < passedDays
                                    val startAngle = -90f + i * (sweepArc + gapAngle)
                                    drawArc(
                                        color = if (isPassed) Color.White else Color.White.copy(alpha = 0.15f),
                                        startAngle = startAngle,
                                        sweepAngle = sweepArc,
                                        useCenter = false,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                                            width = strokeWidth,
                                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                                        )
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${(finalRatio * 100).toInt()}%",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color.White
                                )
                                Text(
                                    text = "DAY $passedDays",
                                    fontSize = 7.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = AegisPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Quick timeline statistics row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("DAYS TRANSCENDED", fontSize = 7.sp, color = AegisTextDim, fontFamily = FontFamily.Monospace)
                    Text("$passedDays / $totalDays DAYS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, fontFamily = FontFamily.Monospace)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("COUNTDOWN REMAINING", fontSize = 7.sp, color = AegisTextDim, fontFamily = FontFamily.Monospace)
                    Text("$daysRemaining DAYS LEFT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AegisPrimary, fontFamily = FontFamily.Monospace)
                }
            }

            // Custom Date Difference and Countdown Checker
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                    .border(0.5.dp, AegisBorder, RoundedCornerShape(6.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Calendar",
                            tint = AegisSecondary,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "CHRONO DIFFERENCE CHECKER",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = AegisSecondary
                        )
                    }
                    
                    if (customTargetMs != presentMs) {
                        Text(
                            text = "RESET TO TODAY",
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = AegisPrimary,
                            modifier = Modifier
                                .clickable {
                                    customTargetMs = presentMs
                                    onShowMessage("Reset to today's date.")
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val calendarInstance = java.util.Calendar.getInstance().apply { timeInMillis = customTargetMs }
                                android.app.DatePickerDialog(
                                    context,
                                    { _, year, month, dayOfMonth ->
                                        val newCal = java.util.Calendar.getInstance().apply {
                                            set(year, month, dayOfMonth, 0, 0, 0)
                                        }
                                        customTargetMs = newCal.timeInMillis
                                        onShowMessage("Target date: " + java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(java.util.Date(newCal.timeInMillis)))
                                    },
                                    calendarInstance.get(java.util.Calendar.YEAR),
                                    calendarInstance.get(java.util.Calendar.MONTH),
                                    calendarInstance.get(java.util.Calendar.DAY_OF_MONTH)
                                ).show()
                            }
                    ) {
                        Text(
                            text = "TARGET DATE (CLICK TO SELECT)",
                            fontSize = 7.sp,
                            color = AegisTextDim,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = customTargetFormatted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "DIFFERENCE",
                            fontSize = 7.sp,
                            color = AegisTextDim,
                            fontFamily = FontFamily.Monospace
                        )
                        val diffText = when {
                            customDaysDiff == 0 -> "TODAY (0 DAYS DIFF)"
                            customDaysDiff > 0 -> "$customDaysDiff DAYS REMAINING"
                            else -> "${-customDaysDiff} DAYS AGO"
                        }
                        Text(
                            text = diffText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (customDaysDiff >= 0) AegisPrimary else AegisError,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            // 30-DAY DIGITAL WELLBEING FOCUS CYCLE
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                    .border(0.5.dp, AegisBorder, RoundedCornerShape(6.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock icon",
                            tint = if (isWithin30DayFocus) AegisPrimary else AegisSecondary,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "30-DAY DIGITAL WELLBEING FOCUS CYCLE",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (isWithin30DayFocus) AegisPrimary else AegisSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(
                                if (isWithin30DayFocus) AegisPrimary.copy(alpha = 0.15f) else AegisSecondary.copy(alpha = 0.15f),
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isWithin30DayFocus) "LOCK ACTIVE" else "MAINTENANCE RESTORED",
                            fontSize = 6.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (isWithin30DayFocus) AegisPrimary else AegisSecondary
                        )
                    }
                }

                // Progress Indicator Bar
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ELAPSED: $daysPassedInFocusCycle DAYS",
                            fontSize = 7.sp,
                            color = AegisTextDim,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "REMAINING: $daysRemainingInFocusCycle DAYS/30",
                            fontSize = 7.sp,
                            color = if (isWithin30DayFocus) AegisPrimary else AegisTextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = (daysPassedInFocusCycle / 30f).coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = if (isWithin30DayFocus) AegisPrimary else AegisSecondary,
                        trackColor = AegisBorder
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Start Date Picker (Custom Focus Cycle Start)
                    Column(
                        modifier = Modifier
                            .clickable {
                                val calendarInstance = java.util.Calendar.getInstance().apply { timeInMillis = lastResetTimestamp }
                                android.app.DatePickerDialog(
                                    context,
                                    { _, year, month, dayOfMonth ->
                                        val newCal = java.util.Calendar.getInstance().apply {
                                            set(year, month, dayOfMonth, 0, 0, 0)
                                        }
                                        lastResetTimestamp = newCal.timeInMillis
                                        wellbeingPrefs.edit().putLong("last_reset_timestamp", newCal.timeInMillis).apply()
                                        onShowMessage("Cycle start updated to: " + java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(java.util.Date(newCal.timeInMillis)))
                                    },
                                    calendarInstance.get(java.util.Calendar.YEAR),
                                    calendarInstance.get(java.util.Calendar.MONTH),
                                    calendarInstance.get(java.util.Calendar.DAY_OF_MONTH)
                                ).show()
                            }
                    ) {
                        Text(
                            text = "FOCUS START DATE (CLICK TO SEED / SIMULATE)",
                            fontSize = 6.sp,
                            color = AegisTextDim,
                            fontFamily = FontFamily.Monospace
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.DateRange, contentDescription = null, tint = Color.White, modifier = Modifier.size(9.dp))
                            Text(
                                text = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(java.util.Date(lastResetTimestamp)),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    // Reset Focus Cycle Button (instant simulate)
                    Text(
                        text = "NEW 30-DAY RUN",
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = AegisTextSecondary,
                        modifier = Modifier
                            .background(AegisSurfaceElevated, RoundedCornerShape(4.dp))
                            .border(0.5.dp, AegisBorder, RoundedCornerShape(4.dp))
                            .clickable {
                                val now = System.currentTimeMillis()
                                lastResetTimestamp = now
                                wellbeingPrefs.edit().putLong("last_reset_timestamp", now).apply()
                                onShowMessage("Focus cycle reset successfully to start from today!")
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }

                // Launch Settings Actions (soft lock interactive button)
                Button(
                    onClick = {
                        if (isWithin30DayFocus) {
                            showLockedReminderDialog = true
                        } else {
                            showMaintenanceUnlockDialog = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isWithin30DayFocus) AegisSurfaceElevated else AegisPrimary,
                        contentColor = if (isWithin30DayFocus) AegisTextSecondary else Color.Black
                    ),
                    modifier = Modifier.fillMaxWidth().height(26.dp),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(0.5.dp, if (isWithin30DayFocus) AegisBorder else AegisPrimary),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    val settingsIcon = if (isWithin30DayFocus) Icons.Default.Lock else Icons.Default.Settings
                    Icon(settingsIcon, contentDescription = null, modifier = Modifier.size(10.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isWithin30DayFocus) "ACCESS SYSTEM SETTINGS (LOCKED)" else "RESTORE SYSTEM SETTINGS (MAINTENANCE AVAILABLE)",
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            if (showLockedReminderDialog) {
                AlertDialog(
                    onDismissRequest = { showLockedReminderDialog = false },
                    containerColor = AegisSurface,
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = AegisPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    },
                    title = {
                        Text(
                            text = "FOCUS CYCLING HARD LOCK",
                            color = AegisPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    },
                    text = {
                        Text(
                            text = "Aegis Shield has intercepted access.\n\nYou are currently within your 30-day focus wellbeing cycle.\n\n" +
                                   "To help you stay completely disciplined and defeat digital cravings, system administration settings remain locked.\n\n" +
                                   "STATUS: SAFEGUARD ACTIVE\n" +
                                   "DAYS ELAPSED: $daysPassedInFocusCycle DAYS\n" +
                                   "DAYS REMAINING: $daysRemainingInFocusCycle DAYS LEFT\n\n" +
                                   "Remain focused on your core objectives!",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = { showLockedReminderDialog = false },
                            colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary, contentColor = Color.Black),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text("I AM RESOLUTE & FOCUSED", fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            if (showMaintenanceUnlockDialog) {
                AlertDialog(
                    onDismissRequest = { showMaintenanceUnlockDialog = false },
                    containerColor = AegisSurface,
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = AegisSecondary,
                            modifier = Modifier.size(36.dp)
                        )
                    },
                    title = {
                        Text(
                            text = "MAINTENANCE MODE RESTORED",
                            color = AegisSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    },
                    text = {
                        Text(
                            text = "The 30-day focus wellbeing period has elapsed successfully!\n\n" +
                                   "You can now access your system configuration settings for device maintenance or updates.\n\n" +
                                   "Do you want to proceed and launch System Settings?",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    },
                    confirmButton = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    showMaintenanceUnlockDialog = false
                                    try {
                                        val intent = Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                        onShowMessage("Launching System Settings in Maintenance Window...")
                                        
                                        // Reset / start a fresh 30-day focus window
                                        val now = System.currentTimeMillis()
                                        lastResetTimestamp = now
                                        wellbeingPrefs.edit().putLong("last_reset_timestamp", now).apply()
                                    } catch (e: Exception) {
                                        onShowMessage("Settings trigger unavailable: ${e.localizedMessage}")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AegisSecondary, contentColor = Color.Black),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("LAUNCH SETTINGS & RE-LOCK", fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    showMaintenanceUnlockDialog = false
                                    val now = System.currentTimeMillis()
                                    lastResetTimestamp = now
                                    wellbeingPrefs.edit().putLong("last_reset_timestamp", now).apply()
                                    onShowMessage("Restarted a new 30-day focus run.")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AegisSurfaceElevated, contentColor = Color.White),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("START NEW 30-DAY CYCLE ONLY", fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showMaintenanceUnlockDialog = false }) {
                            Text("CLOSE", color = AegisTextDim, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                )
            }

            // Visual layout mode selection taps
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AegisSurfaceElevated, RoundedCornerShape(6.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("MATRIX", "RAIL", "RADIAL").forEachIndexed { index, title ->
                    val isSelected = selectedStyleIndex == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isSelected) Color.White else Color.Transparent)
                            .clickable {
                                selectedStyleIndex = index
                                onShowMessage("Timeline layout: $title mode selected.")
                            }
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (isSelected) Color.Black else AegisTextSecondary
                        )
                    }
                }
            }

            // Motorola Edge 70 Calibration & Interactive Simulation slider box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                    .border(0.5.dp, AegisBorder, RoundedCornerShape(6.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Toggles row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            isCalibratedForEdge70 = !isCalibratedForEdge70
                            onShowMessage(
                                if (isCalibratedForEdge70) "Calibrated for Motorola Edge 70: Bezels saved!"
                                else "Standard physical grid layout applied."
                            )
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .border(1.dp, if (isCalibratedForEdge70) AegisPrimary else AegisTextDim, RoundedCornerShape(2.dp))
                                .background(if (isCalibratedForEdge70) AegisPrimary else Color.Transparent)
                        ) {
                            if (isCalibratedForEdge70) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(10.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "EDGE 70 CALIBRATION",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (isCalibratedForEdge70) AegisPrimary else AegisTextSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { isSimulationMode = !isSimulationMode }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .border(1.dp, if (isSimulationMode) AegisSecondary else AegisTextDim, RoundedCornerShape(2.dp))
                                .background(if (isSimulationMode) AegisSecondary else Color.Transparent)
                        ) {
                            if (isSimulationMode) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(10.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SIMULATE",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (isSimulationMode) AegisSecondary else AegisTextSecondary
                        )
                    }
                }

                // Drag indicator / info text
                if (isSimulationMode) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "DRAG TO TESTING CORRIDOR:",
                                fontSize = 7.sp,
                                fontFamily = FontFamily.Monospace,
                                color = AegisSecondary
                            )
                            Text(
                                "${(simulatedValue * 100).toInt()}% PROGRESS",
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = AegisSecondary
                            )
                        }

                        Slider(
                            value = simulatedValue,
                            onValueChange = { simulatedValue = it },
                            colors = SliderDefaults.colors(
                                thumbColor = AegisSecondary,
                                activeTrackColor = AegisSecondary,
                                inactiveTrackColor = AegisBorder
                            ),
                            modifier = Modifier.fillMaxWidth().height(18.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Calibrated profile leverages tall 20:9 viewport ratio, curved glass borders safe buffers, and 1220p viewport elements scaling.",
                        fontSize = 7.sp,
                        fontFamily = FontFamily.Monospace,
                        color = AegisTextDim,
                        lineHeight = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
fun AiConsultantTab(viewModel: AppViewModel) {
    val consultantAnswer by viewModel.aiConsultantAnswer.collectAsState()
    val isAiConsulting by viewModel.isAiConsulting.collectAsState()
    val thinkingProcessLog by viewModel.thinkingProcessLog.collectAsState()
    var userQuery by remember { mutableStateOf("") }
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Star, contentDescription = null, tint = AegisPrimary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "AEGIS QUANTUM THINKING ENGINE",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = AegisPrimary,
                fontFamily = FontFamily.Monospace
            )
        }

        Text(
            "Query the deep cognitive mind core of Aegis. Utilizing gemini-3.1-pro-preview at High Thinking level, it de-escalates habit loops, predicts budgetary variances, and executes tactical discipline solutions.",
            fontSize = 11.sp,
            color = AegisTextSecondary
        )

        // Query input box Card
        Card(
            colors = CardDefaults.cardColors(containerColor = AegisSurface),
            border = BorderStroke(1.dp, AegisBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("INITIATE DEDUCTIVE QUERY", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AegisTextSecondary)

                OutlinedTextField(
                    value = userQuery,
                    onValueChange = { userQuery = it },
                    placeholder = { Text("Ask about curbing social habits, liquid cash vault reserves, or tactical asset portfolios...", fontSize = 11.sp, color = AegisTextDim) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = AegisPrimary,
                        unfocusedBorderColor = AegisBorder,
                        focusedContainerColor = Color.Black,
                        unfocusedContainerColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                        .testTag("ai_consultant_query_input"),
                    maxLines = 4
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (userQuery.isNotBlank() && !isAiConsulting) {
                                focusManager.clearFocus()
                                viewModel.runAiConsultant(userQuery.trim())
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                        enabled = userQuery.isNotBlank() && !isAiConsulting,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_consultant_submit_button")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Send, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ENGAGE COGNITIVE CORE", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }

                    if (consultantAnswer != null || thinkingProcessLog.isNotEmpty()) {
                        Button(
                            onClick = {
                                viewModel.clearConsultantAnswer()
                                userQuery = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AegisSurfaceElevated),
                            modifier = Modifier.testTag("ai_consultant_clear_button")
                        ) {
                            Text("RESET", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Live Log terminal during analysis
        if (isAiConsulting || (thinkingProcessLog.isNotEmpty() && consultantAnswer == null)) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Black),
                border = BorderStroke(1.dp, AegisPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(AegisPrimary)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "COGNITIVE STEPS RUNNING (HIGH THINKING LEVEL)...",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = AegisPrimary,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    thinkingProcessLog.forEach { step ->
                        Text(
                            text = "[ENGAGED] $step",
                            fontSize = 11.sp,
                            color = AegisPrimary.copy(alpha = 0.85f),
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 15.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "> awaiting model inference parts ",
                            fontSize = 11.sp,
                            color = AegisPrimary,
                            fontFamily = FontFamily.Monospace
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 6.dp, height = 12.dp)
                                .background(AegisPrimary)
                        )
                    }
                }
            }
        }

        // Answer Output display Card
        consultantAnswer?.let { answer ->
            Card(
                colors = CardDefaults.cardColors(containerColor = AegisSurface),
                border = BorderStroke(1.dp, AegisPrimary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("DEEP ADVISORY EXECUTION DECREE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AegisPrimary)
                        
                        IconButton(
                            onClick = {
                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(answer))
                            },
                            modifier = Modifier.size(24.dp).testTag("ai_consultant_copy_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Copy Response", tint = AegisPrimary, modifier = Modifier.size(16.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Visually formatted simple custom markdown reader for Aegis high contrast display
                    val lines = answer.split("\n")
                    lines.forEach { line ->
                        when {
                            line.startsWith("# ") -> {
                                Text(
                                    text = line.replace("# ", "").uppercase(),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AegisPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                            line.startsWith("## ") -> {
                                Text(
                                    text = line.replace("## ", "").uppercase(),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AegisSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                            line.startsWith("> ") -> {
                                Text(
                                    text = line.replace("> ", ""),
                                    fontSize = 11.sp,
                                    color = AegisPrimary.copy(alpha = 0.75f),
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier
                                        .background(Color.Black)
                                        .padding(8.dp)
                                        .fillMaxWidth()
                                )
                            }
                            line.startsWith("- ") || line.startsWith("* ") -> {
                                Text(
                                    text = "• " + line.substring(2),
                                    fontSize = 12.sp,
                                    color = AegisTextPrimary,
                                    lineHeight = 18.sp
                                )
                            }
                            else -> {
                                if (line.isNotBlank()) {
                                    Text(
                                        text = line,
                                        fontSize = 12.sp,
                                        color = AegisTextPrimary,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

