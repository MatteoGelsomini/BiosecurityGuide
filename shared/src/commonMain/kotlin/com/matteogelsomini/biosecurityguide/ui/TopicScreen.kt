package com.matteogelsomini.biosecurityguide.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.matteogelsomini.biosecurityguide.data.Block
import com.matteogelsomini.biosecurityguide.data.Source
import com.matteogelsomini.biosecurityguide.data.Topic
import com.matteogelsomini.biosecurityguide.data.parseMarkdown
import com.matteogelsomini.biosecurityguide.data.stripInline
import com.matteogelsomini.biosecurityguide.platform.Platform
import com.matteogelsomini.biosecurityguide.ui.theme.GuideIcons
import com.matteogelsomini.biosecurityguide.ui.theme.overline
import kotlinx.coroutines.launch

/** Number of list items rendered before the first content block. */
private const val HEADER_ITEMS = 1

@Composable
fun TopicScreen(state: AppState, page: Screen.TopicPage) {
    val topic = state.library.topic(page.id)
    if (topic == null) {
        Column(Modifier.fillMaxSize()) {
            ScreenBar("Not found", onBack = { state.back() })
            EmptyState(GuideIcons.Document, "This page is not in this edition", "It may have been renamed or removed in an update.")
        }
        return
    }
    val blocks = remember(topic.id) { parseMarkdown(topic.body) }
    val headings = remember(blocks) {
        blocks.mapIndexedNotNull { index, block -> (block as? Block.Heading)?.let { index to it } }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = remember(topic.id, page.terms) {
        RichTextContext(
            terms = page.terms,
            topicExists = { state.library.topic(it) != null },
            onLink = { target ->
                if (target.startsWith("topic:")) state.openTopic(target.removePrefix("topic:").substringBefore('#'))
                else Platform.openUrl(target)
            },
        )
    }

    LaunchedEffect(topic.id) { state.store.addRecent(topic.id) }

    // Arriving from a search hit: jump to the matching section, once.
    var jumped by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!jumped && page.blockIndex >= 0) listState.scrollToItem(HEADER_ITEMS + page.blockIndex)
        jumped = true
    }

    fun jumpTo(blockIndex: Int) {
        scope.launch { listState.animateScrollToItem(HEADER_ITEMS + blockIndex) }
    }

    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val sideContents = maxWidth >= 1080.dp && headings.size > 2
            Column {
                ScreenBar(
                    title = state.library.category(topic.category)?.title.orEmpty(),
                    onBack = { state.back() },
                ) {
                    if (!sideContents && headings.size > 2) ContentsMenu(headings, ::jumpTo)
                    val saved = state.store.isBookmarked(topic.id)
                    IconButton(onClick = { state.store.toggleBookmark(topic.id) }) {
                        Icon(
                            if (saved) GuideIcons.BookmarkFilled else GuideIcons.Bookmark,
                            contentDescription = if (saved) "Remove from saved" else "Save this page",
                            tint = if (saved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { state.focusSearch() }) { Icon(GuideIcons.Search, contentDescription = "Search") }
                }
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center) {
                    TopicBody(state, topic, blocks, context, listState, Modifier.widthIn(max = ReadingWidth).weight(1f, fill = false).fillMaxHeight())
                    if (sideContents) {
                        SideContents(headings, listState, ::jumpTo, Modifier.width(260.dp).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicBody(
    state: AppState,
    topic: Topic,
    blocks: List<Block>,
    context: RichTextContext,
    listState: LazyListState,
    modifier: Modifier,
) {
    SelectionContainer(modifier) {
        LazyColumn(state = listState, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp)) {
            item(key = "header") {
                Column(Modifier.padding(top = 8.dp, bottom = 8.dp)) {
                    Text(topic.group.uppercase(), style = MaterialTheme.typography.overline, color = MaterialTheme.colorScheme.secondary)
                    Text(topic.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 6.dp))
                    Text(
                        topic.summary,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    topic.sources.firstOrNull()?.let { source ->
                        val more = if (topic.sources.size > 1) " + ${topic.sources.size - 1} more" else ""
                        Text(
                            listOf(shortPublisher(source.publisher), source.edition).filter { it.isNotBlank() }.joinToString(" · ") + more,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp).clip(MaterialTheme.shapes.extraSmall)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            itemsIndexed(blocks, key = { index, _ -> index }) { _, block -> BlockView(block, context) }

            item(key = "sources") {
                Column {
                    SectionLabel("Sources", Modifier.padding(top = 16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        topic.sources.forEach { SourceCard(it) }
                    }
                    Text(
                        "This page explains the source in plain English. It is not legal advice and may be out of date: check the current official version before relying on it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
            val related = topic.related.mapNotNull(state.library::topic)
            if (related.isNotEmpty()) {
                item(key = "related") {
                    Column {
                        SectionLabel("Related")
                        RowGroup(related) { other ->
                            NavigationRow(
                                title = AnnotatedString(other.title),
                                supporting = AnnotatedString(other.summary),
                                onClick = { state.openTopic(other.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SourceCard(source: Source, modifier: Modifier = Modifier, footer: String? = null) {
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(source.title, style = MaterialTheme.typography.titleSmall)
        Text(
            listOf(source.publisher, source.edition).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Licence: ${source.licence}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (footer != null) {
            Text(footer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (source.url.startsWith("http")) {
            Row(
                Modifier.padding(top = 4.dp).clip(MaterialTheme.shapes.extraSmall)
                    .clickable(role = Role.Button) { Platform.openUrl(source.url) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Open the official site", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Icon(GuideIcons.External, contentDescription = "opens in your browser", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 2.dp).width(16.dp))
            }
        }
    }
}

@Composable
private fun ContentsMenu(headings: List<Pair<Int, Block.Heading>>, onJump: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(GuideIcons.Contents, contentDescription = "On this page") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.widthIn(min = 240.dp, max = 340.dp)) {
            headings.forEach { (index, heading) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stripInline(heading.text),
                            style = if (heading.level <= 2) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = if (heading.level <= 2) 0.dp else 14.dp),
                        )
                    },
                    onClick = { open = false; onJump(index) },
                )
            }
        }
    }
}

@Composable
private fun SideContents(
    headings: List<Pair<Int, Block.Heading>>,
    listState: LazyListState,
    onJump: (Int) -> Unit,
    modifier: Modifier,
) {
    // The section being read is the last heading at or above the top of the viewport.
    val firstVisible = listState.firstVisibleItemIndex - HEADER_ITEMS
    val active = headings.lastOrNull { it.first <= firstVisible }?.first ?: headings.first().first
    Column(modifier.padding(start = 8.dp, end = 16.dp, top = 8.dp).verticalScroll(rememberScrollState())) {
        Text("ON THIS PAGE", style = MaterialTheme.typography.overline, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp, bottom = 8.dp))
        headings.forEach { (index, heading) ->
            val selected = index == active
            Text(
                stripInline(heading.text),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else null,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraSmall)
                    .clickable(role = Role.Button) { onJump(index) }
                    .padding(start = if (heading.level <= 2) 12.dp else 24.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            )
        }
        Spacer(Modifier.padding(bottom = 24.dp))
    }
}

private fun shortPublisher(publisher: String): String = when {
    publisher.contains("Agriculture", ignoreCase = true) -> "DAFF"
    publisher.contains("Border Force", ignoreCase = true) -> "ABF"
    publisher.contains("Customs Service", ignoreCase = true) -> "Australian Customs Service"
    else -> publisher
}
