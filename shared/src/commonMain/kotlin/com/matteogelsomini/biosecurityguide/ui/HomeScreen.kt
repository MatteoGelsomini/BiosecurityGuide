package com.matteogelsomini.biosecurityguide.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.matteogelsomini.biosecurityguide.data.Category
import com.matteogelsomini.biosecurityguide.data.GlossaryEntry
import com.matteogelsomini.biosecurityguide.data.TopicHit
import com.matteogelsomini.biosecurityguide.ui.theme.GuideIcons
import com.matteogelsomini.biosecurityguide.ui.theme.LocalGuideColors
import com.matteogelsomini.biosecurityguide.ui.theme.overline

@Composable
fun HomeScreen(state: AppState, columns: Int) {
    val library = state.library
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    val highlightColor = LocalGuideColors.current.highlight

    LaunchedEffect(state.searchFocusRequest) {
        if (state.searchFocusRequest > 0) {
            listState.scrollToItem(0)
            runCatching { focusRequester.requestFocus() }
        }
    }
    // New results always start from the top.
    LaunchedEffect(state.results) {
        if (state.query.isNotBlank()) listState.scrollToItem(0)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = listState,
            modifier = Modifier.widthIn(max = if (columns > 1) 1040.dp else ReadingWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            if (state.query.isBlank()) {
                item(key = "masthead") {
                    Column(Modifier.padding(top = 28.dp, bottom = 18.dp, start = 4.dp, end = 4.dp)) {
                        Text("Biosecurity Guide", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Australian biosecurity and customs storage rules, in plain English.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            stickyHeader(key = "search") {
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = 10.dp)) {
                    SearchField(
                        value = state.query,
                        onValueChange = { state.query = it },
                        placeholder = "Search classes, topics and terms",
                        focusRequester = focusRequester,
                    )
                }
            }

            if (state.query.isBlank()) {
                item(key = "browse-label") { SectionLabel("Browse the guide") }
                items(library.categories.chunked(columns), key = { row -> row.first().id }) { row ->
                    Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { category ->
                            CategoryCard(category, library.topicsIn(category.id).size, Modifier.weight(1f)) {
                                state.open(Screen.CategoryPage(category.id))
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                val recents = state.store.recents.mapNotNull(library::topic).take(4)
                if (recents.isNotEmpty()) {
                    item(key = "recent-label") { SectionLabel("Recently viewed") }
                    item(key = "recents") {
                        RowGroup(recents) { topic ->
                            NavigationRow(
                                title = AnnotatedString(topic.title),
                                overline = library.category(topic.category)?.title,
                                onClick = { state.openTopic(topic.id) },
                                leading = GuideIcons.History,
                            )
                        }
                    }
                }
                item(key = "disclaimer") {
                    Text(
                        "Unofficial guide, not legal advice. Rules change: check the current official document before you rely on anything here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 28.dp, start = 4.dp, end = 4.dp),
                    )
                }
            } else {
                val results = state.results.takeIf { it.query == state.query }
                    ?: com.matteogelsomini.biosecurityguide.data.SearchResults.None
                if (state.searching || state.results.query != state.query) {
                    item(key = "search-progress") {
                        LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    }
                }
                if (results.isEmpty && !state.searching && results.query == state.query) {
                    item(key = "none") {
                        EmptyState(
                            GuideIcons.Search,
                            "Nothing found for “${state.query.trim()}”",
                            "Try fewer words, a class number such as 1.3, or an acronym such as BMSB.",
                        )
                    }
                }
                if (results.glossary.isNotEmpty()) {
                    item(key = "glossary-label") { SectionLabel("Glossary") }
                    items(results.glossary.take(3), key = { "g-" + it.term + it.definition.hashCode() }) { entry ->
                        GlossaryCard(entry, state, results.terms, Modifier.padding(bottom = 8.dp))
                    }
                }
                if (results.topics.isNotEmpty()) {
                    item(key = "topics-label") {
                        SectionLabel(if (results.topics.size == 1) "1 topic" else "${results.topics.size} topics")
                    }
                    item(key = "topics") {
                        RowGroup(results.topics) { hit -> HitRow(hit, state, results.terms, highlightColor) }
                    }
                }
            }
        }
    }
}

@Composable
private fun HitRow(hit: TopicHit, state: AppState, terms: List<String>, highlightColor: androidx.compose.ui.graphics.Color) {
    val category = state.library.category(hit.topic.category)?.title.orEmpty()
    val supporting = buildAnnotatedString {
        if (hit.sectionTitle != null) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) {
                append(highlight(hit.sectionTitle, terms, highlightColor))
            }
            append("  ·  ")
        }
        append(highlight(hit.snippet, terms, highlightColor))
    }
    NavigationRow(
        title = highlight(hit.topic.title, terms, highlightColor),
        overline = category,
        supporting = supporting,
        supportingLines = 3,
        onClick = { state.openTopic(hit.topic.id, hit.blockIndex, terms) },
    )
}

@Composable
private fun CategoryCard(category: Category, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier
            .heightIn(min = 104.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(GuideIcons.forCategory(category.icon), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(category.title, style = MaterialTheme.typography.titleMedium)
            Text(category.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(
                if (count == 1) "1 TOPIC" else "$count TOPICS",
                style = MaterialTheme.typography.overline,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun GlossaryCard(entry: GlossaryEntry, state: AppState, terms: List<String>, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.medium
    val highlightColor = LocalGuideColors.current.highlight
    Column(
        modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(highlight(entry.term, terms, highlightColor), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
            if (entry.abbr.isNotBlank()) {
                Text(
                    entry.abbr,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.clip(MaterialTheme.shapes.extraSmall).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Text(entry.definition, style = MaterialTheme.typography.bodyMedium)
        if (entry.source.isNotBlank()) {
            Text("Source: ${entry.source}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        entry.topics.mapNotNull(state.library::topic).take(3).forEach { topic ->
            Text(
                "→ ${topic.title}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(MaterialTheme.shapes.extraSmall).clickable(role = Role.Button) { state.openTopic(topic.id) }.padding(vertical = 4.dp),
            )
        }
    }
}
