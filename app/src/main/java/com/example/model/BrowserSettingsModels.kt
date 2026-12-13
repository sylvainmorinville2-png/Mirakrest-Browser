package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.net.URLEncoder

/**
 * Search engine presets for the Mirakest omnibox (Google is the default).
 */
enum class SearchEnginePreset(
    val label: String,
    val hostLabel: String,
    val searchUrlTemplate: String,
    val homepageUrl: String
) {
    GOOGLE(
        label = "Google",
        hostLabel = "google.com",
        searchUrlTemplate = "https://www.google.com/search?q=%s",
        homepageUrl = "https://www.google.com"
    ),
    BING(
        label = "Bing",
        hostLabel = "bing.com",
        searchUrlTemplate = "https://www.bing.com/search?q=%s",
        homepageUrl = "https://www.bing.com"
    ),
    BRAVE(
        label = "Brave Search",
        hostLabel = "search.brave.com",
        searchUrlTemplate = "https://search.brave.com/search?q=%s",
        homepageUrl = "https://search.brave.com"
    ),
    YANDEX(
        label = "Yandex",
        hostLabel = "yandex.com",
        searchUrlTemplate = "https://yandex.com/search/?text=%s",
        homepageUrl = "https://yandex.com"
    ),
    DUCKDUCKGO(
        label = "DuckDuckGo",
        hostLabel = "duckduckgo.com",
        searchUrlTemplate = "https://duckduckgo.com/?q=%s",
        homepageUrl = "https://duckduckgo.com"
    ),
    MOJEEK(
        label = "Mojeek",
        hostLabel = "mojeek.com",
        searchUrlTemplate = "https://www.mojeek.com/search?q=%s",
        homepageUrl = "https://www.mojeek.com"
    ),
    QWANT(
        label = "Qwant",
        hostLabel = "qwant.com",
        searchUrlTemplate = "https://www.qwant.com/?q=%s",
        homepageUrl = "https://www.qwant.com"
    ),
    SEZNAM(
        label = "Seznam",
        hostLabel = "search.seznam.cz",
        searchUrlTemplate = "https://search.seznam.cz/?q=%s",
        homepageUrl = "https://www.seznam.cz"
    ),
    NAVER(
        label = "Naver",
        hostLabel = "search.naver.com",
        searchUrlTemplate = "https://search.naver.com/search.naver?query=%s",
        homepageUrl = "https://www.naver.com"
    ),
    GIGABLAST(
        label = "Gigablast",
        hostLabel = "gigablast.org",
        searchUrlTemplate = "https://gigablast.org/search?q=%s",
        homepageUrl = "https://gigablast.org"
    ),
    BAIDU(
        label = "Baidu",
        hostLabel = "baidu.com",
        searchUrlTemplate = "https://www.baidu.com/s?wd=%s",
        homepageUrl = "https://www.baidu.com"
    ),
    AOL(
        label = "AOL",
        hostLabel = "search.aol.com",
        searchUrlTemplate = "https://search.aol.com/aol/search?q=%s",
        homepageUrl = "https://search.aol.com"
    );

    fun buildSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return searchUrlTemplate.replace("%s", encoded)
    }
}

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System Default")
}

enum class ToolbarPlacement(val label: String) {
    TOP("Top"),
    BOTTOM("Bottom")
}

enum class TrackingProtectionLevel(val label: String, val summary: String) {
    STANDARD("Standard", "Blocks social trackers, cross-site cookies, cryptominers & fingerprinters"),
    STRICT("Strict", "Strict cross-site tracker, script, and cryptominer blocking across all tabs"),
    CUSTOM("Custom", "Follows per-container Antidetect & Per-Domain Shield overrides")
}

enum class CookiePolicyMode(val label: String) {
    TOTAL_COOKIE_PROTECTION("Total Cookie Protection (Partitioned)"),
    BLOCK_THIRD_PARTY("Block Third-Party Cookies"),
    ALLOW_ALL("Allow All Cookies")
}

enum class AutoplayPolicy(val label: String) {
    BLOCK_AUDIO_VIDEO("Block Audio & Video"),
    BLOCK_AUDIO_ONLY("Block Audio Only"),
    ALLOW_ALL("Allow Audio & Video")
}

enum class SitePermissionDefault(val label: String) {
    ASK("Ask"),
    BLOCK("Block"),
    ALLOW("Allow")
}

enum class StartupMode(val label: String) {
    NEW_TAB_DASHBOARD("Mirakest Dashboard"),
    RESTORE_LAST_SESSION("Continue Where You Left Off"),
    CUSTOM_HOMEPAGE("Open Custom Homepage")
}

/**
 * CookieBot session warm-up interest personas that populate realistic, coherent
 * browser history and aged first-party cookie footprints for the active container.
 */
enum class CookieBotPersona(
    val label: String,
    val summary: String,
    val seedVisits: List<Pair<String, String>>
) {
    GENERAL_CONSUMER(
        label = "Everyday Consumer",
        summary = "News, weather, reference, maps & general lifestyle browsing history",
        seedVisits = listOf(
            "Wikipedia, the free encyclopedia" to "https://en.wikipedia.org/wiki/Main_Page",
            "Reuters — Breaking International News" to "https://www.reuters.com/world/",
            "Weather Forecast & Radar" to "https://weather.com/",
            "IMDb: Ratings, Reviews & Where to Watch" to "https://www.imdb.com/",
            "Allrecipes — Everyday Dinner Ideas" to "https://www.allrecipes.com/",
            "BBC News — Home" to "https://www.bbc.com/news",
            "ESPN: Serving sports fans" to "https://www.espn.com/",
            "Reddit — Dive into anything" to "https://www.reddit.com/"
        )
    ),
    TECH_DEVELOPER(
        label = "Tech & Engineering",
        summary = "Developer docs, open-source repos, tech news & package registries",
        seedVisits = listOf(
            "GitHub — Where the world builds software" to "https://github.com/explore",
            "MDN Web Docs" to "https://developer.mozilla.org/en-US/",
            "Stack Overflow — Developer Q&A" to "https://stackoverflow.com/questions",
            "Hacker News" to "https://news.ycombinator.com/",
            "Ars Technica — Technology Lab" to "https://arstechnica.com/",
            "Android Developers Documentation" to "https://developer.android.com/",
            "npm Registry" to "https://www.npmjs.com/",
            "The Verge — Tech & Science" to "https://www.theverge.com/"
        )
    ),
    SHOPPING_TRAVEL(
        label = "Shopping & Travel",
        summary = "Retail storefronts, travel aggregators, reviews & local guides",
        seedVisits = listOf(
            "Amazon.com — Online Shopping" to "https://www.amazon.com/",
            "Best Buy — Electronics & Appliances" to "https://www.bestbuy.com/",
            "Target — Expect More. Pay Less." to "https://www.target.com/",
            "Booking.com — Hotels & Accommodations" to "https://www.booking.com/",
            "Tripadvisor — Reviews & Travel Guides" to "https://www.tripadvisor.com/",
            "Wirecutter — Product Reviews" to "https://www.nytimes.com/wirecutter/",
            "Expedia Travel — Flights & Hotels" to "https://www.expedia.com/",
            "Costco Wholesale" to "https://www.costco.com/"
        )
    ),
    NEWS_FINANCE(
        label = "News & Markets",
        summary = "Financial markets, economic news, policy & business briefings",
        seedVisits = listOf(
            "Yahoo Finance — Stock Market Live" to "https://finance.yahoo.com/",
            "Bloomberg — Business & Markets" to "https://www.bloomberg.com/",
            "MarketWatch — Stock Market News" to "https://www.marketwatch.com/",
            "CNBC — Business & Finance" to "https://www.cnbc.com/",
            "Associated Press News" to "https://apnews.com/",
            "Investopedia — Financial Education" to "https://www.investopedia.com/",
            "The Economist — World News" to "https://www.economist.com/",
            "Financial Times" to "https://www.ft.com/"
        )
    )
}

/**
 * Persisted global Mirakest Browser settings
 * (deliberately omitting Desktop Mode to protect mobile fingerprint privacy).
 */
@Entity(tableName = "browser_settings")
data class BrowserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    // Search (Google by default, plus Bing, Brave, Yandex, DuckDuckGo)
    val searchEngineName: String = SearchEnginePreset.GOOGLE.name,
    val searchSuggestionsEnabled: Boolean = true,
    // Appearance & Accessibility
    val themeModeName: String = AppThemeMode.DARK.name,
    val toolbarPlacementName: String = ToolbarPlacement.TOP.name,
    val textZoomPercent: Int = 100,
    val forceDarkWebContent: Boolean = false,
    // Privacy & Security
    val trackingProtectionLevelName: String = TrackingProtectionLevel.STRICT.name,
    val httpsOnlyMode: Boolean = true,
    val cookiePolicyName: String = CookiePolicyMode.TOTAL_COOKIE_PROTECTION.name,
    val sendDntHeader: Boolean = true,
    val sendGpcHeader: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val blockPopupsEnabled: Boolean = true,
    val deleteBrowsingDataOnQuit: Boolean = false,
    // Site Permissions & Content Controls
    val javascriptEnabled: Boolean = true,
    val autoplayPolicyName: String = AutoplayPolicy.BLOCK_AUDIO_ONLY.name,
    val cameraPermissionName: String = SitePermissionDefault.ASK.name,
    val microphonePermissionName: String = SitePermissionDefault.ASK.name,
    val locationPermissionName: String = SitePermissionDefault.ASK.name,
    val notificationsPermissionName: String = SitePermissionDefault.BLOCK.name,
    val openLinksInExternalApps: Boolean = false,
    val pullToRefreshEnabled: Boolean = true,
    // Autofill, Downloads & Startup
    val savePasswordsEnabled: Boolean = false,
    val autofillAddressesEnabled: Boolean = false,
    val askBeforeDownloading: Boolean = true,
    val downloadLocationLabel: String = "Internal Storage / Downloads",
    val startupModeName: String = StartupMode.NEW_TAB_DASHBOARD.name,
    val customHomepageUrl: String = "https://www.google.com",
    // Miraket Network — DNS-over-HTTPS & Public/Niche DNS Resolver Selection
    val dnsOverHttpsEnabled: Boolean = true,
    val selectedDnsResolverId: String = "cloudflare",
    val customNextDnsProfileId: String = ""
) {
    val searchEngine: SearchEnginePreset
        get() = runCatching { SearchEnginePreset.valueOf(searchEngineName) }.getOrDefault(SearchEnginePreset.GOOGLE)

    val themeMode: AppThemeMode
        get() = runCatching { AppThemeMode.valueOf(themeModeName) }.getOrDefault(AppThemeMode.DARK)

    val toolbarPlacement: ToolbarPlacement
        get() = runCatching { ToolbarPlacement.valueOf(toolbarPlacementName) }.getOrDefault(ToolbarPlacement.TOP)

    val trackingProtectionLevel: TrackingProtectionLevel
        get() = runCatching { TrackingProtectionLevel.valueOf(trackingProtectionLevelName) }.getOrDefault(TrackingProtectionLevel.STRICT)

    val cookiePolicy: CookiePolicyMode
        get() = runCatching { CookiePolicyMode.valueOf(cookiePolicyName) }.getOrDefault(CookiePolicyMode.TOTAL_COOKIE_PROTECTION)

    val autoplayPolicy: AutoplayPolicy
        get() = runCatching { AutoplayPolicy.valueOf(autoplayPolicyName) }.getOrDefault(AutoplayPolicy.BLOCK_AUDIO_ONLY)

    val cameraPermission: SitePermissionDefault
        get() = runCatching { SitePermissionDefault.valueOf(cameraPermissionName) }.getOrDefault(SitePermissionDefault.ASK)

    val microphonePermission: SitePermissionDefault
        get() = runCatching { SitePermissionDefault.valueOf(microphonePermissionName) }.getOrDefault(SitePermissionDefault.ASK)

    val locationPermission: SitePermissionDefault
        get() = runCatching { SitePermissionDefault.valueOf(locationPermissionName) }.getOrDefault(SitePermissionDefault.ASK)

    val notificationsPermission: SitePermissionDefault
        get() = runCatching { SitePermissionDefault.valueOf(notificationsPermissionName) }.getOrDefault(SitePermissionDefault.BLOCK)

    val startupMode: StartupMode
        get() = runCatching { StartupMode.valueOf(startupModeName) }.getOrDefault(StartupMode.NEW_TAB_DASHBOARD)

    val selectedDnsResolver: DnsResolverPreset
        get() = MiraketDnsCatalog.findById(selectedDnsResolverId)
}

@Entity(tableName = "browsing_history")
data class BrowsingHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val profileId: String,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis(),
    val isCookieBotSeeded: Boolean = false
)

/**
 * Generates realistic, time-staggered session browsing history & first-party warm-up footprints
 * when the user enables CookieBot in the Antidetect/Privacy submenu.
 */
object CookieBotEngine {
    fun buildSessionHistoryEntries(
        profile: ContainerProfile,
        persona: CookieBotPersona,
        nowMs: Long = System.currentTimeMillis()
    ): List<BrowsingHistoryEntity> {
        val maxLookbackHours = (profile.profileAgeDays.coerceIn(1, 30) * 12L).coerceAtLeast(24L)
        val stepHours = (maxLookbackHours / persona.seedVisits.size.coerceAtLeast(1)).coerceAtLeast(1L)
        return persona.seedVisits.mapIndexed { idx, (title, url) ->
            val offsetMs = ((idx + 1) * stepHours * 3_600_000L) + ((profile.canvasNoiseSeed % 37) * 60_000L)
            BrowsingHistoryEntity(
                profileId = profile.id,
                title = title,
                url = url,
                visitedAt = (nowMs - offsetMs).coerceAtLeast(0L),
                isCookieBotSeeded = true
            )
        }
    }
}
