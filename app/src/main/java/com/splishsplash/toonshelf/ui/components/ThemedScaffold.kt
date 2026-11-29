package com.splishsplash.toonshelf.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.ToonTheme
import com.splishsplash.toonshelf.ui.theme.ToonThemes

/**
 * The app's screens use this in place of Material's Scaffold (imported under that name). For every
 * theme but Field Scanner it is Material's Scaffold. Field Scanner draws the device from its mock: a
 * glossy red casing with a lens and status light along the top, the screen's content on a light
 * panel set in a dark bezel with cream trim, and the bottom bar on the casing below it.
 */
@Composable
fun ThemedScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentColor: Color = contentColorFor(containerColor),
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (PaddingValues) -> Unit,
) {
    if (LocalToonStyle.current.theme != ToonTheme.SCANNER) {
        Scaffold(modifier, topBar, bottomBar, snackbarHost, floatingActionButton, containerColor = containerColor, contentColor = contentColor, contentWindowInsets = contentWindowInsets, content = content)
        return
    }
    val screen = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(Casing)) {
        // The casing: top and bottom bars draw on the red, with light text.
        MaterialTheme(colorScheme = ToonThemes.scannerCasing) {
            Scaffold(
                topBar = {
                    Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                        LensLights()
                        topBar()
                    }
                },
                bottomBar = bottomBar, snackbarHost = snackbarHost, floatingActionButton = floatingActionButton,
                containerColor = Color.Transparent, contentColor = Color.White, contentWindowInsets = contentWindowInsets,
            ) { pad ->
                // The screen: a light panel in a dark bezel with a cream rim.
                Box(
                    Modifier.fillMaxSize().padding(pad).padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 8.dp)
                        .border(3.dp, Cream, RoundedCornerShape(22.dp)).padding(3.dp)
                        .border(5.dp, Bezel, RoundedCornerShape(19.dp)).padding(5.dp)
                        .clip(RoundedCornerShape(14.dp)).background(screen.background),
                ) {
                    MaterialTheme(colorScheme = screen) {
                        CompositionLocalProvider(LocalContentColor provides screen.onBackground) { content(PaddingValues(0.dp)) }
                    }
                }
            }
        }
    }
}

/** The teal lens and green status light on the casing, above the title. */
@Composable
private fun LensLights() {
    Row(
        Modifier.fillMaxWidth().height(26.dp).padding(start = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(20.dp).border(3.dp, Cream, CircleShape).padding(3.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF9BFFF9), Color(0xFF17C8C2), Color(0xFF0B6E6A)))),
        )
        Box(Modifier.size(8.dp).shadow(4.dp, CircleShape, ambientColor = Led, spotColor = Led).background(Led, CircleShape))
        Box(Modifier.size(6.dp).background(Color(0xFFF4B400), CircleShape))
        Spacer(Modifier.width(4.dp))
    }
}

val Casing = Brush.verticalGradient(listOf(Color(0xFFE0303E), Color(0xFFC41E2D), Color(0xFFA3141F)))
val Cream = Color(0xFFF1E6D6)
val Bezel = Color(0xFF1C2431)
private val Led = Color(0xFF5BFF6E)
