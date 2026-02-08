package com.gomoku.client.presentation.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Design Tokens - Unified spacing, corner, and elevation system
 *
 * This centralizes all design tokens to ensure visual consistency across the app.
 * All screens and components should use these tokens instead of hardcoded values.
 */

object DesignTokens {

    // ============ Spacing System ============
    object Spacing {
        val xs: Dp = 4.dp    // Extra small - tight spacing between related items
        val sm: Dp = 8.dp    // Small - padding inside small components
        val md: Dp = 16.dp   // Medium - default padding, spacing between sections
        val lg: Dp = 24.dp   // Large - screen padding, spacing between major sections
        val xl: Dp = 32.dp   // Extra large - emphasis, breathing room
        val xxl: Dp = 48.dp  // Double extra large - hero sections, major spacing
        val xxxl: Dp = 64.dp // Triple extra large - maximum spacing
    }

    // ============ Corner Radius System ============
    object CornerRadius {
        val none: Dp = 0.dp          // No rounding - sharp edges
        val sm: Dp = 8.dp           // Small - buttons, small cards
        val md: Dp = 12.dp          // Medium - primary buttons
        val lg: Dp = 16.dp          // Large - cards, dialogs
        val xl: Dp = 20.dp          // Extra large - bottom sheets
        val xxl: Dp = 24.dp         // Double extra large - dialog corners
        val full: Dp = 999.dp       // Full - circle, pill shapes
    }

    // ============ RoundedCornerShape Helpers ============
    object Shapes {
        val none = RoundedCornerShape(CornerRadius.none)
        val sm = RoundedCornerShape(CornerRadius.sm)
        val md = RoundedCornerShape(CornerRadius.md)
        val lg = RoundedCornerShape(CornerRadius.lg)
        val xl = RoundedCornerShape(CornerRadius.xl)
        val xxl = RoundedCornerShape(CornerRadius.xxl)
        val full = RoundedCornerShape(CornerRadius.full)

        // Top/bottom only shapes for bottom sheets and top bars
        val topLg = RoundedCornerShape(
            topStart = CornerRadius.lg,
            topEnd = CornerRadius.lg,
            bottomStart = 0.dp,
            bottomEnd = 0.dp
        )
        val bottomLg = RoundedCornerShape(
            topStart = 0.dp,
            topEnd = 0.dp,
            bottomStart = CornerRadius.lg,
            bottomEnd = CornerRadius.lg
        )
    }

    // ============ Elevation System ============
    object Elevation {
        val none: Dp = 0.dp          // No elevation - background elements
        val level1: Dp = 1.dp       // Level 1 - raised cards, small components
        val level2: Dp = 2.dp       // Level 2 - medium cards
        val level3: Dp = 4.dp       // Level 3 - dropdowns, menus
        val level4: Dp = 8.dp       // Level 4 - bottom sheets, dialogs
        val level5: Dp = 12.dp      // Level 5 - bottom navigation, top bars
        val level6: Dp = 16.dp      // Level 6 - modals, key popups
    }

    // ============ Icon Sizes ============
    object Icon {
        val xs: Dp = 16.dp
        val sm: Dp = 20.dp
        val md: Dp = 24.dp
        val lg: Dp = 32.dp
        val xl: Dp = 40.dp
        val xxl: Dp = 48.dp
    }

    // ============ Stroke Widths ============
    object Stroke {
        val thin: Dp = 1.dp         // Thin stroke - borders, dividers
        val medium: Dp = 2.dp       // Medium stroke - outlines
        val thick: Dp = 3.dp       // Thick stroke - emphasis
        val heavy: Dp = 4.dp       // Heavy stroke - strong emphasis
    }

    // ============ Animation Duration ============
    object Animation {
        val instant: Int = 150      // Instant - micro-interactions
        val fast: Int = 250        // Fast - standard transitions
        val medium: Int = 350      // Medium - complex transitions
        val slow: Int = 500        // Slow - major layout changes
        val verySlow: Int = 700    // Very slow - emphasis
    }

    // ============ Touch Target Sizes (WCAG 2.1 compliant) ============
    object TouchTarget {
        val min: Dp = 48.dp        // Minimum touch target - accessibility
        val comfortable: Dp = 56.dp // Comfortable - better UX
        val large: Dp = 64.dp      // Large - primary actions
    }
}
