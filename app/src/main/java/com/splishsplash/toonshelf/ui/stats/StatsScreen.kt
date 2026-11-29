@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.splishsplash.toonshelf.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ProfileStats
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.data.SectionStats
import com.splishsplash.toonshelf.data.formatNumber
import com.splishsplash.toonshelf.data.labelFor
import com.splishsplash.toonshelf.data.profileStats
import com.splishsplash.toonshelf.ui.components.ScorePill
import com.splishsplash.toonshelf.ui.components.ShelfTabs
import com.splishsplash.toonshelf.ui.components.StatusDot
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.theme.LocalStatusColors
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.TabularNums
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StatsUi(val name: String, val stats: ProfileStats, val comics: List<Comic>)

/** Your stats (live from the database) or a friend's (from their shelf file). */
class StatsViewModel(c: AppContainer, ownerId: String?) : ViewModel() {
    private val friendShelf = MutableStateFlow<StatsUi?>(null)

    val ui: StateFlow<StatsUi?> = if (ownerId == null) {
        c.repository.comics.map { all -> StatsUi("My", profileStats(all), all) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    } else {
        viewModelScope.launch {
            runCatching { c.friends.syncFollowed(ownerId) }
            runCatching { c.friends.load(ownerId) }.onSuccess { s -> friendShelf.value = StatsUi(s.ownerName + "'s", profileStats(s.comics), s.comics) }
        }
        friendShelf.filterNotNull().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
}

@Composable
fun StatsScreen(vm: StatsViewModel, onBack: () -> Unit, onOpenEntry: (Long) -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                    title = { Text("${ui?.name ?: ""} stats".trim(), style = MaterialTheme.typography.titleLarge) },
                )
                val s = ui?.stats
                ShelfTabs(
                    labels = Section.entries.map { "${it.label}  ${s?.of(it)?.entries ?: 0}" },
                    selected = tab, onSelect = { tab = it },
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp),
                )
            }
        },
    ) { pad ->
        val u = ui ?: return@Scaffold
        val section = Section.entries[tab]
        val st = u.stats.of(section)
        val reviews = u.comics.filter { it.kind.section == section && it.review.isNotBlank() }
            .sortedWith(compareByDescending<Comic> { it.score ?: -1.0 }.thenBy { it.title.lowercase() })
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { HeadlineTiles(st) }
            item { StatusCard(st) }
            item { TotalsCard(st) }
            item { ScoreCard(st) }
            if (st.topGenres.isNotEmpty()) item { GenresCard(st) }
            if (reviews.isNotEmpty()) item {
                Text("Reviews · ${reviews.size}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
            }
            items(reviews, key = { it.id }) { c ->
                ToonCard(Modifier.fillMaxWidth(), onClick = { onOpenEntry(c.id) }) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.width(8.dp))
                            ScorePill(c.score)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(c.review, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Three headline numbers, MAL-style. */
@Composable
internal fun HeadlineTiles(st: SectionStats) {
    val approx = if (st.estimatedEntries > 0) "≈ " else ""
    val tiles = if (st.section == Section.WATCH) listOf(
        approx + "%.1f".format(st.days) to "Days watched",
        (st.meanScore?.let { "%.2f".format(it) } ?: "–") to "Mean score",
        st.entries.toString() to "Entries",
    ) else listOf(
        formatNumber(st.units) to "Chapters read",
        (st.meanScore?.let { "%.2f".format(it) } ?: "–") to "Mean score",
        st.entries.toString() to "Entries",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.forEach { (value, label) ->
            ToonCard(Modifier.weight(1f)) {
                Column(Modifier.padding(vertical = 14.dp, horizontal = 10.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(value, style = MaterialTheme.typography.headlineSmall.merge(TabularNums), maxLines = 1)
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

/**
 * One stacked bar of statuses (2 dp gaps, rounded ends) with a labelled legend underneath, so the
 * counts never depend on telling the colours apart.
 */
@Composable
internal fun StatusCard(st: SectionStats) {
    val colors = LocalStatusColors.current
    val style = LocalToonStyle.current
    ToonCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Status", style = MaterialTheme.typography.titleSmall)
            val parts = ReadStatus.entries.map { it to (st.byStatus[it] ?: 0) }.filter { it.second > 0 }
            val description = parts.joinToString { (s, n) -> "${s.labelFor(st.section)} $n" }
            Row(
                Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .semantics { contentDescription = "Status breakdown: $description" },
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                parts.forEach { (s, n) ->
                    Box(Modifier.weight(n.toFloat()).fillMaxSize().background(colors.of(s)))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ReadStatus.entries.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(s, size = 10.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(s.labelFor(st.section), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.width(6.dp))
                        Text("${st.byStatus[s] ?: 0}", style = MaterialTheme.typography.bodyMedium.merge(TabularNums), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (style.outline != null) Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
internal fun TotalsCard(st: SectionStats) {
    val rows = buildList {
        if (st.section == Section.WATCH) {
            add("Episodes watched" to formatNumber(st.units))
            if ((st.byKind[MediaKind.MOVIE] ?: 0) > 0) add("Movies watched" to st.moviesWatched.toString())
            add("Watch time" to (if (st.estimatedEntries > 0) "≈ " else "") + duration(st.minutes))
            st.byKind.forEach { (k, n) -> if (n > 0) add(k.plural to n.toString()) }
        } else {
            add("Chapters read" to formatNumber(st.units))
            add("Reading time" to "≈ " + duration(st.minutes))
        }
        add("Completed" to st.completed.toString())
        add("Dropped" to st.dropped.toString())
        add("Reviews written" to st.reviews.toString())
    }
    ToonCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Totals", style = MaterialTheme.typography.titleSmall)
            rows.forEach { (label, value) ->
                Row {
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.bodyMedium.merge(TabularNums), fontWeight = FontWeight.SemiBold)
                }
            }
            if (st.section == Section.WATCH && st.estimatedEntries > 0) Text(
                "≈ ${st.estimatedEntries} ${if (st.estimatedEntries == 1) "title uses" else "titles use"} a typical episode length. " +
                    "Fill missing info online (⋮) fetches the real ones.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (st.section == Section.READ) Text(
                "Reading time assumes about 4 minutes a chapter.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Scores 10 → 1 as single-colour bars, each with its count; the most common score sets the scale. */
@Composable
internal fun ScoreCard(st: SectionStats) {
    val max = (st.scoreDistribution.values.maxOrNull() ?: 0).coerceAtLeast(1)
    ToonCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Scores", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text(
                    st.meanScore?.let { "Mean ★ ${"%.2f".format(it)} · ${st.scored} rated" } ?: "Nothing rated yet",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            (10 downTo 1).forEach { b ->
                val n = st.scoreDistribution[b] ?: 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$b", Modifier.widthIn(min = 22.dp), style = MaterialTheme.typography.labelLarge.merge(TabularNums))
                    Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        if (n > 0) Box(
                            Modifier.fillMaxWidth(n.toFloat() / max).height(10.dp).clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Text("$n", Modifier.widthIn(min = 34.dp).padding(start = 8.dp), style = MaterialTheme.typography.labelMedium.merge(TabularNums),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun GenresCard(st: SectionStats) {
    ToonCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Top genres", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                st.topGenres.forEach { (g, n) ->
                    Box(
                        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 5.dp)
                    ) { Text("$g · $n", style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
    }
}

/** "12 d 4 h", "5 h 20 m". */
private fun duration(minutes: Long): String {
    val d = minutes / 1440
    val h = (minutes % 1440) / 60
    val m = minutes % 60
    return when {
        d > 0 -> "$d d $h h"
        h > 0 -> "$h h $m m"
        else -> "$m m"
    }
}

