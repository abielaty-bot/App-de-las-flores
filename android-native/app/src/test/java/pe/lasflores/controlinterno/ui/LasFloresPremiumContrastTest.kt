package pe.lasflores.controlinterno.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

class LasFloresPremiumContrastTest {
    private fun luminance(color: Color): Double {
        val rgb = color.toArgb()
        fun linear(channel: Int): Double {
            val s = channel / 255.0
            return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear((rgb ushr 16) and 255) +
            0.7152 * linear((rgb ushr 8) and 255) +
            0.0722 * linear(rgb and 255)
    }

    private fun assertReadable(foreground: Color, background: Color) {
        val a = luminance(foreground)
        val b = luminance(background)
        val ratio = (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
        assertTrue("Contraste de texto insuficiente: $ratio", ratio >= 4.5)
    }

    @Test fun principalTextIsReadableInBothThemes() {
        for (scheme in listOf(LasFloresColors, LasFloresDarkColors)) {
            assertReadable(scheme.onPrimary, scheme.primary)
            assertReadable(scheme.onPrimaryContainer, scheme.primaryContainer)
            assertReadable(scheme.onSecondary, scheme.secondary)
            assertReadable(scheme.onSecondaryContainer, scheme.secondaryContainer)
            assertReadable(scheme.onTertiary, scheme.tertiary)
            assertReadable(scheme.onTertiaryContainer, scheme.tertiaryContainer)
            assertReadable(scheme.onBackground, scheme.background)
            assertReadable(scheme.onSurface, scheme.surface)
            assertReadable(scheme.onSurfaceVariant, scheme.surfaceVariant)
            assertReadable(scheme.onError, scheme.error)
            assertReadable(scheme.onErrorContainer, scheme.errorContainer)
        }
    }

    @Test fun brandAndOperationalStatesAreReadable() {
        val p = LasFloresPalette
        assertReadable(Color.White, p.Forest)
        assertReadable(p.BrandSoftText, p.Forest)
        assertReadable(p.NightChampagne, p.DeepForest)
        assertReadable(p.DeepForest, p.DrawerSelected)
        assertReadable(Color.White, p.DrawerSelectedDark)
        assertReadable(p.Success, Color(0xFFE5F2EA))
        assertReadable(p.Warning, Color(0xFFF7ECD7))
        assertReadable(p.Danger, Color(0xFFFCE9E6))
        assertReadable(p.Muted, p.Ivory)
    }
}
