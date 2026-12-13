package io.github.arroziqi.mistar.feature.history

import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.arroziqi.mistar.core.designsystem.component.ShapeThumbnail
import io.github.arroziqi.mistar.core.designsystem.theme.MistarColors
import io.github.arroziqi.mistar.core.designsystem.theme.ReadoutTextStyle

/** History list, or the detail of [selectedId] when one is open. */
@Composable
fun HistoryRoute(
    viewModel: HistoryViewModel,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selected = state.items.firstOrNull { it.id == selectedId }
    if (selected != null) {
        HistoryDetailScreen(
            item = selected,
            onBack = { onSelect(null) },
            onRename = { viewModel.rename(selected.id, it) },
            onDelete = {
                viewModel.delete(selected.id)
                onSelect(null)
            },
        )
    } else {
        HistoryListScreen(state, onOpen = onSelect, onBack = onBack)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryListScreen(state: HistoryUiState, onOpen: (String) -> Unit, onBack: () -> Unit) {
    Scaffold(
        containerColor = MistarColors.Ink,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
                navigationIcon = { BackButton(onBack) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MistarColors.Ink),
            )
        },
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator(color = MistarColors.Volt)
            }

            state.items.isEmpty() -> EmptyHistory(Modifier.padding(padding))
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.items, key = { it.id }) { item -> HistoryRow(item) { onOpen(item.id) } }
            }
        }
    }
}

@Composable
private fun HistoryRow(item: HistoryItem, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MistarColors.Graphite)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ShapeThumbnail(
            item.shape,
            item.closed,
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MistarColors.Slate),
        )
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(relativeTime(item.createdAtEpochMillis), style = MaterialTheme.typography.bodySmall, color = MistarColors.Mist)
        }
        Text(item.headline, style = MaterialTheme.typography.titleMedium, color = MistarColors.Volt)
    }
}

@Composable
private fun EmptyHistory(modifier: Modifier) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.Inbox, contentDescription = null, tint = MistarColors.Mist, modifier = Modifier.size(48.dp))
        Text(stringResource(R.string.history_empty_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.history_empty_body), color = MistarColors.Mist)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryDetailScreen(item: HistoryItem, onBack: () -> Unit, onRename: (String) -> Unit, onDelete: () -> Unit) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val factLabels = item.facts.map { factLabel(it) }

    Scaffold(
        containerColor = MistarColors.Ink,
        topBar = {
            TopAppBar(
                title = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    val subject = stringResource(R.string.history_share_subject, item.name)
                    IconButton(onClick = {
                        val body = buildString {
                            appendLine(item.name)
                            item.facts.forEachIndexed { i, fact -> appendLine("${factLabels[i]}: ${fact.value}") }
                        }
                        val send = Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, subject)
                            .putExtra(Intent.EXTRA_TEXT, body.trim())
                        context.startActivity(Intent.createChooser(send, null))
                    }) { Icon(Icons.Rounded.Share, stringResource(R.string.history_share)) }
                    IconButton(onClick = { renaming = true }) { Icon(Icons.Rounded.Edit, stringResource(R.string.history_rename)) }
                    IconButton(onClick = { deleting = true }) { Icon(Icons.Rounded.Delete, stringResource(R.string.history_delete)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MistarColors.Ink),
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            item {
                ShapeThumbnail(
                    item.shape,
                    item.closed,
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.4f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(MistarColors.Graphite)
                        .padding(24.dp),
                )
                Spacer(Modifier.size(20.dp))
                Text(item.headline, style = ReadoutTextStyle, color = MistarColors.Volt)
                Text(relativeTime(item.createdAtEpochMillis), color = MistarColors.Mist)
                Spacer(Modifier.size(12.dp))
            }
            items(item.facts.size) { i ->
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                    Text(factLabels[i], Modifier.weight(1f), color = MistarColors.Mist)
                    Text(item.facts[i].value, style = MaterialTheme.typography.titleMedium)
                }
                HorizontalDivider(color = MistarColors.Slate)
            }
        }
    }

    if (renaming) {
        var name by rememberSaveable { mutableStateOf(item.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(stringResource(R.string.history_rename)) },
            text = {
                OutlinedTextField(name, { name = it.take(60) }, label = { Text(stringResource(R.string.history_name)) }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(name)
                    renaming = false
                }) { Text(stringResource(R.string.history_save)) }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text(stringResource(R.string.history_cancel)) } },
        )
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.history_delete_title, item.name)) },
            text = { Text(stringResource(R.string.history_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    onDelete()
                }) { Text(stringResource(R.string.history_delete), color = MistarColors.Coral) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.history_cancel)) } },
        )
    }
}

@Composable
private fun factLabel(fact: Fact): String = when (fact.kind) {
    Fact.Kind.TOTAL -> stringResource(R.string.history_total)
    Fact.Kind.AREA -> stringResource(R.string.history_area)
    Fact.Kind.PERIMETER -> stringResource(R.string.history_perimeter)
    Fact.Kind.HEIGHT -> stringResource(R.string.history_height)
    Fact.Kind.SEGMENTS -> stringResource(R.string.history_segments)
    Fact.Kind.SEGMENT -> stringResource(R.string.history_segment, fact.index)
    Fact.Kind.EDGE -> stringResource(R.string.history_edge, fact.index)
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.history_back))
    }
}

private fun relativeTime(epochMillis: Long): String =
    DateUtils.getRelativeTimeSpanString(epochMillis, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
