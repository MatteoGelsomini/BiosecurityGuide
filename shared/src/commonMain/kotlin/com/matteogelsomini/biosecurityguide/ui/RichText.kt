package com.matteogelsomini.biosecurityguide.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.matteogelsomini.biosecurityguide.data.Block
import com.matteogelsomini.biosecurityguide.data.CalloutKind
import com.matteogelsomini.biosecurityguide.data.Inline
import com.matteogelsomini.biosecurityguide.data.ListItem
import com.matteogelsomini.biosecurityguide.data.SearchIndex
import com.matteogelsomini.biosecurityguide.data.parseInline
import com.matteogelsomini.biosecurityguide.ui.theme.LocalGuideColors
import com.matteogelsomini.biosecurityguide.ui.theme.overline

/** What rich text needs to know to resolve links and highlight search terms. */
@Immutable
class RichTextContext(
    val terms: List<String>,
    val topicExists: (String) -> Boolean,
    val onLink: (String) -> Unit,
)

/** Marks every word in [text] that starts with one of the search [terms]. */
fun highlight(text: String, terms: List<String>, color: Color, base: SpanStyle? = null): AnnotatedString = buildAnnotatedString {
    append(text)
    if (base != null) addStyle(base, 0, text.length)
    if (terms.isEmpty()) return@buildAnnotatedString
    val normalized = SearchIndex.normalize(text)
    for (term in terms) {
        var index = SearchIndex.findWord(normalized, term, 0)
        while (index >= 0) {
            addStyle(SpanStyle(background = color), index, index + term.length)
            index = SearchIndex.findWord(normalized, term, index + term.length)
        }
    }
}

@Composable
fun inlineText(source: String, context: RichTextContext): AnnotatedString {
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBackground = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlightColor = LocalGuideColors.current.highlight
    return remember(source, context, linkColor, highlightColor) {
        buildAnnotatedString {
            fun appendText(part: Inline.Text) {
                val style = SpanStyle(
                    fontWeight = if (part.bold) FontWeight.SemiBold else null,
                    fontStyle = if (part.italic) FontStyle.Italic else null,
                    fontFamily = if (part.code) FontFamily.Monospace else null,
                    background = if (part.code) codeBackground else Color.Unspecified,
                    fontSize = if (part.code) 0.92.em else androidx.compose.ui.unit.TextUnit.Unspecified,
                )
                append(highlight(part.text, context.terms, highlightColor, style))
            }
            for (part in parseInline(source)) {
                when (part) {
                    is Inline.Text -> appendText(part)
                    is Inline.Link -> {
                        val target = part.target
                        val isTopic = target.startsWith("topic:")
                        val topicId = target.removePrefix("topic:").substringBefore('#')
                        val isWeb = target.startsWith("https://") || target.startsWith("http://")
                        if ((isTopic && context.topicExists(topicId)) || isWeb) {
                            val styles = TextLinkStyles(
                                style = SpanStyle(color = linkColor, fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline),
                            )
                            withLink(LinkAnnotation.Clickable(tag = target, styles = styles) { context.onLink(target) }) {
                                part.content.forEach(::appendText)
                                if (isWeb) withStyle(SpanStyle(textDecoration = TextDecoration.None)) { append(" ↗") }
                            }
                        } else {
                            // A link to a page that is not in this edition reads as plain text.
                            part.content.forEach(::appendText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BlockView(block: Block, context: RichTextContext, modifier: Modifier = Modifier) {
    when (block) {
        is Block.Heading -> Text(
            text = inlineText(block.text, context),
            style = if (block.level <= 2) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = modifier.padding(top = if (block.level <= 2) 28.dp else 18.dp, bottom = 4.dp),
        )

        is Block.Paragraph -> Text(
            text = inlineText(block.text, context),
            style = MaterialTheme.typography.bodyLarge,
            modifier = modifier.padding(vertical = 6.dp),
        )

        is Block.ListBlock -> Column(modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            block.items.forEachIndexed { index, item -> ListRow(item, block.ordered, index, nested = false, context) }
        }

        is Block.Table -> TableView(block, context, modifier.padding(vertical = 10.dp))

        is Block.Callout -> CalloutView(block, context, modifier.padding(vertical = 10.dp))
    }
}

@Composable
private fun ListRow(item: ListItem, ordered: Boolean, index: Int, nested: Boolean, context: RichTextContext) {
    Column {
        Row {
            val marker = when {
                item.number != null -> "${item.number}."
                ordered -> "${index + 1}."
                nested -> "–"
                else -> "•"
            }
            Text(
                text = marker,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (item.number != null || ordered) FontWeight.SemiBold else FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(if (item.number != null || ordered) 30.dp else 20.dp),
            )
            Text(inlineText(item.text, context), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
        if (item.children.isNotEmpty()) {
            Column(Modifier.padding(start = 22.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                item.children.forEachIndexed { childIndex, child -> ListRow(child, child.number != null, childIndex, nested = true, context) }
            }
        }
    }
}

@Composable
private fun CalloutView(callout: Block.Callout, context: RichTextContext, modifier: Modifier) {
    val colors = LocalGuideColors.current
    val (container, accent) = when (callout.kind) {
        CalloutKind.Note -> colors.noteContainer to colors.noteAccent
        CalloutKind.Important -> colors.importantContainer to colors.importantAccent
        CalloutKind.Tip -> colors.tipContainer to colors.tipAccent
        CalloutKind.Example -> colors.exampleContainer to colors.exampleAccent
    }
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(MaterialTheme.shapes.small).background(container),
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
        Column(Modifier.padding(start = 14.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
            Text(callout.kind.label.uppercase(), style = MaterialTheme.typography.overline, color = accent)
            callout.blocks.forEach { BlockView(it, context) }
        }
    }
}

@Composable
private fun TableView(table: Block.Table, context: RichTextContext, modifier: Modifier) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    val shape = MaterialTheme.shapes.small
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = table.header.size
        val stacked = columns >= 3 && maxWidth < 520.dp
        if (stacked) {
            // On a phone, a wide table reads better as one card per row.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                table.rows.forEach { row ->
                    Column(
                        Modifier.fillMaxWidth().clip(shape).border(1.dp, outline, shape)
                            .background(MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEachIndexed { index, cell ->
                            if (cell.isNotBlank()) {
                                if (index == 0) {
                                    Text(inlineText(cell, context), style = MaterialTheme.typography.titleSmall)
                                } else {
                                    Column {
                                        Text(
                                            inlineText(table.header.getOrElse(index) { "" }, context).text.uppercase(),
                                            style = MaterialTheme.typography.overline,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(inlineText(cell, context), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Label–value tables give the label column less room.
            val weights = if (columns == 2) listOf(0.36f, 0.64f) else List(columns) { 1f }
            Column(Modifier.clip(shape).border(1.dp, outline, shape).background(MaterialTheme.colorScheme.surface)) {
                if (table.header.any { it.isNotBlank() }) {
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
                        table.header.forEachIndexed { index, cell ->
                            Text(
                                inlineText(cell, context),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(weights[index]).padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
                table.rows.forEach { row ->
                    HorizontalDivider(color = outline)
                    Row(Modifier.fillMaxWidth()) {
                        row.forEachIndexed { index, cell ->
                            Text(
                                inlineText(cell, context),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (index == 0 && columns == 2) FontWeight.SemiBold else null,
                                modifier = Modifier.weight(weights[index]).padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
