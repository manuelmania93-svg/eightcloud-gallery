package app.eightcloud.gallery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The blue cloud sky used by the home header, as a reusable band behind any screen title. */
@Composable
fun CloudSky(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) listOf(Color(0xFF1B3F63), Color(0xFF24506F), Color(0xFF16324A))
    else listOf(Color(0xFF5FA9E8), Color(0xFF9CCDF3), Color(0xFFEDF7FF))
    Box(modifier.fillMaxWidth().background(Brush.verticalGradient(colors))) {
        SkyPuff(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 12.dp), 0.55f)
        SkyPuff(Modifier.align(Alignment.CenterStart).padding(start = 120.dp, top = 2.dp), 0.35f)
        content()
    }
}

@Composable
private fun SkyPuff(modifier: Modifier, alpha: Float) {
    val c = Color.White.copy(alpha = alpha)
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Box(Modifier.size(22.dp).background(c, CircleShape))
        Box(Modifier.size(34.dp).offset(y = (-10).dp).background(c, CircleShape))
        Box(Modifier.size(22.dp).background(c, CircleShape))
    }
}

/** Drop-in for TopAppBar that sits on the blue cloud sky. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    CloudSky(Modifier.statusBarsPadding()) {
        TopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = Color(0xFF0A3A66),
                navigationIconContentColor = Color(0xFF0A3A66),
                actionIconContentColor = Color(0xFF0A3A66)
            )
        )
    }
}
