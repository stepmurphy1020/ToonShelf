@file:OptIn(ExperimentalMaterial3Api::class)

package com.splishsplash.toonshelf.ui.duplicates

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
import androidx.compose.material3.RadioButton
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.splishsplash.toonshelf.data.TitleKeys
import com.splishsplash.toonshelf.data.findDuplicateGroups
import com.splishsplash.toonshelf.data.groupSignature
import com.splishsplash.toonshelf.data.progressLabel
import com.splishsplash.toonshelf.ui.components.CoverImage
import com.splishsplash.toonshelf.ui.components.ScorePill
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

class DuplicatesViewModel(private val c: AppContainer) : ViewModel() {
    val groups: StateFlow<List<List<Comic>>?> = combine(c.repository.comics, c.prefs.dismissedGroups) { all, dismissed ->
        findDuplicateGroups(all).filter { groupSignature(it) !in dismissed }
            .map { g -> g.sortedWith(compareBy({ it.addedAt }, { it.id })) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun merge(group: List<Comic>, keepId: Long) = viewModelScope.launch {
        c.repository.merge(keepId, group.map { it.id }.filter { it != keepId })
    }

    fun keepBoth(group: List<Comic>) = c.prefs.dismissGroup(groupSignature(group))
}

@Composable
fun DuplicatesScreen(vm: DuplicatesViewModel, onBack: () -> Unit) {
    val groups by vm.groups.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("Possible duplicates") },
            )
        },
    ) { pad ->
        val list = groups ?: return@Scaffold
        if (list.isEmpty()) {
            Text(
                "No duplicates — every title on your shelf is unique.",
                Modifier.fillMaxWidth().padding(pad).padding(32.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(list, key = { groupSignature(it) }) { group -> GroupCard(group, vm) }
        }
    }
}

@Composable
private fun GroupCard(group: List<Comic>, vm: DuplicatesViewModel) {
    var keep by remember(group) { mutableLongStateOf(group.first().id) }
    val shared = remember(group) {
        val counts = group.flatMap { TitleKeys.keys(it) }.groupingBy { it }.eachCount()
        group.flatMap { listOf(it.title) + it.altTitles }.firstOrNull { t -> TitleKeys.keyOf(t)?.let { (counts[it] ?: 0) > 1 } == true }
    }
    ToonCard {
        Column(Modifier.padding(12.dp)) {
            Text(
                shared?.let { "Share the title “$it”" } ?: "Same online entry",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
            group.forEach { c ->
                Surface(onClick = { keep = c.id }, shape = RoundedCornerShape(Radii.button), color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = keep == c.id, onClick = { keep = c.id })
                        CoverImage(c.title, c.coverUri, width = 40.dp, initialsSize = 12)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(c.progressLabel(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        ScorePill(c.score)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Merging keeps the selected title, the highest chapter and every alternate title and review.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToonButton(onClick = { vm.keepBoth(group) }, Modifier.weight(1f), kind = ButtonKind.OUTLINED) { Text("Keep both") }
                ToonButton(onClick = { vm.merge(group, keep) }, Modifier.weight(1f)) { Text("Merge") }
            }
        }
    }
}
