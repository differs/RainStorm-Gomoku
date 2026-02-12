package com.gomoku.client.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.gomoku.client.data.model.ConsentRecord
import com.gomoku.client.data.model.ConsentVersions
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 同意偏好设置管理器
 * 用于保存和管理用户隐私同意记录
 */
class ConsentPreferencesManager(context: Context) {
    
    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME, 
        Context.MODE_PRIVATE
    )
    
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    
    /**
     * 保存同意记录
     */
    fun saveConsentRecord(record: ConsentRecord) {
        val jsonString = json.encodeToString(record)
        prefs.edit().putString(KEY_CONSENT_RECORD, jsonString).apply()
    }
    
    /**
     * 读取最新同意记录
     */
    fun getConsentRecord(): ConsentRecord? {
        val jsonString = prefs.getString(KEY_CONSENT_RECORD, null) ?: return null
        return try {
            json.decodeFromString<ConsentRecord>(jsonString)
        } catch (e: Exception) {
            null
        }
    }
    
    /**
     * 检查是否已同意所有条款
     */
    fun hasConsented(): Boolean {
        val record = getConsentRecord() ?: return false
        return record.privacyPolicyAgreed && 
               record.termsOfServiceAgreed && 
               record.permissionsAgreed
    }
    
    /**
     * 获取本地存储的版本信息
     */
    fun getStoredVersions(): ConsentVersions? {
        val privacyVersion = prefs.getString(KEY_PRIVACY_VERSION, null) ?: return null
        val termsVersion = prefs.getString(KEY_TERMS_VERSION, null) ?: return null
        val permissionsVersion = prefs.getString(KEY_PERMISSIONS_VERSION, null) ?: return null
        val effectiveDate = prefs.getString(KEY_EFFECTIVE_DATE, null) ?: return null
        val minAppVersion = prefs.getString(KEY_MIN_APP_VERSION, null) ?: return null
        
        return ConsentVersions(
            privacy_policy_version = privacyVersion,
            terms_of_service_version = termsVersion,
            permissions_version = permissionsVersion,
            effective_date = effectiveDate,
            min_app_version = minAppVersion
        )
    }
    
    /**
     * 保存版本信息
     */
    fun saveVersions(versions: ConsentVersions) {
        prefs.edit()
            .putString(KEY_PRIVACY_VERSION, versions.privacy_policy_version)
            .putString(KEY_TERMS_VERSION, versions.terms_of_service_version)
            .putString(KEY_PERMISSIONS_VERSION, versions.permissions_version)
            .putString(KEY_EFFECTIVE_DATE, versions.effective_date)
            .putString(KEY_MIN_APP_VERSION, versions.min_app_version)
            .apply()
    }
    
    /**
     * 清除同意记录 (用于重新同意)
     */
    fun clearConsent() {
        prefs.edit()
            .remove(KEY_CONSENT_RECORD)
            .remove(KEY_PRIVACY_VERSION)
            .remove(KEY_TERMS_VERSION)
            .remove(KEY_PERMISSIONS_VERSION)
            .remove(KEY_EFFECTIVE_DATE)
            .remove(KEY_MIN_APP_VERSION)
            .apply()
    }
    
    /**
     * 检查版本是否需要更新
     */
    fun needsReconsent(currentVersions: ConsentVersions): Boolean {
        val stored = getStoredVersions() ?: return true
        
        return stored.privacy_policy_version != currentVersions.privacy_policy_version ||
               stored.terms_of_service_version != currentVersions.terms_of_service_version ||
               stored.permissions_version != currentVersions.permissions_version
    }
    
    companion object {
        private const val PREFS_NAME = "consent_prefs"
        private const val KEY_CONSENT_RECORD = "consent_record"
        private const val KEY_PRIVACY_VERSION = "privacy_version"
        private const val KEY_TERMS_VERSION = "terms_version"
        private const val KEY_PERMISSIONS_VERSION = "permissions_version"
        private const val KEY_EFFECTIVE_DATE = "effective_date"
        private const val KEY_MIN_APP_VERSION = "min_app_version"
    }
}
