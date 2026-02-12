package com.gomoku.client.data.model

import kotlinx.serialization.Serializable

/**
 * 同意配置版本 - 从 assets/consent_config.json 加载
 */
@Serializable
data class ConsentVersions(
    /** 隐私政策版本 */
    val privacy_policy_version: String,
    
    /** 用户须知版本 */
    val terms_of_service_version: String,
    
    /** 权限说明版本 */
    val permissions_version: String,
    
    /** 生效日期 */
    val effective_date: String,
    
    /** 最低要求应用版本 */
    val min_app_version: String
) {
    companion object {
        fun default() = ConsentVersions(
            privacy_policy_version = "1.0.0",
            terms_of_service_version = "1.0.0",
            permissions_version = "1.0.0",
            effective_date = "2026-01-01",
            min_app_version = "1.0.0"
        )
    }
}
