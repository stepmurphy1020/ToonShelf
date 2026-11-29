package com.splishsplash.toonshelf.ui.collection

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splishsplash.toonshelf.ToonShelfApp
import com.splishsplash.toonshelf.collection.CardNames
import com.splishsplash.toonshelf.collection.knownNames
import com.splishsplash.toonshelf.collection.suggestNames
import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.ui.components.ShelfIcons
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonChip
import kotlinx.coroutines.delay

/** Card names to check typing against (every Pokémon, plus your own cards'); empty while loading. */
@Composable
fun rememberKnownNames(game: CardGame?): List<String> {
    val c = (LocalContext.current.applicationContext as ToonShelfApp).container
    val names by produceState(emptyList<String>(), game) { value = c.cards.knownNames(game) }
    return names
}

/** Autocomplete under a search box: tap a name to use it. Hidden when there's nothing to offer. */
@Composable
fun NameSuggestions(game: CardGame?, typed: String, names: List<String>, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = (LocalContext.current.applicationContext as ToonShelfApp).container
    var list by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(game, typed, names) {
        if (CardNames.norm(typed).length < 2) { list = emptyList(); return@LaunchedEffect }
        list = CardNames.complete(typed, names)
        if (game == CardGame.MAGIC) { delay(300); list = c.cards.suggestNames(game, typed, names) }
    }
    if (list.isNotEmpty()) LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(list) { n -> ToonChip(selected = false, onClick = { onPick(n) }, label = n) }
    }
}

private val SEPARATORS = charArrayOf(',', '_', ';', '|')

/**
 * A smart folder's name box helpers: autocomplete for the name being typed, and "Did you mean…?"
 * for any name that matches no card.
 */
@Composable
fun SmartNameHelp(game: CardGame?, text: String, onText: (String) -> Unit) {
    val names = rememberKnownNames(game)
    if (names.isEmpty() || text.isBlank()) return
    val cut = text.lastIndexOfAny(SEPARATORS)
    val last = text.substring(cut + 1)
    val before = if (cut < 0) "" else text.substring(0, cut + 1) + " "
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val done = CardNames.complete(last, names).filter { CardNames.norm(it) != CardNames.norm(last) }
        if (done.isNotEmpty() && !names.any { CardNames.norm(it) == CardNames.norm(last) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(done) { n -> ToonChip(selected = false, onClick = { onText(before + n) }, label = n) }
            }
        }
        val tokens = text.split(*SEPARATORS).map { it.trim() }.filter { it.isNotEmpty() }
        tokens.forEach { t ->
            CardNames.didYouMean(t, names)?.let { fix ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Nothing is called \"$t\". ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Did you mean $fix?",
                        Modifier.clickable { onText(text.replaceFirst(t, fix)) }.padding(vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/**
 * Pick a binder for a card, or name a new one. With [askHave], also asks whether you have the card
 * or want it (wanted cards sit greyed in the binder).
 */
@Composable
fun FolderPickerDialog(
    title: String, binders: List<Binder>, askHave: Boolean,
    onDismiss: () -> Unit,
    /** Offers "No binder" too, when given. */
    onNone: (() -> Unit)? = null,
    onPick: (binderId: Long?, newName: String?, wanted: Boolean) -> Unit,
) {
    var wanted by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (askHave) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToonChip(selected = !wanted, onClick = { wanted = false }, label = "I have it")
                    ToonChip(selected = wanted, onClick = { wanted = true }, label = "I want it")
                }
                if (binders.isEmpty()) Text("No binders yet. Make one below.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    binders.forEach { b ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(b.id, null, wanted) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(ShelfIcons.Binder, null, tint = BinderColors[b.color.mod(BinderColors.size)])
                            Text(b.name, style = MaterialTheme.typography.bodyLarge)
                        }
                        HorizontalDivider()
                    }
                }
                Text("New binder", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(newName, { newName = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Name") })
                    ToonButton(onClick = { onPick(null, newName.trim(), wanted) }, small = true, enabled = newName.isNotBlank()) { Text("Make") }
                }
            }
        },
        confirmButton = { onNone?.let { TextButton(onClick = it) { Text("No binder") } } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
