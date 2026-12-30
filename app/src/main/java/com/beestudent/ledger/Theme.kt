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
        // Pure neutral dark charcoal surfaces (0% theme tint — zero pink/amber gauze veil!)
        val pageTint = Color(0xFF141416)
        val cardTint = Color(0xFF1E1E22)
        val subtleTint = Color(0xFF2A2A30)
        LedgerColors(
            isDark = true,
            brand = brand,
            pageBg = pageTint,
            cardBg = cardTint,
            subtleBg = subtleTint,
            textPrimary = Color(0xFFF4F4F6),
            textSecondary = Color(0xFFA0A0A8),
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

/**
 * Per-theme surface, sheen, edge thickness, perforation, and ambient shadow tokens
 * for the Digital Receipt budget card. Keeps all 7 themes on one unified layout/material spec.
 */
data class ReceiptPalette(
    val surfaceTopLeft: Color,
    val surfaceMid: Color,
    val surfaceBottomRight: Color,
    val stubTop: Color,
    val stubBottom: Color,
    val sheenColor: Color,
    val topHighlight: Color,
    val bottomShade: Color,
    val edgeStroke: Color,
    val dashColor: Color,
    val progressColor: Color,
    val notchRimHighlight: Color,
    val notchRimShadow: Color,
    val shadowNear: Color,
    val shadowAmbient: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

fun receiptPalette(brand: BrandPalette, isDark: Boolean): ReceiptPalette {
    return when (brand.key) {
        "teal" -> if (isDark) ReceiptPalette(
            surfaceTopLeft = Color(0xFF5D876B),
            surfaceMid = Color(0xFF4C7258),
            surfaceBottomRight = Color(0xFF395743),
            stubTop = Color(0xFF42634D),
            stubBottom = Color(0xFF324C3B),
            sheenColor = Color(0xFFD9F0DF),
            topHighlight = Color.White.copy(alpha = 0.24f),
            bottomShade = Color(0xFF1D2D23).copy(alpha = 0.42f),
            edgeStroke = Color.White.copy(alpha = 0.12f),
            dashColor = Color.White.copy(alpha = 0.30f),
            progressColor = Color(0xFFF1F8F3),
            notchRimHighlight = Color.White.copy(alpha = 0.18f),
            notchRimShadow = Color.Black.copy(alpha = 0.24f),
            shadowNear = Color(0xFF102016).copy(alpha = 0.45f),
            shadowAmbient = Color(0xFF2E4D39).copy(alpha = 0.36f),
            textPrimary = Color(0xFFF8FBF9),
            textSecondary = Color(0xFFDCEBE0).copy(alpha = 0.82f)
        ) else ReceiptPalette(
            surfaceTopLeft = Color(0xFF709B7D),
            surfaceMid = Color(0xFF5B8468),
            surfaceBottomRight = Color(0xFF466952),
            stubTop = Color(0xFF4F755B),
            stubBottom = Color(0xFF3C5C47),
            sheenColor = Color(0xFFE7F5EB),
            topHighlight = Color.White.copy(alpha = 0.32f),
            bottomShade = Color(0xFF273D2E).copy(alpha = 0.28f),
            edgeStroke = Color.White.copy(alpha = 0.18f),
            dashColor = Color.White.copy(alpha = 0.36f),
            progressColor = Color(0xFFFFFFFF),
            notchRimHighlight = Color.White.copy(alpha = 0.24f),
            notchRimShadow = Color(0xFF1F3326).copy(alpha = 0.18f),
            shadowNear = Color(0xFF3B5A45).copy(alpha = 0.22f),
            shadowAmbient = Color(0xFF4B7056).copy(alpha = 0.20f),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color.White.copy(alpha = 0.82f)
        )

        "blue" -> if (isDark) ReceiptPalette(
            surfaceTopLeft = Color(0xFF527AB8),
            surfaceMid = Color(0xFF4065A0),
            surfaceBottomRight = Color(0xFF2E4B7C),
            stubTop = Color(0xFF36578C),
            stubBottom = Color(0xFF27406B),
            sheenColor = Color(0xFFD6E6FF),
            topHighlight = Color.White.copy(alpha = 0.24f),
            bottomShade = Color(0xFF152540).copy(alpha = 0.44f),
            edgeStroke = Color.White.copy(alpha = 0.12f),
            dashColor = Color.White.copy(alpha = 0.30f),
            progressColor = Color(0xFFF2F7FF),
            notchRimHighlight = Color.White.copy(alpha = 0.18f),
            notchRimShadow = Color.Black.copy(alpha = 0.26f),
            shadowNear = Color(0xFF0E1A30).copy(alpha = 0.46f),
            shadowAmbient = Color(0xFF284678).copy(alpha = 0.36f),
            textPrimary = Color(0xFFF7FAFF),
            textSecondary = Color(0xFFD6E5FB).copy(alpha = 0.82f)
        ) else ReceiptPalette(
            surfaceTopLeft = Color(0xFF648FD1),
            surfaceMid = Color(0xFF4C77BD),
            surfaceBottomRight = Color(0xFF385C9B),
            stubTop = Color(0xFF4168A8),
            stubBottom = Color(0xFF305088),
            sheenColor = Color(0xFFE3EEFF),
            topHighlight = Color.White.copy(alpha = 0.32f),
            bottomShade = Color(0xFF1D335B).copy(alpha = 0.28f),
            edgeStroke = Color.White.copy(alpha = 0.18f),
            dashColor = Color.White.copy(alpha = 0.36f),
            progressColor = Color(0xFFFFFFFF),
            notchRimHighlight = Color.White.copy(alpha = 0.24f),
            notchRimShadow = Color(0xFF182B4D).copy(alpha = 0.18f),
            shadowNear = Color(0xFF2E4D85).copy(alpha = 0.22f),
            shadowAmbient = Color(0xFF3B63A8).copy(alpha = 0.20f),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color.White.copy(alpha = 0.82f)
        )

        "rose" -> if (isDark) ReceiptPalette(
            surfaceTopLeft = Color(0xFFC27386),
            surfaceMid = Color(0xFFA95B6E),
            surfaceBottomRight = Color(0xFF884354),
            stubTop = Color(0xFF984F61),
            stubBottom = Color(0xFF793A4A),
            sheenColor = Color(0xFFFFE2E9),
            topHighlight = Color.White.copy(alpha = 0.24f),
            bottomShade = Color(0xFF3B1A23).copy(alpha = 0.42f),
            edgeStroke = Color.White.copy(alpha = 0.13f),
            dashColor = Color.White.copy(alpha = 0.30f),
            progressColor = Color(0xFFFFF5F7),
            notchRimHighlight = Color.White.copy(alpha = 0.18f),
            notchRimShadow = Color.Black.copy(alpha = 0.24f),
            shadowNear = Color(0xFF261117).copy(alpha = 0.45f),
            shadowAmbient = Color(0xFF6B3442).copy(alpha = 0.34f),
            textPrimary = Color(0xFFFFFAFB),
            textSecondary = Color(0xFFFCE3E9).copy(alpha = 0.84f)
        ) else ReceiptPalette(
            surfaceTopLeft = Color(0xFFDA889B),
            surfaceMid = Color(0xFFC76E83),
            surfaceBottomRight = Color(0xFFA85267),
            stubTop = Color(0xFFB76075),
            stubBottom = Color(0xFF97475B),
            sheenColor = Color(0xFFFFEDF1),
            topHighlight = Color.White.copy(alpha = 0.34f),
            bottomShade = Color(0xFF5A2533).copy(alpha = 0.26f),
            edgeStroke = Color.White.copy(alpha = 0.20f),
            dashColor = Color.White.copy(alpha = 0.38f),
            progressColor = Color(0xFFFFFFFF),
            notchRimHighlight = Color.White.copy(alpha = 0.26f),
            notchRimShadow = Color(0xFF52202C).copy(alpha = 0.16f),
            shadowNear = Color(0xFF8C4153).copy(alpha = 0.20f),
            shadowAmbient = Color(0xFFAD556A).copy(alpha = 0.18f),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color.White.copy(alpha = 0.84f)
        )

        "amber" -> if (isDark) ReceiptPalette(
            surfaceTopLeft = Color(0xFFD9793D),
            surfaceMid = Color(0xFFC16228),
            surfaceBottomRight = Color(0xFF9C4917),
            stubTop = Color(0xFFAE561F),
            stubBottom = Color(0xFF8A3E12),
            sheenColor = Color(0xFFFFE7D4),
            topHighlight = Color.White.copy(alpha = 0.24f),
            bottomShade = Color(0xFF421E08).copy(alpha = 0.42f),
            edgeStroke = Color.White.copy(alpha = 0.12f),
            dashColor = Color.White.copy(alpha = 0.30f),
            progressColor = Color(0xFFFFF8F2),
            notchRimHighlight = Color.White.copy(alpha = 0.18f),
            notchRimShadow = Color.Black.copy(alpha = 0.24f),
            shadowNear = Color(0xFF2B1407).copy(alpha = 0.45f),
            shadowAmbient = Color(0xFF7D3C14).copy(alpha = 0.35f),
            textPrimary = Color(0xFFFFFBF8),
            textSecondary = Color(0xFFFFE8D8).copy(alpha = 0.84f)
        ) else ReceiptPalette(
            surfaceTopLeft = Color(0xFFEC8846),
            surfaceMid = Color(0xFFD9702B),
            surfaceBottomRight = Color(0xFFB8561A),
            stubTop = Color(0xFFC96322),
            stubBottom = Color(0xFFA64B14),
            sheenColor = Color(0xFFFFEEE0),
            topHighlight = Color.White.copy(alpha = 0.34f),
            bottomShade = Color(0xFF662E0B).copy(alpha = 0.26f),
            edgeStroke = Color.White.copy(alpha = 0.18f),
            dashColor = Color.White.copy(alpha = 0.38f),
            progressColor = Color(0xFFFFFFFF),
            notchRimHighlight = Color.White.copy(alpha = 0.25f),
            notchRimShadow = Color(0xFF5E290A).copy(alpha = 0.16f),
            shadowNear = Color(0xFF9E4815).copy(alpha = 0.21f),
            shadowAmbient = Color(0xFFC25C1F).copy(alpha = 0.19f),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color.White.copy(alpha = 0.84f)
        )

        "violet" -> if (isDark) ReceiptPalette(
            surfaceTopLeft = Color(0xFF8373B8),
            surfaceMid = Color(0xFF6E5EA2),
            surfaceBottomRight = Color(0xFF534582),
            stubTop = Color(0xFF605191),
            stubBottom = Color(0xFF473B71),
            sheenColor = Color(0xFFECE6FF),
            topHighlight = Color.White.copy(alpha = 0.24f),
            bottomShade = Color(0xFF211A38).copy(alpha = 0.44f),
            edgeStroke = Color.White.copy(alpha = 0.13f),
            dashColor = Color.White.copy(alpha = 0.30f),
            progressColor = Color(0xFFF7F5FF),
            notchRimHighlight = Color.White.copy(alpha = 0.18f),
            notchRimShadow = Color.Black.copy(alpha = 0.25f),
            shadowNear = Color(0xFF171229).copy(alpha = 0.46f),
            shadowAmbient = Color(0xFF43376E).copy(alpha = 0.36f),
            textPrimary = Color(0xFFFAF9FF),
            textSecondary = Color(0xFFE6E0FA).copy(alpha = 0.83f)
        ) else ReceiptPalette(
            surfaceTopLeft = Color(0xFF9686CC),
            surfaceMid = Color(0xFF7D6CB5),
            surfaceBottomRight = Color(0xFF615198),
            stubTop = Color(0xFF6F5FA6),
            stubBottom = Color(0xFF544586),
            sheenColor = Color(0xFFF1EDFF),
            topHighlight = Color.White.copy(alpha = 0.34f),
            bottomShade = Color(0xFF2F2552).copy(alpha = 0.27f),
            edgeStroke = Color.White.copy(alpha = 0.19f),
            dashColor = Color.White.copy(alpha = 0.37f),
            progressColor = Color(0xFFFFFFFF),
            notchRimHighlight = Color.White.copy(alpha = 0.25f),
            notchRimShadow = Color(0xFF2B224A).copy(alpha = 0.17f),
            shadowNear = Color(0xFF4F4180).copy(alpha = 0.21f),
            shadowAmbient = Color(0xFF6756A3).copy(alpha = 0.19f),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color.White.copy(alpha = 0.83f)
        )

        "black" -> if (isDark) ReceiptPalette(
            surfaceTopLeft = Color(0xFF3C4047),
            surfaceMid = Color(0xFF2E3238),
            surfaceBottomRight = Color(0xFF212429),
            stubTop = Color(0xFF272A30),
            stubBottom = Color(0xFF1C1F23),
            sheenColor = Color(0xFFE2E6EC),
            topHighlight = Color.White.copy(alpha = 0.22f),
            bottomShade = Color.Black.copy(alpha = 0.52f),
            edgeStroke = Color.White.copy(alpha = 0.12f),
            dashColor = Color.White.copy(alpha = 0.24f),
            progressColor = Color(0xFFF2F4F7),
            notchRimHighlight = Color.White.copy(alpha = 0.16f),
            notchRimShadow = Color.Black.copy(alpha = 0.38f),
            shadowNear = Color.Black.copy(alpha = 0.52f),
            shadowAmbient = Color.Black.copy(alpha = 0.38f),
            textPrimary = Color(0xFFF5F6F8),
            textSecondary = Color(0xFFC6CBD2).copy(alpha = 0.82f)
        ) else ReceiptPalette(
            surfaceTopLeft = Color(0xFF4C5159),
            surfaceMid = Color(0xFF383C42),
            surfaceBottomRight = Color(0xFF26292E),
            stubTop = Color(0xFF30343A),
            stubBottom = Color(0xFF202327),
            sheenColor = Color(0xFFE6EAF0),
            topHighlight = Color.White.copy(alpha = 0.28f),
            bottomShade = Color.Black.copy(alpha = 0.34f),
            edgeStroke = Color.White.copy(alpha = 0.14f),
            dashColor = Color.White.copy(alpha = 0.30f),
            progressColor = Color(0xFFFFFFFF),
            notchRimHighlight = Color.White.copy(alpha = 0.22f),
            notchRimShadow = Color.Black.copy(alpha = 0.24f),
            shadowNear = Color(0xFF1B1E22).copy(alpha = 0.24f),
            shadowAmbient = Color(0xFF2C3036).copy(alpha = 0.18f),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFE0E3E8).copy(alpha = 0.82f)
        )

        else -> if (isDark) ReceiptPalette( // "mint"
            surfaceTopLeft = Color(0xFF4F968C),
            surfaceMid = Color(0xFF3E7E75),
            surfaceBottomRight = Color(0xFF2D6059),
            stubTop = Color(0xFF366E66),
            stubBottom = Color(0xFF26534D),
            sheenColor = Color(0xFFD5F5F0),
            topHighlight = Color.White.copy(alpha = 0.24f),
            bottomShade = Color(0xFF122C28).copy(alpha = 0.44f),
            edgeStroke = Color.White.copy(alpha = 0.12f),
            dashColor = Color.White.copy(alpha = 0.30f),
            progressColor = Color(0xFFF0FAF8),
            notchRimHighlight = Color.White.copy(alpha = 0.18f),
            notchRimShadow = Color.Black.copy(alpha = 0.24f),
            shadowNear = Color(0xFF0E211E).copy(alpha = 0.45f),
            shadowAmbient = Color(0xFF234D47).copy(alpha = 0.35f),
            textPrimary = Color(0xFFF5FCFB),
            textSecondary = Color(0xFFD4EFEA).copy(alpha = 0.82f)
        ) else ReceiptPalette(
            surfaceTopLeft = Color(0xFF60ABA0),
            surfaceMid = Color(0xFF499187),
            surfaceBottomRight = Color(0xFF35736A),
            stubTop = Color(0xFF3F8077),
            stubBottom = Color(0xFF2D635B),
            sheenColor = Color(0xFFE0F7F4),
            topHighlight = Color.White.copy(alpha = 0.33f),
            bottomShade = Color(0xFF1A3D38).copy(alpha = 0.27f),
            edgeStroke = Color.White.copy(alpha = 0.19f),
            dashColor = Color.White.copy(alpha = 0.37f),
            progressColor = Color(0xFFFFFFFF),
            notchRimHighlight = Color.White.copy(alpha = 0.25f),
            notchRimShadow = Color(0xFF173631).copy(alpha = 0.17f),
            shadowNear = Color(0xFF2B5E57).copy(alpha = 0.21f),
            shadowAmbient = Color(0xFF3B7A71).copy(alpha = 0.19f),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color.White.copy(alpha = 0.82f)
        )
    }
}

private object NoRippleTheme : RippleTheme {
    @Composable
    override fun defaultColor(): Color = Color.Unspecified

    @Composable
    override fun rippleAlpha(): RippleAlpha = RippleAlpha(0f, 0f, 0f, 0f)
}
