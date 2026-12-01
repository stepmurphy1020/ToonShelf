package com.splishsplash.toonshelf.ui.detail

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splishsplash.toonshelf.ToonShelfApp
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.TitleKeys
import com.splishsplash.toonshelf.data.labelFor
import com.splishsplash.toonshelf.ui.components.BackBar
import com.splishsplash.toonshelf.ui.components.CoverImage
import kotlinx.coroutines.launch

/** "Which title is this page for?": a page shared to ToonShelf becomes the link of the title you pick. */
@Composable
fun LinkPickScreen(onBack: () -> Unit, onSaved: (Long) -> Unit, onAddNew: () -> Unit = {}) {
    val c = (LocalContext.current.applicationContext as ToonShelfApp).container
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val link by c.sharedLink.collectAsState()
    val all by c.repository.comics.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    // Comics first (that's where links are read), what you're reading at the top, then by last update.
    val shown = all.filter { it.kind == MediaKind.COMIC || it.kind.isWatch }
        .filter { query.isBlank() || TitleKeys.normalize(it.title).contains(TitleKeys.normalize(query)) || it.altTitles.any { a -> a.contains(query, true) } }
        .sortedWith(compareBy<com.splishsplash.toonshelf.data.Comic> { it.kind != MediaKind.COMIC }
            .thenBy { if (it.status == ReadStatus.READING || it.status == ReadStatus.PLAN_TO_READ) 0 else 1 }
            .thenByDescending { it.updatedAt })
        .take(200)
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { BackBar("Save this link to…", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(link.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // Not on your shelf yet: add it, filled in from the page (title, link, the chapter you're on).
            com.splishsplash.toonshelf.ui.components.ToonButton(onClick = {
                val l = link ?: return@ToonButton
                c.offerDraft(com.splishsplash.toonshelf.data.SharedLink.draft(c.sharedLinkTitle, l))
                c.linkHandled()
                onAddNew()
            }, modifier = Modifier.fillMaxWidth(), kind = com.splishsplash.toonshelf.ui.components.ButtonKind.OUTLINED) {
                Text("+ Add it as a new title" + (c.sharedLinkTitle?.let { ": $it" } ?: ""), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, shape = CircleShape, placeholder = { Text("Or find it on your shelf") })
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(shown, key = { it.id }) { comic ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            val l = link ?: return@clickable
                            scope.launch {
                                val (updated, ch) = com.splishsplash.toonshelf.data.SharedLink.apply(comic, l)
                                c.repository.update(updated)
                                c.linkHandled()
                                Toast.makeText(
                                    context, "Saved as the link for ${comic.title}" + (ch?.let { " · ${comic.kind.unit} ${com.splishsplash.toonshelf.data.formatNumber(it)}" } ?: ""),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onSaved(comic.id)
                            }
                        }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CoverImage(comic.title, comic.coverUri, width = 40.dp, initialsSize = 12)
                        Column(Modifier.weight(1f)) {
                            Text(comic.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(comic.status.labelFor(comic.kind), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}
