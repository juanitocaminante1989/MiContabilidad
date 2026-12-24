package com.micontabilidad.app.ui.theme

import com.micontabilidad.domain.model.AppLanguage
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Colores semánticos de la app, además de los de Material. */
@Immutable
data class AccountingColors(
    val income: Color,
    val expense: Color,
    val chartBar: Color,
    val chartTrack: Color,
)

private val LightAccounting = AccountingColors(
    income = Color(0xFF006C10),
    expense = Color(0xFFC4302F),
    chartBar = Color(0xFF257DE0),
    chartTrack = Color(0xFFEFEFEF),
)

private val DarkAccounting = AccountingColors(
    income = Color(0xFF0AAC23),
    expense = Color(0xFFEB6263),
    chartBar = Color(0xFF338CED),
    chartTrack = Color(0xFF383838),
)

/** Idioma elegido en la app, para los formatos que no salen de los recursos. */
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.SPANISH }

private val LocalAccountingColors = staticCompositionLocalOf { LightAccounting }

object AppTheme {
    val colors: AccountingColors
        @Composable get() = LocalAccountingColors.current
}

@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val scheme = if (darkTheme) {
        darkColorScheme(primary = Color(0xFF84B9F3), secondary = Color(0xFF9DC8F7))
    } else {
        lightColorScheme(primary = Color(0xFF1B64BE), secondary = Color(0xFF2370CD))
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAccountingColors provides if (darkTheme) DarkAccounting else LightAccounting,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
