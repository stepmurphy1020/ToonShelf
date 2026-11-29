@file:OptIn(ExperimentalMaterial3Api::class)

package com.splishsplash.toonshelf.ui.suggestions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.isLinkedOnline
import com.splishsplash.toonshelf.online.Suggestion
import com.splishsplash.toonshelf.ui.components.CoverImage
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.Tag
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.ToonChip
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.Radii
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SuggestionsViewModel(private val c: AppContainer) : ViewModel() {
    val suggestions = c.enricher.suggestions
    val notFound: StateFlow<List<Comic>> = combine(c.enricher.notFound, c.repository.comics) { ids, all ->
        val byId = all.associateBy { it.id }
        ids.mapNotNull { byId[it] }.filter { !it.isLinkedOnline() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun accept(s: Suggestion) = viewModelScope.launch { c.enricher.accept(s) }
    fun reject(s: Suggestion) = c.enricher.reject(s)
}

@Composable
fun SuggestionsScreen(vm: SuggestionsViewModel, onBack: () -> Unit, onSearchManually: (Long) -> Unit) {
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val notFound by vm.notFound.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("Check suggested matches") },
            )
        },
    ) { pad ->
        if (suggestions.isEmpty() && notFound.isEmpty()) {
            Text(
                "Nothing to check. Run “Fill missing info online” from the menu to look up entries without covers.",
                Modifier.fillMaxWidth().padding(pad).padding(32.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (suggestions.isNotEmpty()) item {
                Text(
                    "These titles were close but not exact. Accept keeps the online title and your spelling as an alternate.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(suggestions, key = { "s${it.comicId}" }) { s ->
                ToonCard {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("You wrote", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(s.typedTitle, style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(10.dp))
                                Text(s.result.source.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(s.result.mainTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(s.result.type.label, s.result.year?.toString(), "${(s.similarity * 100).toInt()}% similar").joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            CoverImage(s.result.mainTitle, s.result.coverUrl, width = 64.dp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { vm.reject(s); onSearchManually(s.comicId) }) { Text("Search again") }
                            Spacer(Modifier.weight(1f))
                            ToonButton(onClick = { vm.reject(s) }, kind = ButtonKind.OUTLINED) { Text("Reject") }
                            ToonButton(onClick = { vm.accept(s) }) { Text("Accept") }
                        }
                    }
                }
            }
            if (notFound.isNotEmpty()) item {
                Text("Not found online", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
            }
            items(notFound, key = { "n${it.id}" }) { c ->
                ToonCard {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CoverImage(c.title, c.coverUri, width = 40.dp, initialsSize = 12)
                        Spacer(Modifier.width(12.dp))
                        Text(c.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = { onSearchManually(c.id) }) { Text("Search") }
                    }
                }
            }
        }
    }
}
