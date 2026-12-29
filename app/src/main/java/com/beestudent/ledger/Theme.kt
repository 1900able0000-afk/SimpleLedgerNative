package com.beestudent.ledger

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.LocalRippleTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material.ripple.RippleTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

data class BrandPalette(
    val key: String,
    val label: String,
    val p500: Color,
    val p600: Color,
    val p700: Color,
    val p800: Color
)

val THEME_PALETTES = listOf(
    BrandPalette("teal", "森林绿", Color(0xFF74A081), Color(0xFF648C70), Color(0xFF50725B), Color(0xFF3E5947)),
    BrandPalette("blue", "海洋蓝", Color(0xFF6390D6), Color(0xFF4E7CC9), Color(0xFF3B64AD), Color(0xFF2F508C)),
    BrandPalette("rose", "樱花粉", Color(0xFFE6A2B0), Color(0xFFD47F91), Color(0xFFB85C70), Color(0xFF964657)),
    BrandPalette("amber", "活力橙", Color(0xFFF08C4B), Color(0xFFE07530), Color(0xFFC25E1E), Color(0xFF9C4914)),
    BrandPalette("violet", "薰衣草", Color(0xFF9C8CD4), Color(0xFF8372C2), Color(0xFF6958A8), Color(0xFF52438A)),
    BrandPalette("black", "经典黑", Color(0xFF52575B), Color(0xFF3C4043), Color(0xFF2B2E30), Color(0xFF1B1D1F)),
    BrandPalette("mint", "薄荷青", Color(0xFF75B8AE), Color(0xFF589E94), Color(0xFF408278), Color(0xFF31665E))
)

fun getPalette(key: String): BrandPalette = THEME_PALETTES.firstOrNull { it.key == key } ?: THEME_PALETTES.first()

data class LedgerColors(
    val isDark: Boolean,
    val brand: BrandPalette,
    val pageBg: Color,
    val cardBg: Color,
    val subtleBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val dashedLine: Color,
    val incomeGreen: Color,
    val expenseRed: Color
)

val LocalLedgerColors = staticCompositionLocalOf {
    LedgerColors(
        isDark = false,
        brand = THEME_PALETTES.first(),
        pageBg = Color(0xFFF6F8F7),
        cardBg = Color.White,
        subtleBg = Color(0xFFF1F5F9),
        textPrimary = Color(0xFF1E293B),
        textSecondary = Color(0xFF64748B),
        divider = Color(0xFFE2E8F0),
        dashedLine = Color(0xFFCBD5E1),
        incomeGreen = Color(0xFF059669),
        expenseRed = Color(0xFFE11D48)
    )
}

/** Option B translucent soft tint + matching bright/rich icon hue */
fun categoryTileBg(base: Color, isDark: Boolean): Color = base.copy(alpha = if (isDark) 0.22f else 0.13f)
fun categoryTileFg(base: Color, isDark: Boolean): Color = if (isDark) lerp(base, Color.White, 0.50f) else base
fun categoryTileRing(base: Color, isDark: Boolean): Color = base.copy(alpha = if (isDark) 0.26f else 0.18f)

@Composable
fun SimpleLedgerTheme(
    themeMode: String,
    themeColorKey: String,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }
    val brand = getPalette(themeColorKey)
    val customColors = if (isDark) {
        // Neutral obsidian lifted slightly + subtle Morandi theme tint so warm themes never clash with cold blue
        val pageTint = lerp(Color(0xFF18171A), brand.p800, 0.22f)
        val cardTint = lerp(Color(0xFF232226), brand.p800, 0.22f)
        val subtleTint = lerp(Color(0xFF2E2D32), brand.p700, 0.22f)
        LedgerColors(
            isDark = true,
            brand = brand,
            pageBg = pageTint,
            cardBg = cardTint,
            subtleBg = subtleTint,
            textPrimary = Color(0xFFF6F4F5),
            textSecondary = lerp(Color(0xFFB3AEB2), brand.p500, 0.14f),
            divider = Color.White.copy(alpha = 0.09f),
            dashedLine = Color.White.copy(alpha = 0.18f),
            incomeGreen = Color(0xFF34D399),
            expenseRed = Color(0xFFFB7185)
        )
    } else {
        LedgerColors(
            isDark = false,
            brand = brand,
            pageBg = lerp(Color(0xFFF7F6F6), brand.p500, 0.06f),
            cardBg = Color.White,
            subtleBg = lerp(Color(0xFFF1F0F1), brand.p500, 0.08f),
            textPrimary = Color(0xFF1E2022),
            textSecondary = Color(0xFF686D73),
            divider = Color(0xFFECEEEF),
            dashedLine = Color(0xFFCBD2D9),
            incomeGreen = Color(0xFF059669),
            expenseRed = Color(0xFFE11D48)
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = brand.p500,
            onPrimary = Color.White,
            background = customColors.pageBg,
            surface = customColors.cardBg,
            onBackground = customColors.textPrimary,
            onSurface = customColors.textPrimary
        )
    } else {
        lightColorScheme(
            primary = brand.p700,
            onPrimary = Color.White,
            background = customColors.pageBg,
            surface = customColors.cardBg,
            onBackground = customColors.textPrimary,
            onSurface = customColors.textPrimary
        )
    }

    CompositionLocalProvider(
        LocalLedgerColors provides customColors,
        LocalRippleTheme provides NoRippleTheme
    ) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}

private object NoRippleTheme : RippleTheme {
    @Composable
    override fun defaultColor(): Color = Color.Unspecified

    @Composable
    override fun rippleAlpha(): RippleAlpha = RippleAlpha(0f, 0f, 0f, 0f)
}
