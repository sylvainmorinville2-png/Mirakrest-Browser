package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import com.example.model.BookmarkEntity
import com.example.model.BrowserSettingsEntity
import com.example.model.BrowsingHistoryEntity
import com.example.model.ContainerProfile
import com.example.model.DomainShieldRuleEntity
import com.example.model.ScopeRuleEntity
import com.example.model.SiteApiPermissionEntity
import com.example.model.SiteDeceptionOverrideEntity
import com.example.model.SiteTrafficShapingOverrideEntity
import com.example.model.UserscriptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChameleonDao {
    @Query("SELECT * FROM container_profiles ORDER BY name ASC")
    fun observeProfiles(): Flow<List<ContainerProfile>>

    @Query("SELECT COUNT(*) FROM container_profiles")
    suspend fun countProfiles(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ContainerProfile)

    @Query("DELETE FROM container_profiles WHERE id = :id")
    suspend fun deleteProfile(id: String)

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT COUNT(*) FROM bookmarks")
    suspend fun countBookmarks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Int)

    @Query("SELECT * FROM userscripts ORDER BY id ASC")
    fun observeUserscripts(): Flow<List<UserscriptEntity>>

    @Query("SELECT COUNT(*) FROM userscripts")
    suspend fun countUserscripts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserscript(script: UserscriptEntity)

    @Update
    suspend fun updateUserscript(script: UserscriptEntity)

    @Query("DELETE FROM userscripts WHERE id = :id")
    suspend fun deleteUserscript(id: Int)

    @Query("SELECT * FROM scope_rules ORDER BY id ASC")
    fun observeScopeRules(): Flow<List<ScopeRuleEntity>>

    @Query("SELECT COUNT(*) FROM scope_rules")
    suspend fun countScopeRules(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScopeRule(rule: ScopeRuleEntity)

    @Query("DELETE FROM scope_rules WHERE id = :id")
    suspend fun deleteScopeRule(id: Int)

    @Query("SELECT * FROM domain_shield_rules ORDER BY id ASC")
    fun observeDomainShieldRules(): Flow<List<DomainShieldRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDomainShieldRule(rule: DomainShieldRuleEntity)

    @Query("DELETE FROM domain_shield_rules WHERE id = :id")
    suspend fun deleteDomainShieldRule(id: Int)

    @Query("SELECT * FROM site_deception_overrides ORDER BY createdAt DESC")
    fun observeSiteDeceptionOverrides(): Flow<List<SiteDeceptionOverrideEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSiteDeceptionOverride(rule: SiteDeceptionOverrideEntity)

    @Query("DELETE FROM site_deception_overrides WHERE id = :id")
    suspend fun deleteSiteDeceptionOverride(id: Int)

    @Query("DELETE FROM site_deception_overrides WHERE domainPattern = :domainPattern")
    suspend fun deleteSiteDeceptionOverrideByDomain(domainPattern: String)

    @Query("SELECT * FROM site_api_permissions ORDER BY updatedAt DESC")
    fun observeSiteApiPermissions(): Flow<List<SiteApiPermissionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSiteApiPermission(rule: SiteApiPermissionEntity)

    @Query("DELETE FROM site_api_permissions WHERE domain = :domain AND capabilityName = :capabilityName")
    suspend fun deleteSiteApiPermissionByKey(domain: String, capabilityName: String)

    @Query("DELETE FROM site_api_permissions WHERE id = :id")
    suspend fun deleteSiteApiPermission(id: Int)

    @Query("DELETE FROM site_api_permissions WHERE domain = :domain")
    suspend fun clearSiteApiPermissionsForDomain(domain: String)

    @Query("SELECT * FROM site_shaping_overrides ORDER BY createdAt DESC")
    fun observeSiteTrafficShapingOverrides(): Flow<List<SiteTrafficShapingOverrideEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSiteTrafficShapingOverride(rule: SiteTrafficShapingOverrideEntity)

    @Query("DELETE FROM site_shaping_overrides WHERE domainPattern = :domainPattern")
    suspend fun deleteSiteTrafficShapingOverrideByDomain(domainPattern: String)

    @Query("DELETE FROM site_shaping_overrides WHERE id = :id")
    suspend fun deleteSiteTrafficShapingOverride(id: Int)

    @Query("SELECT * FROM browser_settings WHERE id = 1")
    fun observeBrowserSettings(): Flow<BrowserSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBrowserSettings(settings: BrowserSettingsEntity)

    @Query("SELECT * FROM browsing_history ORDER BY visitedAt DESC LIMIT 200")
    fun observeBrowsingHistory(): Flow<List<BrowsingHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryEntry(entry: BrowsingHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryEntries(entries: List<BrowsingHistoryEntity>)

    @Query("DELETE FROM browsing_history WHERE id = :id")
    suspend fun deleteHistoryEntry(id: Int)

    @Query("DELETE FROM browsing_history")
    suspend fun clearAllHistory()

    @Query("DELETE FROM browsing_history WHERE profileId = :profileId")
    suspend fun clearHistoryForProfile(profileId: String)
}

@Database(
    entities = [
        ContainerProfile::class,
        BookmarkEntity::class,
        UserscriptEntity::class,
        ScopeRuleEntity::class,
        DomainShieldRuleEntity::class,
        SiteDeceptionOverrideEntity::class,
        SiteApiPermissionEntity::class,
        SiteTrafficShapingOverrideEntity::class,
        BrowserSettingsEntity::class,
        BrowsingHistoryEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class ChameleonDatabase : RoomDatabase() {
    abstract fun dao(): ChameleonDao
}
