package com.gomoku.client.presentation.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gomoku.client.R
import com.gomoku.client.data.model.ConsentVersions
import com.gomoku.client.data.preferences.ConsentPreferencesManager
import com.gomoku.client.util.ConsentConfigLoader
import com.gomoku.client.util.DeviceUtils
import kotlinx.coroutines.launch

/**
 * 隐私同意屏幕 - 首次启动时显示
 * 要求用户明确同意隐私政策、用户须知和权限说明
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyConsentScreen(
    onConsentGranted: () -> Unit,
    onConsentDenied: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    // 加载版本配置
    var consentVersions by remember { mutableStateOf<ConsentVersions?>(null) }
    
    LaunchedEffect(Unit) {
        consentVersions = ConsentConfigLoader.loadVersions(context)
    }
    
    // 复选框状态 - 默认全部为 false
    var privacyChecked by remember { mutableStateOf(false) }
    var termsChecked by remember { mutableStateOf(false) }
    var permissionsChecked by remember { mutableStateOf(false) }
    
    // 展开状态
    var privacyExpanded by remember { mutableStateOf(false) }
    var termsExpanded by remember { mutableStateOf(false) }
    var permissionsExpanded by remember { mutableStateOf(false) }
    
    // 按钮启用状态
    val canConsent = privacyChecked && termsChecked && permissionsChecked
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        text = stringResource(R.string.consent_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 说明文字
            Text(
                text = stringResource(R.string.consent_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // 隐私政策
            consentVersions?.let { versions ->
                ConsentCheckItem(
                    title = stringResource(R.string.consent_privacy_title),
                    version = versions.privacy_policy_version,
                    effectiveDate = versions.effective_date,
                    isChecked = privacyChecked,
                    isExpanded = privacyExpanded,
                    content = stringResource(R.string.privacy_policy_content),
                    onCheckedChange = { privacyChecked = it },
                    onExpandChange = { privacyExpanded = it }
                )
                
                // 用户须知
                ConsentCheckItem(
                    title = stringResource(R.string.consent_terms_title),
                    version = versions.terms_of_service_version,
                    effectiveDate = versions.effective_date,
                    isChecked = termsChecked,
                    isExpanded = termsExpanded,
                    content = stringResource(R.string.terms_of_service_content),
                    onCheckedChange = { termsChecked = it },
                    onExpandChange = { termsExpanded = it }
                )
                
                // 权限说明
                ConsentCheckItem(
                    title = stringResource(R.string.consent_permissions_title),
                    version = versions.permissions_version,
                    effectiveDate = versions.effective_date,
                    isChecked = permissionsChecked,
                    isExpanded = permissionsExpanded,
                    content = stringResource(R.string.permissions_content),
                    onCheckedChange = { permissionsChecked = it },
                    onExpandChange = { permissionsExpanded = it }
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 按钮区域
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 不同意按钮
                OutlinedButton(
                    onClick = onConsentDenied,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.consent_decline))
                }
                
                // 同意按钮
                Button(
                    onClick = {
                        // 保存同意记录
                        scope.launch {
                            consentVersions?.let { versions ->
                                val consentManager = ConsentPreferencesManager(context)
                                val record = com.gomoku.client.data.model.ConsentRecord(
                                    timestamp = System.currentTimeMillis(),
                                    deviceId = DeviceUtils.getDeviceId(context),
                                    privacyPolicyVersion = versions.privacy_policy_version,
                                    termsOfServiceVersion = versions.terms_of_service_version,
                                    permissionsVersion = versions.permissions_version,
                                    privacyPolicyAgreed = privacyChecked,
                                    termsOfServiceAgreed = termsChecked,
                                    permissionsAgreed = permissionsChecked,
                                    appVersion = DeviceUtils.getAppVersion(context),
                                    osVersion = DeviceUtils.getOsVersion(),
                                    sdkVersion = DeviceUtils.getSdkVersion()
                                )
                                consentManager.saveConsentRecord(record)
                                consentManager.saveVersions(versions)
                            }
                            onConsentGranted()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = canConsent,
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text(stringResource(R.string.consent_accept))
                }
            }
            
            // 如果按钮禁用，显示提示
            AnimatedVisibility(
                visible = !canConsent,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Text(
                    text = stringResource(R.string.consent_required_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * 同意检查项组件
 */
@Composable
private fun ConsentCheckItem(
    title: String,
    version: String,
    effectiveDate: String,
    isChecked: Boolean,
    isExpanded: Boolean,
    content: String,
    onCheckedChange: (Boolean) -> Unit,
    onExpandChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isChecked) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onExpandChange(!isExpanded) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = onCheckedChange
                )
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = stringResource(R.string.consent_version_and_date, version, effectiveDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) stringResource(R.string.consent_collapse) else stringResource(R.string.consent_expand),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            // 展开内容
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .heightIn(max = 200.dp)
                )
            }
        }
    }
}
