package com.splishsplash.toonshelf.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.ScannerPalette
import com.splishsplash.toonshelf.ui.theme.ToonTheme

/** One destination in the bottom bar. [badge] shows a small count (e.g. titles with something new). */
data class BottomItem(
    val label: String, val icon: ImageVector, val selectedIcon: ImageVector, val badge: Int = 0,
    /** Drawn in place of the icon (the Profile tab shows your picture); gets the tint to ring itself with. */
    val picture: (@Composable (tint: Color) -> Unit)? = null,
)

/**
 * The main navigation along the bottom: an icon in a pill that fills in when selected, with its
 * label underneath. Paper & Ink draws the ink outline on top and around the selected pill.
 */
@Composable
fun ShelfBottomBar(items: List<BottomItem>, selected: Int, onSelect: (Int) -> Unit) {
    val s = LocalToonStyle.current
    val cs = MaterialTheme.colorScheme
    // Field Scanner: cream pill keys on the red casing, the selected one glowing teal.
    val scanner = s.theme == ToonTheme.SCANNER
    val paper = s.outline != null && !scanner
    Surface(color = if (scanner) Color.Transparent else cs.surface, tonalElevation = 0.dp, shadowElevation = if (paper || scanner) 0.dp else 10.dp) {
        Column {
            if (paper) HorizontalDivider(thickness = 2.dp, color = (s.outline?.brush as? SolidColor)?.value?.copy(alpha = 1f) ?: s.ink)
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                items.forEachIndexed { i, item ->
                    val on = i == selected
                    val pill by animateColorAsState(
                        when { scanner && on -> ScannerPalette.Teal; scanner -> ScannerPalette.Cream; on -> if (paper) cs.primary else cs.primaryContainer; else -> cs.surface.copy(alpha = 0f) },
                        label = "pill",
                    )
                    val tint = when { scanner && on -> ScannerPalette.TealInk; scanner -> ScannerPalette.Bezel; on -> if (paper) s.onAccentColor else cs.onPrimaryContainer; else -> cs.onSurfaceVariant }
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = ripple(bounded = false),
                                role = Role.Tab, onClick = { onSelect(i) },
                            )
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.width(60.dp).height(32.dp)
                                .let { m -> if (scanner && on) m.shadow(10.dp, shape, ambientColor = ScannerPalette.Teal, spotColor = ScannerPalette.Teal) else m }
                                .clip(shape).background(pill)
                                .let { m -> if (scanner) m.border(2.dp, if (on) ScannerPalette.Cream else ScannerPalette.CreamShade, shape) else m }
                                .let { m -> if (on && paper) m.border(2.dp, s.shadowColor, shape) else m },
                            contentAlignment = Alignment.Center,
                        ) {
                            BadgedBox(badge = { if (item.badge > 0) Badge(containerColor = cs.secondary) { Text(if (item.badge > 99) "99+" else item.badge.toString()) } }) {
                                if (item.picture != null) item.picture.invoke(tint)
                                else Icon(if (on) item.selectedIcon else item.icon, contentDescription = null, tint = tint)
                            }
                        }
                        Text(
                            item.label, Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                            color = when { scanner && on -> Color.White; scanner -> ScannerPalette.Blush; on -> if (paper) s.ink else cs.primary; else -> cs.onSurfaceVariant },
                        )
                    }
                }
            }
        }
    }
}
