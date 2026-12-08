package com.matteogelsomini.biosecurityguide.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.matteogelsomini.biosecurityguide.ui.theme.GuideIcons

@Composable
fun CategoryScreen(state: AppState, categoryId: String) {
    val category = state.library.category(categoryId)
    val groups = remember(categoryId) { state.library.groupsIn(categoryId) }
    Column(Modifier.fillMaxSize()) {
        ScreenBar(title = category?.title.orEmpty(), onBack = { state.back() }) {
            IconButton(onClick = { state.focusSearch() }) { Icon(GuideIcons.Search, contentDescription = "Search") }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = ReadingWidth).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            ) {
                item(key = "intro") {
                    Column(Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
                        Text(category?.title.orEmpty(), style = MaterialTheme.typography.headlineMedium)
                        Text(
                            category?.description.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                groups.forEach { (group, topics) ->
                    item(key = "label-$group") { SectionLabel(group) }
                    item(key = "group-$group") {
                        RowGroup(topics) { topic ->
                            NavigationRow(
                                title = AnnotatedString(topic.title),
                                supporting = AnnotatedString(topic.summary),
                                onClick = { state.openTopic(topic.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}
