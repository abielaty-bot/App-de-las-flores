package pe.lasflores.controlinterno.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import android.app.DatePickerDialog
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate

/** Las Flores Premium: verde institucional, marfil y champán.
 * Los alias históricos preservan la compatibilidad con los módulos existentes.
 */
internal object LasFloresPalette {
    val Forest = Color(0xFF103D2D)
    val DeepForest = Color(0xFF092C21)
    val Champagne = Color(0xFFD4B574)
    val Ivory = Color(0xFFF8F5ED)
    val Charcoal = Color(0xFF202B25)
    val Success = Color(0xFF216B48)
    val Warning = Color(0xFF89570E)
    val Danger = Color(0xFFB3261E)
    val Muted = Color(0xFF55645B)
    val NightBackground = Color(0xFF111C17)
    val NightSurface = Color(0xFF182720)
    val NightElevated = Color(0xFF24372D)
    val NightForest = Color(0xFF28513D)
    val NightChampagne = Color(0xFFE3C48A)
    val NightText = Color(0xFFF7F3E8)
    val NightMint = Color(0xFFA9D8BF)
    val NightMuted = Color(0xFFC2CEC3)
    val BrandSoftText = Color(0xFFF0E7D6)
    val DrawerSelected = Color(0xFFF1E4C4)
    val DrawerSelectedDark = Color(0xFF355745)

    // Compatibilidad durante el rediseño gradual; no representan borgoña.
    val Burgundy = Forest
    val DeepPlum = DeepForest
    val NightBurgundy = NightForest
    val NightBlush = NightMint
}

/** El champán se reserva para acentos o fondos con texto oscuro. */
internal val LasFloresColors = lightColorScheme(
    primary = LasFloresPalette.Forest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBDF),
    onPrimaryContainer = Color(0xFF103D2D),
    secondary = Color(0xFF70572C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1E4C4),
    onSecondaryContainer = Color(0xFF3C2D15),
    tertiary = Color(0xFF6F552A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF5E8C9),
    onTertiaryContainer = Color(0xFF3C2D15),
    background = LasFloresPalette.Ivory,
    onBackground = LasFloresPalette.Charcoal,
    surface = Color(0xFFFFFDF8),
    onSurface = LasFloresPalette.Charcoal,
    surfaceVariant = Color(0xFFE9ECE4),
    onSurfaceVariant = Color(0xFF46564C),
    outline = Color(0xFF69796D),
    outlineVariant = Color(0xFFD7DDD3),
    error = LasFloresPalette.Danger,
    onError = Color.White,
    errorContainer = Color(0xFFFCE9E6),
    onErrorContainer = Color(0xFF741B15),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF9F3),
    surfaceContainer = Color(0xFFF2F0E7),
    surfaceContainerHigh = Color(0xFFECECE2),
    surfaceContainerHighest = Color(0xFFE5E8DE),
    inverseSurface = LasFloresPalette.DeepForest,
    inverseOnSurface = LasFloresPalette.NightText,
    inversePrimary = LasFloresPalette.NightMint,
    surfaceTint = LasFloresPalette.Forest
)

/** Tema nocturno independiente: fondos oscuros y controles de alto contraste. */
internal val LasFloresDarkColors = darkColorScheme(
    primary = LasFloresPalette.NightMint,
    onPrimary = Color(0xFF102D22),
    primaryContainer = LasFloresPalette.NightForest,
    onPrimaryContainer = LasFloresPalette.NightText,
    secondary = LasFloresPalette.NightChampagne,
    onSecondary = Color(0xFF35280F),
    secondaryContainer = Color(0xFF493C25),
    onSecondaryContainer = Color(0xFFF7E4B9),
    tertiary = LasFloresPalette.NightChampagne,
    onTertiary = Color(0xFF35280F),
    tertiaryContainer = Color(0xFF493C25),
    onTertiaryContainer = Color(0xFFFFE4B3),
    background = LasFloresPalette.NightBackground,
    onBackground = LasFloresPalette.NightText,
    surface = LasFloresPalette.NightSurface,
    onSurface = LasFloresPalette.NightText,
    surfaceVariant = LasFloresPalette.NightElevated,
    onSurfaceVariant = LasFloresPalette.NightMuted,
    outline = Color(0xFF9CAF9F),
    outlineVariant = Color(0xFF40584A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF571E19),
    errorContainer = Color(0xFF502C28),
    onErrorContainer = Color(0xFFFFDAD6),
    surfaceContainerLowest = LasFloresPalette.NightBackground,
    surfaceContainerLow = LasFloresPalette.NightSurface,
    surfaceContainer = Color(0xFF1F3027),
    surfaceContainerHigh = LasFloresPalette.NightElevated,
    surfaceContainerHighest = Color(0xFF30463A),
    inverseSurface = LasFloresPalette.Ivory,
    inverseOnSurface = LasFloresPalette.Charcoal,
    inversePrimary = LasFloresPalette.Forest,
    surfaceTint = LasFloresPalette.NightMint
)

/** La semántica no depende únicamente del color: cada chip mantiene su texto. */
internal val LocalLasFloresDark = staticCompositionLocalOf { false }

@Composable
internal fun semanticBackground(kind: String): Color {
    val dark = LocalLasFloresDark.current
    return if(dark) when(kind) {
        "success" -> Color(0xFF254333)
        "danger" -> Color(0xFF502C28)
        "warning" -> Color(0xFF493824)
        "corrected" -> Color(0xFF463626)
        else -> LasFloresPalette.NightElevated
    } else when(kind) {
        "success" -> Color(0xFFE5F2EA)
        "danger" -> Color(0xFFFCE9E6)
        "warning" -> Color(0xFFF7ECD7)
        "corrected" -> Color(0xFFF3E6D5)
        else -> LasFloresPalette.Ivory
    }
}

@Composable
internal fun semanticForeground(kind: String): Color {
    val dark = LocalLasFloresDark.current
    return if(dark) when(kind) {
        "success" -> Color(0xFF7DD2A2)
        "danger" -> Color(0xFFFF9AA2)
        "warning", "corrected" -> Color(0xFFF2C578)
        else -> Color(0xFFC2CEC3)
    } else when(kind) {
        "success" -> LasFloresPalette.Success
        "danger" -> LasFloresPalette.Danger
        "warning" -> LasFloresPalette.Warning
        "corrected" -> Color(0xFF76582F)
        else -> LasFloresPalette.Muted
    }
}

internal val LasFloresShapes = Shapes(
    extraSmall = RoundedCornerShape(7.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(15.dp),
    large = RoundedCornerShape(21.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

/** Serif únicamente para identidad de marca; datos y controles conservan sans serif. */
internal val LasFloresBrandTitle = TextStyle(
    fontFamily = FontFamily.Serif, fontSize = 24.sp, fontWeight = FontWeight.Bold,
    lineHeight = 30.sp
)

internal val LasFloresTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 35.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 15.sp)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayControls(date: String, onPrevious: () -> Unit, onNext: () -> Unit, onToday: () -> Unit,
    onPickDate:((String)->Unit)?=null) {
    val context=LocalContext.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(onClick = onPrevious, modifier = Modifier.semantics { contentDescription = "Día anterior" }) {
            Text("‹")
        }
        if(onPickDate!=null)OutlinedButton(onClick={
            val d=LocalDate.parse(date)
            DatePickerDialog(context,{_,year,month,day->onPickDate(LocalDate.of(year,month+1,day).toString())},
                d.year,d.monthValue-1,d.dayOfMonth).show()
        },modifier=Modifier.semantics{contentDescription="Elegir fecha"}){Text(date)}
        else Text(date, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        OutlinedButton(onClick = onNext, modifier = Modifier.semantics { contentDescription = "Día siguiente" }) {
            Text("›")
        }
        TextButton(onClick = onToday) { Text("Hoy") }
    }
}

/** Pestañas en una sola fila: no consumen tres filas en tablets verticales. */
@Composable
internal fun SectionControls(
    sections: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(sections, key = { it.first }) { (id, label) ->
            FilterChip(
                selected = selected == id,
                onClick = { onSelect(id) },
                label = { Text(label) }
            )
        }
    }
}
