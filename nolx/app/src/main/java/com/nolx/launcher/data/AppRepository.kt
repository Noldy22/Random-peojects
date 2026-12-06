package com.nolx.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

data class AppEntry(
    /** Stable id: "package/class" plus "#serial" for work-profile apps. */
    val key: String,
    val packageName: String,
    val className: String,
    val user: UserHandle,
    val label: String,
    val category: String,
    val installTime: Long,
    val isWork: Boolean,
) {
    val component: ComponentName get() = ComponentName(packageName, className)
}

object Categories {
    val all = listOf(
        "social" to "Social & Chat",
        "media" to "Music & Video",
        "photo" to "Photos & Camera",
        "games" to "Games",
        "web" to "Internet",
        "work" to "Productivity",
        "finance" to "Money",
        "travel" to "Maps & Travel",
        "shop" to "Shopping",
        "news" to "News & Reading",
        "health" to "Health & Fitness",
        "tools" to "Tools",
        "system" to "System",
        "other" to "Other",
    )

    fun label(id: String) = all.firstOrNull { it.first == id }?.second ?: "Other"

    private val keywords = listOf(
        "social" to listOf("whatsapp", "telegram", "messag", "chat", "signal", "instagram", "facebook", "twitter", "snapchat",
            "tiktok", "musically", "discord", "reddit", "linkedin", "threads", "viber", "wechat", "messenger", "dialer",
            "contacts", "talk", ".mms", "sms", "pinterest", "bereal", "tinder", "bumble", "hinge"),
        "media" to listOf("music", "spotify", "youtube", "netflix", "video", "player", "podcast", "audible", "soundcloud",
            "deezer", "tidal", "primevideo", "disney", "hbo", "twitch", "shazam", "radio", "boomplay", "audiomack", "showmax", "vlc"),
        "photo" to listOf("camera", "photo", "gallery", "lens", "snapseed", "lightroom", "picsart", "capcut", "vsco", "canva"),
        "games" to listOf("game", "pubg", "freefire", "dts.freefire", "supercell", "king.", "roblox", "mojang", "minecraft",
            "epicgames", "ea.", "gameloft", "miniclip", "activision", "riotgames", "chess", "fifa", "efootball", "konami"),
        "web" to listOf("chrome", "browser", "firefox", "opera", "brave", "duckduckgo", "edge", ".gm", "gmail", "mail",
            "outlook", "googlequicksearchbox", "vpn"),
        "work" to listOf("docs", "sheets", "slides", "drive", "office", "word", "excel", "powerpoint", "notion", "keep",
            "calendar", "todo", "task", "evernote", "zoom", "teams", "slack", "meet", "claude", "chatgpt", "openai",
            "gemini", "bard", "notes", "translate", "scanner", "pdf", "classroom", "duolingo"),
        "finance" to listOf("bank", "pay", "wallet", "money", "finance", "crypto", "binance", "mpesa", "paypal", "revolut",
            "wise", "cash", "invest", "trading", "stocks", "nmb", "crdb", "selcom", "tigo", "airtel"),
        "travel" to listOf("maps", "uber", "bolt", "lyft", "waze", "travel", "booking", "airbnb", "flight", "trip", "transit", "indrive"),
        "shop" to listOf("shop", "amazon", "ebay", "aliexpress", "jumia", "temu", "shein", "store", "market", "glovo", "food", "deliver"),
        "news" to listOf("news", "kindle", "books", "reader", "medium", "bbc", "cnn", "magazine", "wattpad", "quora"),
        "health" to listOf("health", "fit", "strava", "workout", "sleep", "step", "nike", "calm", "headspace", "meditat", "period"),
        "system" to listOf("settings", "android.vending", "packageinstaller", "systemui", "wellbeing", "deviceinfo", "pixel",
            "google.android.apps.tips", "safetyhub", "security", "launcher"),
        "tools" to listOf("calculator", "clock", "deskclock", "files", "documentsui", "recorder", "flashlight", "weather",
            "authenticator", "password", "backup", "compass", "qr", "keyboard", "inputmethod", "terminal", "termux"),
    )

    fun guess(packageName: String, label: String, appInfo: ApplicationInfo?): String {
        val p = packageName.lowercase(Locale.ROOT)
        val l = label.lowercase(Locale.ROOT)
        // Name-based guesses first: Android's own category field is often missing or vague.
        for ((cat, words) in keywords) {
            if (words.any { p.contains(it) || l.contains(it) }) return cat
        }
        return when (appInfo?.category) {
            ApplicationInfo.CATEGORY_GAME -> "games"
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> "media"
            ApplicationInfo.CATEGORY_IMAGE -> "photo"
            ApplicationInfo.CATEGORY_SOCIAL -> "social"
            ApplicationInfo.CATEGORY_NEWS -> "news"
            ApplicationInfo.CATEGORY_MAPS -> "travel"
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> "work"
            ApplicationInfo.CATEGORY_ACCESSIBILITY -> "tools"
            else -> if (appInfo != null && appInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0) "system" else "other"
        }
    }
}

class AppRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private var reloadJob: Job? = null
    private val myUser = Process.myUserHandle()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) = scheduleReload()
        override fun onPackageAdded(packageName: String?, user: UserHandle?) = scheduleReload()
        override fun onPackageChanged(packageName: String?, user: UserHandle?) = scheduleReload(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = scheduleReload()
        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = scheduleReload()
        override fun onPackagesSuspended(packageNames: Array<out String>?, user: UserHandle?) = scheduleReload()
        override fun onPackagesUnsuspended(packageNames: Array<out String>?, user: UserHandle?) = scheduleReload()
    }

    /** Called when apps change, so icon caches can drop stale icons. */
    var onPackageChanged: ((String?) -> Unit)? = null

    init {
        try {
            launcherApps?.registerCallback(callback, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {
        }
        scheduleReload(delayMs = 0)
    }

    fun scheduleReload(packageName: String? = null, delayMs: Long = 400) {
        onPackageChanged?.invoke(packageName)
        reloadJob?.cancel()
        reloadJob = scope.launch {
            delay(delayMs)
            reload()
        }
    }

    private fun reload() {
        if (testMode) return
        val la = launcherApps ?: return
        val collator = Collator.getInstance()
        val result = ArrayList<AppEntry>()
        val profiles = try { userManager?.userProfiles ?: listOf(myUser) } catch (_: Exception) { listOf(myUser) }
        for (user in profiles) {
            val quiet = try { user != myUser && userManager?.isQuietModeEnabled(user) == true } catch (_: Exception) { false }
            if (quiet) continue
            val list: List<LauncherActivityInfo> = try { la.getActivityList(null, user) } catch (_: Exception) { emptyList() }
            val serial = try { userManager?.getSerialNumberForUser(user) ?: 0L } catch (_: Exception) { 0L }
            val isWork = user != myUser
            for (info in list) {
                try {
                    val pkg = info.componentName.packageName
                    if (pkg == context.packageName && isWork) continue
                    val label = info.label?.toString()?.trim().orEmpty().ifEmpty { pkg }
                    val key = info.componentName.flattenToShortString() + if (isWork) "#$serial" else ""
                    result += AppEntry(
                        key = key,
                        packageName = pkg,
                        className = info.componentName.className,
                        user = user,
                        label = label,
                        category = Categories.guess(pkg, label, info.applicationInfo),
                        installTime = info.firstInstallTime,
                        isWork = isWork,
                    )
                } catch (_: Exception) {
                }
            }
        }
        result.sortWith { a, b -> collator.compare(a.label, b.label) }
        _apps.value = result.distinctBy { it.key }
        _loaded.value = true
    }

    fun find(key: String): AppEntry? = _apps.value.firstOrNull { it.key == key }

    /** Used by automated tests, which run without real installed apps. */
    @Volatile
    private var testMode = false

    fun injectForTest(list: List<AppEntry>) {
        testMode = true
        reloadJob?.cancel()
        _apps.value = list
        _loaded.value = true
    }
}
