package com.splishsplash.toonshelf.ui.components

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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle

/** One destination in the bottom bar. [badge] shows a small count (e.g. titles with something new). */
data class BottomItem(val label: String, val icon: ImageVector, val selectedIcon: ImageVector, val badge: Int = 0)

/**
 * The main navigation along the bottom: an icon in a pill that fills in when selected, with its
 * label underneath. Paper & Ink draws the ink outline on top and around the selected pill.
 */
@Composable
fun ShelfBottomBar(items: List<BottomItem>, selected: Int, onSelect: (Int) -> Unit) {
    val s = LocalToonStyle.current
    val cs = MaterialTheme.colorScheme
    val paper = s.outline != null
    Surface(color = if (paper) cs.surface else cs.surface, tonalElevation = 0.dp, shadowElevation = if (paper) 0.dp else 10.dp) {
        Column {
            if (paper) HorizontalDivider(thickness = 2.dp, color = (s.outline?.brush as? androidx.compose.ui.graphics.SolidColor)?.value?.copy(alpha = 1f) ?: s.ink)
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                items.forEachIndexed { i, item ->
                    val on = i == selected
                    val pill by animateColorAsState(if (on) (if (paper) cs.primary else cs.primaryContainer) else cs.surface.copy(alpha = 0f), label = "pill")
                    val tint = if (on) (if (paper) s.onAccentColor else cs.onPrimaryContainer) else cs.onSurfaceVariant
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
                            Modifier.width(60.dp).height(32.dp).clip(shape).background(pill)
                                .let { m -> if (on && paper) m.border(2.dp, s.shadowColor, shape) else m },
                            contentAlignment = Alignment.Center,
                        ) {
                            BadgedBox(badge = { if (item.badge > 0) Badge(containerColor = cs.secondary) { Text(if (item.badge > 99) "99+" else item.badge.toString()) } }) {
                                Icon(if (on) item.selectedIcon else item.icon, contentDescription = null, tint = tint)
                            }
                        }
                        Text(
                            item.label, Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (on) (if (paper) s.ink else cs.primary) else cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
