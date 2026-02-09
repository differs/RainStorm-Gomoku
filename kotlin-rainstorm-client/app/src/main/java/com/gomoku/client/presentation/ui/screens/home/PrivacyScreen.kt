package com.gomoku.client.presentation.ui.screens.home

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gomoku.client.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.terms_and_privacy)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(16.dp)
        ) {
            // User Terms Section
            item {
                SectionHeader(stringResource(R.string.user_terms))
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.terms_intro),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                TermsSection(
                    title = stringResource(R.string.terms_acceptance),
                    content = stringResource(R.string.terms_acceptance_content)
                )
            }

            item {
                TermsSection(
                    title = stringResource(R.string.terms_account),
                    content = stringResource(R.string.terms_account_content)
                )
            }

            item {
                TermsSection(
                    title = stringResource(R.string.terms_gameplay),
                    content = stringResource(R.string.terms_gameplay_content)
                )
            }

            item {
                TermsSection(
                    title = stringResource(R.string.terms_disclaimer),
                    content = stringResource(R.string.terms_disclaimer_content)
                )
            }

            item {
                SectionHeader(stringResource(R.string.permissions_explanation))
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.permissions_intro),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                PermissionSection(
                    icon = "🌐",
                    permission = "INTERNET",
                    purpose = stringResource(R.string.permission_internet_purpose),
                    data = stringResource(R.string.permission_internet_data)
                )
            }

            item {
                PermissionSection(
                    icon = "📊",
                    permission = "ACCESS_NETWORK_STATE",
                    purpose = stringResource(R.string.permission_network_purpose),
                    data = stringResource(R.string.permission_network_data)
                )
            }

            item {
                SectionHeader(stringResource(R.string.privacy_policy_header))
            }

            item {
                PrivacySection(
                    title = stringResource(R.string.privacy_intro_title),
                    content = stringResource(R.string.privacy_intro_content)
                )
            }

            item {
                PrivacySection(
                    title = stringResource(R.string.privacy_data_title),
                    bullets = listOf(
                        stringResource(R.string.privacy_data_1),
                        stringResource(R.string.privacy_data_2),
                        stringResource(R.string.privacy_data_3),
                        stringResource(R.string.privacy_data_4)
                    )
                )
            }

            item {
                PrivacySection(
                    title = stringResource(R.string.privacy_crypto_title),
                    content = stringResource(R.string.privacy_crypto_content)
                )
            }

            item {
                PrivacySection(
                    title = stringResource(R.string.privacy_third_party_title),
                    content = stringResource(R.string.privacy_third_party_content)
                )
            }

            item {
                PrivacySection(
                    title = stringResource(R.string.privacy_contact_title),
                    content = stringResource(R.string.privacy_contact_content)
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun TermsSection(
    title: String,
    content: String
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun PermissionSection(
    icon: String,
    permission: String,
    purpose: String,
    data: String
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Text(
                    text = icon,
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "android.permission.$permission",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                text = stringResource(R.string.permission_purpose_label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = purpose,
                style = MaterialTheme.typography.bodyMedium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = stringResource(R.string.permission_data_label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = data,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun PrivacySection(
    title: String,
    content: String? = null,
    bullets: List<String>? = null
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (content != null) {
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (bullets != null) {
                bullets.forEach { bullet ->
                    Row(
                        modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
