package com.gomoku.client.data.model

import kotlinx.serialization.Serializable

/**
 * 同意记录 - 用户同意时的完整记录
 */
@Serializable
data class ConsentRecord(
    /** 同意时间戳 (毫秒) */
    val timestamp: Long,
    
    /** 设备标识 (Android ID) */
    val deviceId: String,
    
    /** 隐私政策版本 */
    val privacyPolicyVersion: String,
    
    /** 用户须知版本 */
    val termsOfServiceVersion: String,
    
    /** 权限说明版本 */
    val permissionsVersion: String,
    
    /** 是否同意隐私政策 */
    val privacyPolicyAgreed: Boolean,
    
    /** 是否同意用户须知 */
    val termsOfServiceAgreed: Boolean,
    
    /** 是否同意权限说明 */
    val permissionsAgreed: Boolean,
    
    /** 应用版本 */
    val appVersion: String,
    
    /** 操作系统版本 */
    val osVersion: String,
    
    /** SDK 版本 */
    val sdkVersion: Int
)
