package com.example.data

import android.content.Context
import androidx.room.Room
import com.example.model.BookmarkEntity
import com.example.model.BrowserSettingsEntity
import com.example.model.BrowsingHistoryEntity
import com.example.model.ContainerProfile
import com.example.model.DomainShieldRuleEntity
import com.example.model.HardwareClade
import com.example.model.MobileDevicePreset
import com.example.model.ScopeRuleEntity
import com.example.model.SiteApiPermissionEntity
import com.example.model.SiteDeceptionOverrideEntity
import com.example.model.SiteTrafficShapingOverrideEntity
import com.example.model.TelecomCarrierPreset
import com.example.model.UserAgentPreset
import com.example.model.UserscriptEntity
import com.example.model.WebRtcPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChameleonRepository(private val dao: ChameleonDao) {

    val profiles: Flow<List<ContainerProfile>> = dao.observeProfiles()
    val bookmarks: Flow<List<BookmarkEntity>> = dao.observeBookmarks()
    val userscripts: Flow<List<UserscriptEntity>> = dao.observeUserscripts()
    val scopeRules: Flow<List<ScopeRuleEntity>> = dao.observeScopeRules()
    val domainShieldRules: Flow<List<DomainShieldRuleEntity>> = dao.observeDomainShieldRules()
    val siteDeceptionOverrides: Flow<List<SiteDeceptionOverrideEntity>> = dao.observeSiteDeceptionOverrides()
    val siteApiPermissions: Flow<List<SiteApiPermissionEntity>> = dao.observeSiteApiPermissions()
    val siteTrafficShapingOverrides: Flow<List<SiteTrafficShapingOverrideEntity>> = dao.observeSiteTrafficShapingOverrides()
    val browserSettings: Flow<BrowserSettingsEntity> = dao.observeBrowserSettings().map { it ?: BrowserSettingsEntity() }
    val browsingHistory: Flow<List<BrowsingHistoryEntity>> = dao.observeBrowsingHistory()

    suspend fun ensureSeeded() {
        if (dao.countProfiles() == 0) {
            val defaults = listOf(
                ContainerProfile(
                    id = "prof_stealth_mobile",
                    name = "Stealth Mobile",
                    contextId = "ctx_stealth_01",
                    badgeColorHex = 0xFF10B981,
                    canvasNoiseSeed = 71429,
                    audioNoiseSeed = 39201,
                    webrtcPolicyName = WebRtcPolicy.PROXY_ONLY.name,
                    sensorShieldEnabled = true,
                    fingerprinterTripwireEnabled = true
                ).withMobileDevicePreset(MobileDevicePreset.SAMSUNG_S26_ULTRA, rotateFingerprint = false)
                    .withTelecomCarrierPreset(TelecomCarrierPreset.US_TMOBILE, rotateFingerprint = false),
                ContainerProfile(
                    id = "prof_linux_qa",
                    name = "Linux Desktop QA",
                    contextId = "ctx_linux_02",
                    badgeColorHex = 0xFF06B6D4,
                    canvasNoiseSeed = 19284,
                    audioNoiseSeed = 88412,
                    webrtcPolicyName = WebRtcPolicy.PROXY_ONLY.name
                ).withHardwareClade(HardwareClade.DESKTOP_AMD_LINUX),
                ContainerProfile(
                    id = "prof_audit_zero",
                    name = "Audit Sandbox",
                    contextId = "ctx_audit_03",
                    badgeColorHex = 0xFFF59E0B,
                    canvasNoiseSeed = 55019,
                    audioNoiseSeed = 66402,
                    webrtcPolicyName = WebRtcPolicy.DISABLED.name,
                    sensorShieldEnabled = true,
                    fingerprinterTripwireEnabled = true
                ).withMobileDevicePreset(MobileDevicePreset.PIXEL_10_PRO_XL, rotateFingerprint = false)
                    .withTelecomCarrierPreset(TelecomCarrierPreset.CA_ROGERS, rotateFingerprint = false)
            )
            defaults.forEach { dao.upsertProfile(it) }
        }

        if (dao.countBookmarks() == 0) {
            listOf(
                BookmarkEntity(
                    title = "Mirakest Interactive Test Lab",
                    url = TEST_LAB_ASSET_URL,
                    category = "Built-In Lab"
                ),
                BookmarkEntity(
                    title = "HTTPBin Request & Header Echo",
                    url = "https://httpbin.org/anything",
                    category = "Pentest & API"
                ),
                BookmarkEntity(
                    title = "WebRTC getUserMedia Sample",
                    url = "https://webrtc.github.io/samples/src/content/getusermedia/gum/",
                    category = "Chamera QA"
                ),
                BookmarkEntity(
                    title = "BrowserLeaks Canvas Fingerprint",
                    url = "https://browserleaks.com/canvas",
                    category = "Antidetect"
                ),
                BookmarkEntity(
                    title = "Example.com Baseline Sandbox",
                    url = "https://example.com",
                    category = "Dev & QA"
                )
            ).forEach { dao.insertBookmark(it) }
        }

        if (dao.countUserscripts() == 0) {
            listOf(
                UserscriptEntity(
                    name = "Outline Flex & Grid Containers",
                    description = "Draws translucent cyan/emerald debug borders around flex & grid layouts",
                    code = """
                        document.querySelectorAll('*').forEach(el => {
                          const d = getComputedStyle(el).display;
                          if (d.includes('flex')) el.style.outline = '1px dashed #10B981';
                          if (d.includes('grid')) el.style.outline = '1px solid #06B6D4';
                        });
                        console.info('[Userscript] Highlighted flex & grid containers');
                    """.trimIndent(),
                    runAtDocumentStart = false,
                    enabled = false
                ),
                UserscriptEntity(
                    name = "Audit Forms & Hidden Inputs",
                    description = "Reveals hidden <input type='hidden'> fields and logs form targets",
                    code = """
                        const hidden = document.querySelectorAll('input[type="hidden"]');
                        hidden.forEach(i => {
                          i.type = 'text';
                          i.style.border = '2px solid #F59E0B';
                        });
                        console.log('[Userscript] Revealed ' + hidden.length + ' hidden inputs');
                    """.trimIndent(),
                    runAtDocumentStart = false,
                    enabled = false
                ),
                UserscriptEntity(
                    name = "Log Global Window Non-Standard Keys",
                    description = "Enumerates custom globals attached to window",
                    code = """
                        const iframe = document.createElement('iframe');
                        iframe.style.display = 'none';
                        document.documentElement.appendChild(iframe);
                        const base = new Set(Object.getOwnPropertyNames(iframe.contentWindow));
                        iframe.remove();
                        const custom = Object.getOwnPropertyNames(window).filter(k => !base.has(k));
                        console.log('[Userscript] Custom globals (' + custom.length + '):', custom.slice(0, 40));
                    """.trimIndent(),
                    runAtDocumentStart = false,
                    enabled = false
                )
            ).forEach { dao.upsertUserscript(it) }
        }

        if (dao.countScopeRules() == 0) {
            listOf(
                ScopeRuleEntity(hostPattern = "127.0.0.1", notes = "Localhost Loopback Lab"),
                ScopeRuleEntity(hostPattern = "localhost", notes = "Local Dev Server"),
                ScopeRuleEntity(hostPattern = "httpbin.org", notes = "HTTP Echo Sandbox"),
                ScopeRuleEntity(hostPattern = "example.com", notes = "IANA Test Domain")
            ).forEach { dao.insertScopeRule(it) }
        }
    }

    suspend fun saveProfile(profile: ContainerProfile) = dao.upsertProfile(profile)
    suspend fun deleteProfile(id: String) = dao.deleteProfile(id)

    suspend fun addBookmark(title: String, url: String, category: String = "Saved") {
        dao.insertBookmark(BookmarkEntity(title = title, url = url, category = category))
    }

    suspend fun removeBookmark(id: Int) = dao.deleteBookmark(id)

    suspend fun saveUserscript(script: UserscriptEntity) = dao.upsertUserscript(script)
    suspend fun deleteUserscript(id: Int) = dao.deleteUserscript(id)

    suspend fun addScopeRule(hostPattern: String, notes: String) {
        dao.insertScopeRule(ScopeRuleEntity(hostPattern = hostPattern.trim().lowercase(), notes = notes))
    }

    suspend fun removeScopeRule(id: Int) = dao.deleteScopeRule(id)

    suspend fun saveDomainShieldRule(rule: DomainShieldRuleEntity) = dao.insertDomainShieldRule(rule)

    suspend fun removeDomainShieldRule(id: Int) = dao.deleteDomainShieldRule(id)

    suspend fun saveSiteDeceptionOverride(rule: SiteDeceptionOverrideEntity) {
        dao.deleteSiteDeceptionOverrideByDomain(rule.domainPattern)
        dao.upsertSiteDeceptionOverride(rule)
    }

    suspend fun removeSiteDeceptionOverride(id: Int) = dao.deleteSiteDeceptionOverride(id)

    suspend fun saveSiteApiPermission(rule: SiteApiPermissionEntity) {
        dao.deleteSiteApiPermissionByKey(rule.domain, rule.capabilityName)
        dao.upsertSiteApiPermission(rule)
    }

    suspend fun removeSiteApiPermission(id: Int) = dao.deleteSiteApiPermission(id)

    suspend fun clearSiteApiPermissionsForDomain(domain: String) = dao.clearSiteApiPermissionsForDomain(domain)

    suspend fun saveSiteTrafficShapingOverride(rule: SiteTrafficShapingOverrideEntity) {
        dao.deleteSiteTrafficShapingOverrideByDomain(rule.domainPattern)
        dao.upsertSiteTrafficShapingOverride(rule)
    }

    suspend fun removeSiteTrafficShapingOverride(id: Int) = dao.deleteSiteTrafficShapingOverride(id)

    suspend fun saveBrowserSettings(settings: BrowserSettingsEntity) = dao.upsertBrowserSettings(settings.copy(id = 1))

    suspend fun recordHistoryVisit(profileId: String, title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:")) return
        dao.insertHistoryEntry(
            BrowsingHistoryEntity(
                profileId = profileId,
                title = title.ifBlank { url },
                url = url,
                isCookieBotSeeded = false
            )
        )
    }

    suspend fun insertHistoryEntries(entries: List<BrowsingHistoryEntity>) {
        if (entries.isNotEmpty()) dao.insertHistoryEntries(entries)
    }

    suspend fun removeHistoryEntry(id: Int) = dao.deleteHistoryEntry(id)

    suspend fun clearAllHistory() = dao.clearAllHistory()

    suspend fun clearHistoryForProfile(profileId: String) = dao.clearHistoryForProfile(profileId)

    companion object {
        const val TEST_LAB_ASSET_URL = "http://127.0.0.1:%d/testlab"

        @Volatile
        private var INSTANCE: ChameleonRepository? = null

        fun getInstance(context: Context): ChameleonRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val db = Room.databaseBuilder(
                        context.applicationContext,
                        ChameleonDatabase::class.java,
                        "chameleon_browser.db"
                    ).fallbackToDestructiveMigration(true).build()
                    ChameleonRepository(db.dao()).also { INSTANCE = it }
                }
            }
        }
    }
}
