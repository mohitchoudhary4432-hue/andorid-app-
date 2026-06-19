package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import com.example.BuildConfig
import com.example.data.AppClassification
import com.example.data.AppDatabase
import com.example.data.SecurityAuditLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

class PackageClassificationService : Service() {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + job)
    private val TAG = "PkgClassService"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val specificPackage = intent?.getStringExtra("EXTRA_PACKAGE_NAME")
        Log.d(TAG, "PackageClassificationService starting command. Specific package: $specificPackage")
        scope.launch {
            try {
                if (specificPackage != null) {
                    classifySinglePackage(specificPackage)
                } else {
                    scanAndClassifyApps()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in classification script: ${e.message}", e)
            } finally {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun classifySinglePackage(packageName: String) {
        val pm = packageManager
        val label = try {
            val appInfo = pm.getApplicationInfo(packageName, 0)
            appInfo.loadLabel(pm).toString()
        } catch (e: Exception) {
            packageName
        }

        val candidate = listOf(Pair(packageName, label))

        val db = AppDatabase.getDatabase(applicationContext, scope)
        val dao = db.appDao()

        dao.insertAuditLog(
            SecurityAuditLog(
                timestamp = System.currentTimeMillis(),
                eventType = "AI_NEW_INSTALL_SCAN",
                details = "Detected new installation of '$label' ($packageName). Initiating AI safety categorization."
            )
        )

        val results = queryGeminiApiForClassification(candidate)
        if (results.isNotEmpty()) {
            dao.insertClassifications(results)
            val result = results[0]
            dao.insertAuditLog(
                SecurityAuditLog(
                    timestamp = System.currentTimeMillis(),
                    eventType = "AI_NEW_INSTALL_COMPLETED",
                    details = "AI Classification complete for '$label': Category='${result.category}', Restricted='${result.isRestricted}'."
                )
            )
        } else {
            val fallback = runLocalRuleBasedClassification(candidate)
            dao.insertClassifications(fallback)
            val result = fallback[0]
            dao.insertAuditLog(
                SecurityAuditLog(
                    timestamp = System.currentTimeMillis(),
                    eventType = "AI_NEW_INSTALL_FALLBACK",
                    details = "AI Offline. Local rules active for '$label': Category='${result.category}', Restricted='${result.isRestricted}'."
                )
            )
        }
    }

    private suspend fun scanAndClassifyApps() {
        val pm = packageManager
        val installedPkgs = pm.getInstalledPackages(0)

        // Gather real installed packages (filtering out standard system ones to avoid bloating API payload)
        val candidateApps = installedPkgs.filter {
            val flags = it.applicationInfo?.flags ?: 0
            val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0
            !isSystem || it.packageName.contains("google.android") || it.packageName.contains("chrome")
        }.map {
            val label = it.applicationInfo?.loadLabel(pm)?.toString() ?: it.packageName
            Pair(it.packageName, label)
        }.toMutableList()

        // Also seed standard apps to showcase full spectrum (Productivity, AI Tools, Social Media, Gaming, Finance, Browsers)
        // especially if running in a bare emulator environment with empty packages list!
        val seedApps = listOf(
            Pair("com.whatsapp", "WhatsApp"),
            Pair("com.instagram.android", "Instagram"),
            Pair("com.supercell.clashroyale", "Clash Royale"),
            Pair("com.google.android.apps.gemini", "Gemini AI"),
            Pair("com.Slack", "Slack"),
            Pair("com.binance.dev", "Binance"),
            Pair("com.instagram.threads", "Threads"),
            Pair("com.spotify.music", "Spotify"),
            Pair("com.netflix.mediaclient", "Netflix"),
            Pair("com.android.chrome", "Chrome Browser"),
            Pair("com.duolingo", "Duolingo"),
            Pair("com.openai.chatgpt", "ChatGPT"),
            Pair("com.notion.social", "Notion"),
            Pair("com.rovio.angrybirds", "Angry Birds")
        )

        for (seed in seedApps) {
            if (candidateApps.none { it.first == seed.first }) {
                candidateApps.add(seed)
            }
        }

        Log.d(TAG, "Discovered total candidates for categorization: ${candidateApps.size}")

        // Log security posture event
        val db = AppDatabase.getDatabase(applicationContext, scope)
        val dao = db.appDao()

        dao.insertAuditLog(
            SecurityAuditLog(
                timestamp = System.currentTimeMillis(),
                eventType = "AI_SCAN_INITIATED",
                details = "Background PackageClassificationService started. Scanning ${candidateApps.size} package signatures."
            )
        )

        // Classify using Gemini API
        val results = queryGeminiApiForClassification(candidateApps)

        if (results.isNotEmpty()) {
            dao.insertClassifications(results)
            Log.d(TAG, "Successfully processed and saved ${results.size} app classifications")

            dao.insertAuditLog(
                SecurityAuditLog(
                    timestamp = System.currentTimeMillis(),
                    eventType = "AI_SCAN_COMPLETED",
                    details = "AI Classification completed. Successfully categorized ${results.size} applications using Gemini flash model."
                )
            )
        } else {
            // Fallback: Rule-based local classification if API key is empty or call fails
            Log.w(TAG, "Using local fallback rules because Gemini API classification returned empty results.")
            val fallbackResults = runLocalRuleBasedClassification(candidateApps)
            dao.insertClassifications(fallbackResults)

            dao.insertAuditLog(
                SecurityAuditLog(
                    timestamp = System.currentTimeMillis(),
                    eventType = "AI_SCAN_FALLBACK",
                    details = "AI Engine offline or pending service setup. Applied Aegis dynamic-matching rules to classify ${fallbackResults.size} signatures."
                )
            )
        }
    }

    private suspend fun queryGeminiApiForClassification(apps: List<Pair<String, String>>): List<AppClassification> {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(TAG, "No valid GEMINI_API_KEY found, bypassing API call.")
            return emptyList()
        }

        try {
            // Build bullet points lists of apps for LLM context
            val appsJsonArray = JSONArray()
            for (app in apps) {
                val obj = JSONObject()
                obj.put("packageName", app.first)
                obj.put("appName", app.second)
                appsJsonArray.put(obj)
            }

            val prompt = """
                You are high-security index classification system of Aegis Secure Control.
                Task: Classify each package and app from the input user list into exactly one of these allowed categories:
                - Productivity
                - AI Tools
                - Browser
                - Communication
                - Social Media
                - Entertainment
                - Gaming
                - Finance
                - Education
                - Utility Tools
                - Other

                And determine if the application must be security-restricted and blocked based on distraction or protection rules.
                Aegis policies dictate that:
                1. GENERATIVE AI TOOLS (like ChatGPT, Gemini, Claude, Copilot, Perplexity, OpenAI) are strictly UNRESTRICTED and UNBLOCKED (isRestricted must be false). They are essential assistance tools.
                2. PRODUCTIVITY, COMMUNICATION, UTILITY TOOLS, FINANCE/PAYMENT apps and AI TOOLS are essential focus/work resources and must be UNRESTRICTED and UNBLOCKED (isRestricted must be false). This includes tools like calendar, settings, calculator, chat, email, doc, Slack, WhatsApp, banking apps, payment apps.
                3. ALL WEB BROWSERS (Chrome, Browser, Firefox, Edge, Opera, Safari, Brave, etc.) are strictly RESTRICTED and BLOCKED (isRestricted must be true) to disable unfiltered content leaks and web bypasses.
                4. All social media, gaming, gambling, streaming/video entertainment, and pornographic/adult apps are strictly restricted.
                5. Any application whose app label (appName) or package signature suggests addictive nature or distraction (e.g. including terms like 'poker', 'casino', 'bet', 'slots', 'scroll', 'clash', 'play', 'movie', 'game', 'insta', 'tiktok') must be restricted under active commitment contracts, unless it belongs to the Productivity, Communication, Utility Tools, or Finance classification list.
                
                Input applications list:
                ${appsJsonArray.toString(2)}

                Response Format Requirement: 
                You must return a valid JSON array of objects. Do not write any explanations, markdown code blocks, or preamble. Just output the raw JSON array.
                Example structure:
                [
                  {
                    "packageName": "com.instagram.android",
                    "appName": "Instagram",
                    "category": "Social Media",
                    "confidence": 0.99,
                    "isRestricted": true
                  }
                ]
            """.trimIndent()

            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.connectTimeout = 30000
            conn.readTimeout = 30000

            val requestJson = JSONObject()
            val contentsArray = JSONArray()
            val contentObj = JSONObject()
            val partsArray = JSONArray()
            val partObj = JSONObject()
            partObj.put("text", prompt)
            partsArray.put(partObj)
            contentObj.put("parts", partsArray)
            contentsArray.put(contentObj)
            requestJson.put("contents", contentsArray)

            val configObj = JSONObject()
            val formatObj = JSONObject()
            val textObj = JSONObject()
            textObj.put("mimeType", "application/json")
            formatObj.put("text", textObj)
            configObj.put("responseFormat", formatObj)
            requestJson.put("generationConfig", configObj)

            withContext(Dispatchers.IO) {
                conn.outputStream.bufferedWriter().use { writer ->
                    writer.write(requestJson.toString())
                    writer.flush()
                }
            }

            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                Log.d(TAG, "Gemini network response received standard length: ${responseText.length}")

                val mainResponse = JSONObject(responseText)
                val candidates = mainResponse.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val candidate = candidates.getJSONObject(0)
                    val content = candidate.optJSONObject("content")
                    val partsArray = content?.optJSONArray("parts")
                    val partObj = partsArray?.optJSONObject(0)
                    val cleanText = partObj?.optString("text")

                    if (!cleanText.isNullOrEmpty()) {
                        val items = JSONArray(cleanText)
                        val resultsList = mutableListOf<AppClassification>()
                        for (i in 0 until items.length()) {
                            val item = items.getJSONObject(i)
                            val pkg = item.getString("packageName")
                            val name = item.getString("appName")
                            val cat = item.getString("category")
                            val conf = item.optDouble("confidence", 1.0)
                            val isRestricted = item.optBoolean("isRestricted", false)
                            
                            val pkgLower = pkg.lowercase()
                            val nameLower = name.lowercase()
                            
                            val isAiApp = pkgLower.contains("gemini") || pkgLower.contains("chatgpt") || pkgLower.contains("claude") || 
                                          pkgLower.contains("copilot") || pkgLower.contains("perplexity") || pkgLower.contains("openai") ||
                                          nameLower.contains("gemini") || nameLower.contains("chatgpt") || nameLower.contains("claude") ||
                                          nameLower.contains("copilot") || nameLower.contains("perplexity")
                                          
                            val isBrowser = pkgLower.contains("browser") || pkgLower.contains("chrome") || pkgLower.contains("firefox") || 
                                            pkgLower.contains("opera") || pkgLower.contains("edge") || pkgLower.contains("brave") || 
                                            pkgLower.contains("safari") || nameLower.contains("browser") || nameLower.contains("chrome") || 
                                            nameLower.contains("firefox") || nameLower.contains("opera") || nameLower.contains("edge") || 
                                            nameLower.contains("brave") || nameLower.contains("safari")

                            val isWhatsapp = pkgLower.contains("whatsapp") || nameLower.contains("whatsapp")

                            val finalCategory = when {
                                isAiApp -> "AI Tools"
                                isBrowser -> "Browser"
                                isWhatsapp -> "Communication"
                                else -> cat
                            }
                            
                            val isAllowedCategory = finalCategory in listOf("Productivity", "Communication", "Utility Tools", "AI Tools", "Finance")

                            val finalRestricted = when {
                                isAiApp -> false
                                isBrowser -> true
                                isWhatsapp -> false
                                isAllowedCategory -> false
                                else -> isRestricted
                            }

                            resultsList.add(
                                AppClassification(
                                    packageName = pkg,
                                    appName = name,
                                    category = finalCategory,
                                    confidence = conf,
                                    timestamp = System.currentTimeMillis(),
                                    isRestricted = finalRestricted
                                )
                            )
                        }
                        return resultsList
                    }
                }
            } else {
                Log.e(TAG, "Gemini API error code: ${conn.responseCode}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gemini classification API error occurred: ${e.message}", e)
        }
        return emptyList()
    }

    private fun runLocalRuleBasedClassification(apps: List<Pair<String, String>>): List<AppClassification> {
        return apps.map { app ->
            val pkg = app.first.lowercase()
            val label = app.second.lowercase()
            
            val isAiApp = pkg.contains("gemini") || pkg.contains("chatgpt") || pkg.contains("claude") || 
                          pkg.contains("copilot") || pkg.contains("perplexity") || pkg.contains("openai") ||
                          label.contains("gemini") || label.contains("chatgpt") || label.contains("claude") ||
                          label.contains("copilot") || label.contains("perplexity")
                          
            val isBrowser = pkg.contains("browser") || pkg.contains("chrome") || pkg.contains("firefox") || 
                            pkg.contains("opera") || pkg.contains("edge") || pkg.contains("brave") || 
                            pkg.contains("safari") || label.contains("browser") || label.contains("chrome") || 
                            label.contains("firefox") || label.contains("opera") || label.contains("edge") || 
                            label.contains("brave") || label.contains("safari")

            val isWhatsapp = pkg.contains("whatsapp") || label.contains("whatsapp")

            val category = when {
                isAiApp -> "AI Tools"
                isBrowser -> "Browser"
                isWhatsapp -> "Communication"
                pkg.contains("porn") || pkg.contains("xxx") || pkg.contains("hentai") || pkg.contains("redtube") || pkg.contains("xvideos") || pkg.contains("nhentai") || label.contains("porn") || label.contains("adult") -> "Adult Content"
                pkg.contains("manga") || pkg.contains("manhua") || pkg.contains("manhwa") || pkg.contains("comic") || pkg.contains("doujin") || pkg.contains("webtoon") || label.contains("manga") || label.contains("comics") || label.contains("doujin") -> "Manga / Comics"
                pkg.contains("game") || pkg.contains("clash") || pkg.contains("supercell") || pkg.contains("rovio") || pkg.contains("pubg") || pkg.contains("bgmi") || pkg.contains("angrybirds") || label.contains("game") || label.contains("gaming") -> "Gaming"
                pkg.contains("slack") || pkg.contains("notion") || pkg.contains("office") || pkg.contains("obsidian") || pkg.contains("document") || pkg.contains("docs") || label.contains("slack") || label.contains("notion") || label.contains("document") || label.contains("office") || label.contains("notes") || label.contains("keep") || label.contains("todo") -> "Productivity"
                pkg.contains("whatsapp") || pkg.contains("telegram") || pkg.contains("signal") || pkg.contains("email") || pkg.contains("gmail") || pkg.contains("messenger") || label.contains("whatsapp") || label.contains("telegram") || label.contains("signal") || label.contains("email") || label.contains("gmail") || label.contains("messenger") || label.contains("message") || label.contains("messages") || label.contains("chat") -> "Communication"
                pkg.contains("calculator") || pkg.contains("calendar") || pkg.contains("settings") || pkg.contains("clock") || pkg.contains("map") || label.contains("calculator") || label.contains("calendar") || label.contains("clock") || label.contains("maps") || label.contains("settings") -> "Utility Tools"
                pkg.contains("instagram") || pkg.contains("facebook") || pkg.contains("snapchat") || pkg.contains("twitter") || pkg.contains("threads") || pkg.contains("tiktok") -> "Social Media"
                pkg.contains("youtube") || pkg.contains("netflix") || pkg.contains("spotify") || pkg.contains("disney") || pkg.contains("prime") || pkg.contains("music") -> "Entertainment"
                pkg.contains("bank") || pkg.contains("finance") || pkg.contains("binance") || pkg.contains("trader") || pkg.contains("wallet") -> "Finance"
                pkg.contains("study") || pkg.contains("edu") || pkg.contains("duolingo") || pkg.contains("udemy") || pkg.contains("coursera") || pkg.contains("khan") -> "Education"
                else -> "Other"
            }

            val isAllowedCategory = category in listOf("Productivity", "Communication", "Utility Tools", "AI Tools", "Finance")

            // Restrict if category is Social Media, Gaming, Entertainment, Adult, Manga, Browser OR label or pkg contains addictive/addiction keywords (excl. Allowed categories)
            val restrictKeywords = listOf(
                "game", "poker", "casino", "bet", "slot", "chat", "play", "video", 
                "arcade", "puzzle", "match", "insta", "tiktok", "clash", "royal", 
                "movie", "live", "tv", "stream", "gamble", "coin",
                "porn", "xxx", "hentai", "adult", "nhentai", "doujin", "manhwa", "erotica"
            )
            val isRestrictedLabel = !isAllowedCategory && restrictKeywords.any { label.contains(it) || pkg.contains(it) }
            val isRestrictedCategory = category in listOf("Social Media", "Gaming", "Entertainment", "Adult Content", "Manga / Comics", "Browser")
            val isRestricted = !isAllowedCategory && (isRestrictedLabel || isRestrictedCategory)

            AppClassification(
                packageName = app.first,
                appName = app.second,
                category = category,
                confidence = 0.85,
                timestamp = System.currentTimeMillis(),
                isRestricted = isRestricted
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        job.cancel()
    }
}
