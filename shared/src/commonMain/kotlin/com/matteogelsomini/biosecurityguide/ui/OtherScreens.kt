package com.matteogelsomini.biosecurityguide.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.matteogelsomini.biosecurityguide.data.SearchIndex
import com.matteogelsomini.biosecurityguide.data.TextSize
import com.matteogelsomini.biosecurityguide.data.ThemeMode
import com.matteogelsomini.biosecurityguide.ui.theme.GuideIcons

@Composable
private fun TabPage(title: String, onBack: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenBar(title, onBack)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { content() }
    }
}

@Composable
fun GlossaryScreen(state: AppState) {
    var filter by rememberSaveable { mutableStateOf("") }
    val entries = remember(filter) {
        val words = SearchIndex.tokenize(filter)
        if (words.isEmpty()) state.library.glossary
        else state.library.glossary.filter { entry ->
            val text = SearchIndex.normalize(entry.term + " " + entry.abbr)
            words.all { SearchIndex.findWord(text, it, 0) >= 0 }
        }
    }
    TabPage("Glossary") {
        LazyColumn(
            modifier = Modifier.widthIn(max = ReadingWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            stickyHeader(key = "filter") {
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(bottom = 10.dp)) {
                    SearchField(filter, { filter = it }, placeholder = "Filter ${state.library.glossary.size} terms", height = 48.dp)
                }
            }
            if (entries.isEmpty()) {
                item { EmptyState(GuideIcons.Glossary, "No matching term", "Check the spelling or try the full name instead of the acronym.") }
            }
            var letter = ' '
            entries.forEach { entry ->
                val initial = entry.term.firstOrNull()?.uppercaseChar()?.let { if (it.isLetter()) it else '#' } ?: '#'
                if (initial != letter) {
                    letter = initial
                    item(key = "letter-$initial") { SectionLabel(initial.toString(), Modifier.padding(start = 4.dp)) }
                }
                item(key = entry.term + "|" + entry.definition.hashCode()) {
                    GlossaryCard(entry, state, terms = emptyList(), modifier = Modifier.padding(bottom = 8.dp))
                }
            }
        }
    }
}

@Composable
fun SavedScreen(state: AppState) {
    val saved = state.store.bookmarks.mapNotNull(state.library::topic)
    val recents = state.store.recents.mapNotNull(state.library::topic)
    TabPage("Saved") {
        LazyColumn(
            modifier = Modifier.widthIn(max = ReadingWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            if (saved.isEmpty()) {
                item { EmptyState(GuideIcons.Bookmark, "Nothing saved yet", "Open a page and tap the bookmark to keep it here for quick access.") }
            } else {
                item { SectionLabel("Saved pages") }
                item {
                    RowGroup(saved) { topic ->
                        NavigationRow(
                            title = AnnotatedString(topic.title),
                            overline = state.library.category(topic.category)?.title,
                            supporting = AnnotatedString(topic.summary),
                            onClick = { state.openTopic(topic.id) },
                        )
                    }
                }
            }
            if (recents.isNotEmpty()) {
                item {
                    SectionLabel("Recently viewed") {
                        TextButton(onClick = { state.store.clearRecents() }) { Text("Clear") }
                    }
                }
                item {
                    RowGroup(recents) { topic ->
                        NavigationRow(
                            title = AnnotatedString(topic.title),
                            overline = state.library.category(topic.category)?.title,
                            onClick = { state.openTopic(topic.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(state: AppState, appVersion: String) {
    val library = state.library
    TabPage("About") {
        LazyColumn(
            modifier = Modifier.widthIn(max = ReadingWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            item {
                Column(Modifier.padding(horizontal = 4.dp)) {
                    Text("Biosecurity Guide", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "Version $appVersion · ${library.topics.size} pages · ${library.glossary.size} glossary terms",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        "Content assembled ${library.bundle.snapshotDate} · Source editions vary\nBuild ${library.bundle.commit.take(12)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            item { SectionLabel("Display") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Choice("Theme", ThemeMode.entries, state.store.theme, { it.label }, state.store::updateTheme)
                    Choice("Text size", TextSize.entries, state.store.textSize, { it.label }, state.store::updateTextSize)
                }
            }
            item { SectionLabel("Please read") }
            item {
                Notice(
                    "Biosecurity Guide is an independent, unofficial reference. It is not produced or endorsed by the Australian Government, " +
                        "the Department of Agriculture, Fisheries and Forestry or the Australian Border Force.",
                    "Each page explains an official document in plain English. It is not legal advice. Rules and document versions change: " +
                        "always check the current official document, and follow any direction given by a biosecurity or customs officer.",
                )
            }
            item { SectionLabel("Sources and licence") }
            item {
                Notice(
                    "Guide pages are adaptations and summaries of official material, with attribution and the original licence shown for each source. " +
                        "Source material retains its own copyright and licence, including any third-party exclusions.",
                    "Original guide text: © 2026 MatteoGelsomini, CC BY 4.0 (creativecommons.org/licenses/by/4.0/). " +
                        "Application code: MIT. No government endorsement is implied.",
                    "The guide and search work offline. Bookmarks, recent pages and display preferences are stored only on this device. " +
                        "There is no telemetry, account or background update check. Official website links open your browser and need internet access.",
                )
            }
            item { SectionLabel("Updates") }
            item {
                Notice(
                    "Close the app and install the newer version over your existing installation. Your saved pages and display preferences stay on this device. " +
                        "Do not uninstall the Android app first: uninstalling removes its local data. Android updates must be signed with the same key.",
                    "Content updates arrive with a new app version. An offline copy cannot confirm that a rule is still current; check the source edition shown on each page.",
                )
            }
            item {
                RowGroup(listOf(Unit), Modifier.padding(top = 10.dp)) {
                    NavigationRow(
                        title = AnnotatedString("All source documents"),
                        supporting = AnnotatedString("${library.sources.size} documents with their version, date and licence"),
                        onClick = { state.open(Screen.Sources) },
                        leading = GuideIcons.Document,
                    )
                }
            }
        }
    }
}

@Composable
private fun Notice(vararg paragraphs: String) {
    val shape = MaterialTheme.shapes.medium
    Column(
        Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        paragraphs.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun <T> Choice(label: String, options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp))
        val shape = MaterialTheme.shapes.small
        Row(
            Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    Modifier.weight(1f).clip(MaterialTheme.shapes.extraSmall)
                        .background(if (isSelected) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable(role = Role.RadioButton) { onSelect(option) }
                        .semantics { this.selected = isSelected }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text(option),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun SourcesScreen(state: AppState) {
    val sources = state.library.sources
    TabPage("Source documents", onBack = { state.back() }) {
        LazyColumn(
            modifier = Modifier.widthIn(max = ReadingWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    "Every page in the guide is based on one or more of these documents. The edition shown is the one the page was written from.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                )
            }
            items(sources, key = { it.first.identity }) { (source, topics) ->
                SourceCard(source, footer = if (topics.size == 1) "Used by 1 page" else "Used by ${topics.size} pages")
            }
        }
    }
}
