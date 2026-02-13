package com.gomoku.client.ads

import androidx.compose.runtime.compositionLocalOf

/**
 * CompositionLocal for advertising hidden state.
 * This allows BannerAdView to access the hidden state without direct coupling.
 */
val LocalAdsHidden = compositionLocalOf { false }
