package com.splishsplash.toonshelf.ui.collection

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.splishsplash.toonshelf.ToonShelfApp
import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.BinderKind
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.ToonButton
import kotlinx.coroutines.launch

/** Cards picked for a bulk action. Long-press a card to start; then taps add or remove cards. */
@Stable
class CardSelection(val ids: SnapshotStateList<Long>) {
    val active: Boolean get() = ids.isNotEmpty()
    operator fun contains(id: Long) = id in ids
    fun toggle(id: Long) { if (id in ids) ids.remove(id) else ids.add(id) }
    fun clear() = ids.clear()
    fun setAll(all: List<Long>) { ids.clear(); ids.addAll(all) }
    /** Tap: open the card, or (while selecting) pick it. */
    fun tap(id: Long, open: () -> Unit) = if (active) toggle(id) else open()
}

@Composable
fun rememberSelection(): CardSelection = remember { CardSelection(mutableStateListOf()) }

/** A grid tile that opens on tap and starts selecting on long-press, with a check when picked. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.selectableTile(sel: CardSelection?, id: Long, open: () -> Unit): Modifier =
    if (sel == null) this.clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = open)
    else this.clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = { sel.tap(id, open) }, onLongClick = { sel.toggle(id) })

/** The check mark on a picked tile (call inside the tile's Box). */
@Composable
fun BoxScope.SelectedMark(on: Boolean) {
    if (!on) return
    Box(Modifier.matchParentSize().clip(RoundedCornerShape(8.dp)).border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)))
    Box(
        Modifier.align(Alignment.TopStart).padding(4.dp).size(24.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary) }
}

/**
 * The bar along the bottom while cards are picked: move to a binder, mark for trade, move between
 * wishlist and collection, or delete. [all] lets "Select all" pick every card on screen.
 */
@Composable
fun BulkBar(sel: CardSelection, cards: List<Card>, all: List<Card>, modifier: Modifier = Modifier) {
    if (!sel.active) return
    val c = (LocalContext.current.applicationContext as ToonShelfApp).container
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picked = cards.filter { it.id in sel }
    var moving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var binders by remember { mutableStateOf(emptyList<Binder>()) }
    fun done(msg: String) { Toast.makeText(context, msg, Toast.LENGTH_SHORT).show(); sel.clear() }
    fun n(k: Int) = if (k == 1) "1 card" else "$k cards"

    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shadowElevation = 8.dp, shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = sel::clear) { Icon(Icons.Default.Close, "Stop selecting") }
                Text("${picked.size} selected", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { sel.setAll(all.map { it.id }) }) { Text("Select all") }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToonButton(onClick = {
                    scope.launch { binders = c.cards.getBinders().filter { it.kind == BinderKind.BINDER }; moving = true }
                }, small = true) { Text("Move to binder") }
                val owned = picked.filter { !it.wishlist }
                if (owned.isNotEmpty()) {
                    val allTrade = owned.all { it.forTrade }
                    ToonButton(onClick = {
                        scope.launch { c.cards.updateMany(owned.map { it.copy(forTrade = !allTrade) }); done(if (allTrade) "${n(owned.size)} off the trade list" else "${n(owned.size)} up for trade") }
                    }, small = true, kind = ButtonKind.OUTLINED) { Text(if (allTrade) "Not for trade" else "Up for trade") }
                    ToonButton(onClick = {
                        scope.launch { c.cards.updateMany(owned.map { it.copy(wishlist = true, forTrade = false) }); done("${n(owned.size)} moved to the wishlist") }
                    }, small = true, kind = ButtonKind.OUTLINED) { Text("To wishlist") }
                }
                val wanted = picked.filter { it.wishlist }
                if (wanted.isNotEmpty()) ToonButton(onClick = {
                    scope.launch { c.cards.updateMany(wanted.map { it.copy(wishlist = false) }); done("Got ${n(wanted.size)}") }
                }, small = true, kind = ButtonKind.OUTLINED) { Text("I got them") }
                ToonButton(onClick = { deleting = true }, small = true, kind = ButtonKind.OUTLINED) { Text("Delete") }
            }
        }
    }
    if (moving) FolderPickerDialog("Move ${n(picked.size)} to a binder", binders, askHave = false, onDismiss = { moving = false }) { id, name, _ ->
        moving = false
        scope.launch {
            val target = id ?: name?.let { c.cards.addFolder(Binder(name = it, color = (0..7).random())) } ?: return@launch
            val label = binders.firstOrNull { it.id == target }?.name ?: name.orEmpty()
            c.cards.updateMany(picked.filter { it.binderId != target }.map { it.copy(binderId = target, slot = null) })
            done("${n(picked.size)} moved to $label")
        }
    }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete ${n(picked.size)}?") },
        text = { Text("They're removed from your collection, with their price history. This can't be undone, but a backup brings them back.") },
        confirmButton = { ToonButton(onClick = { deleting = false; scope.launch { c.cards.deleteMany(picked); done("Deleted ${n(picked.size)}") } }, small = true) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}
