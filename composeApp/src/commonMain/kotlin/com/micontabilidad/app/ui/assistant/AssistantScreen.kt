package com.micontabilidad.app.ui.assistant

import org.koin.core.parameter.parametersOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.micontabilidad.app.presentation.assistant.AssistantUiError
import com.micontabilidad.app.presentation.assistant.AssistantUiState
import com.micontabilidad.app.presentation.assistant.AssistantViewModel
import com.micontabilidad.app.presentation.assistant.ConversationItem
import com.micontabilidad.app.presentation.assistant.PendingProposal
import com.micontabilidad.app.presentation.format.DateFormat
import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.app.resources.*
import com.micontabilidad.app.ui.editor.message
import com.micontabilidad.assistant.model.AssistantError
import com.micontabilidad.assistant.model.ModelAvailability
import com.micontabilidad.assistant.model.UnavailableReason
import com.micontabilidad.assistant.proposal.AssistantProposal
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Conecta la pantalla del asistente con su ViewModel. */
@Composable
fun AssistantRoute(
    ledgerId: Long,
    onBack: () -> Unit,
    viewModel: AssistantViewModel = koinViewModel(parameters = { parametersOf(ledgerId) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AssistantScreen(
        state = state,
        actions = AssistantActions(
            onBack = onBack,
            onInstallModel = viewModel::onInstallModel,
            onSend = viewModel::onSend,
            onConfirmProposal = viewModel::onConfirmProposal,
            onRejectProposal = viewModel::onRejectProposal,
            onUndo = viewModel::onUndo,
            onErrorShown = viewModel::onErrorShown,
        ),
    )
}

data class AssistantActions(
    val onBack: () -> Unit,
    val onInstallModel: () -> Unit,
    val onSend: (String) -> Unit,
    val onConfirmProposal: (Long) -> Unit,
    val onRejectProposal: (Long) -> Unit,
    val onUndo: () -> Unit,
    val onErrorShown: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(state: AssistantUiState, actions: AssistantActions) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        val error = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(getString(error.message()))
        actions.onErrorShown()
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.assistant_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            when (val availability = state.availability) {
                ModelAvailability.Ready -> Chat(state, actions)
                is ModelAvailability.Downloadable -> CenteredCard {
                    Text(stringResource(Res.string.assistant_download_intro, availability.sizeBytes.toGigabytes()))
                    Text(stringResource(Res.string.assistant_privacy), style = MaterialTheme.typography.bodySmall)
                    Button(onClick = actions.onInstallModel, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.assistant_download))
                    }
                }
                is ModelAvailability.Downloading -> CenteredCard {
                    val percent = ((availability.progress ?: 0f) * 100).toInt()
                    Text(stringResource(Res.string.assistant_downloading, percent.toString()))
                    val progress = availability.progress
                    if (progress == null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                    Text(stringResource(Res.string.assistant_downloading_hint), style = MaterialTheme.typography.bodySmall)
                }
                is ModelAvailability.Unavailable -> CenteredCard {
                    Text(stringResource(availability.reason.message()))
                }
            }
        }
    }
}

@Composable
private fun CenteredCard(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { content() }
        }
    }
}

@Composable
private fun Chat(state: AssistantUiState, actions: AssistantActions) {
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val itemCount = state.conversation.size + state.proposals.size + if (state.isThinking) 1 else 0
    LaunchedEffect(itemCount) {
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.conversation.isEmpty()) {
                item { EmptyChat(enabled = state.canSend, onSuggestion = actions.onSend) }
            }
            items(state.conversation) { message -> MessageBubble(message) }
            items(state.proposals, key = { it.id }) { pending ->
                ProposalCard(pending, state.categoryNames, actions)
            }
            if (state.isThinking) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(stringResource(Res.string.assistant_thinking), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        if (state.canUndo) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(Res.string.assistant_saved), modifier = Modifier.weight(1f))
                    TextButton(onClick = actions.onUndo) { Text(stringResource(Res.string.assistant_undo)) }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(stringResource(Res.string.assistant_input_hint)) },
                modifier = Modifier.weight(1f),
                maxLines = 4,
            )
            IconButton(
                onClick = {
                    actions.onSend(input)
                    input = ""
                },
                enabled = state.canSend && input.isNotBlank(),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, stringResource(Res.string.assistant_send))
            }
        }
    }
}

@Composable
private fun EmptyChat(enabled: Boolean, onSuggestion: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.assistant_empty))
        listOf(
            Res.string.assistant_suggestion_month,
            Res.string.assistant_suggestion_category,
            Res.string.assistant_suggestion_forecast,
        ).forEach { suggestion ->
            val text = stringResource(suggestion)
            SuggestionChip(onClick = { onSuggestion(text) }, label = { Text(text) }, enabled = enabled)
        }
        Text(
            stringResource(Res.string.assistant_privacy) + " " + stringResource(Res.string.assistant_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MessageBubble(message: ConversationItem) {
    val isUser = message is ConversationItem.User
    val text = when (message) {
        is ConversationItem.User -> message.text
        is ConversationItem.Assistant -> message.text
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Text(text, modifier = Modifier.padding(12.dp))
        }
    }
}

@Composable
private fun ProposalCard(pending: PendingProposal, categoryNames: Map<Long, String>, actions: AssistantActions) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when (val proposal = pending.proposal) {
                is AssistantProposal.NewMovement -> {
                    val input = proposal.input
                    Text(stringResource(Res.string.proposal_new_title), fontWeight = FontWeight.Bold)
                    Field(Res.string.proposal_title_field, input.title)
                    Field(
                        Res.string.proposal_type_field,
                        stringResource(
                            if (input.type == MovementType.INCOME) Res.string.proposal_type_income else Res.string.proposal_type_expense,
                        ),
                    )
                    Field(Res.string.proposal_amount_field, MoneyFormat.display(input.amount))
                    Field(Res.string.proposal_date_field, DateFormat.date(input.date))
                    Field(Res.string.proposal_category_field, categoryNames[input.categoryId].orEmpty())
                    Field(Res.string.proposal_repeat_field, recurrenceText(input.recurrence))
                }
                is AssistantProposal.EditMovement -> {
                    val before = proposal.before
                    val changes = proposal.changes
                    Text(stringResource(Res.string.proposal_edit_title, before.title), fontWeight = FontWeight.Bold)
                    changes.title?.let { Field(Res.string.proposal_title_field, "${before.title} → $it") }
                    changes.categoryId?.let {
                        Field(
                            Res.string.proposal_category_field,
                            "${categoryNames[before.categoryId].orEmpty()} → ${categoryNames[it].orEmpty()}",
                        )
                    }
                    changes.amountChange?.let { change ->
                        Field(
                            Res.string.proposal_amount_field,
                            stringResource(
                                Res.string.proposal_amount_from,
                                MoneyFormat.display(before.amountAt(change.effectiveFrom)),
                                MoneyFormat.display(change.amount),
                                DateFormat.date(change.effectiveFrom),
                            ),
                        )
                    }
                    changes.stopFrom?.let {
                        Text(stringResource(Res.string.proposal_stop_from, DateFormat.date(it)))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(onClick = { actions.onConfirmProposal(pending.id) }) { Text(stringResource(Res.string.proposal_confirm)) }
                OutlinedButton(onClick = { actions.onRejectProposal(pending.id) }) {
                    Text(stringResource(Res.string.proposal_reject))
                }
            }
        }
    }
}

@Composable
private fun Field(label: StringResource, value: String) {
    Row {
        Text("${stringResource(label)}: ", fontWeight = FontWeight.SemiBold)
        Text(value)
    }
}

@Composable
private fun recurrenceText(recurrence: Recurrence): String {
    val base = when (recurrence) {
        Recurrence.None -> stringResource(Res.string.rec_none)
        is Recurrence.Monthly -> stringResource(Res.string.rec_monthly)
        is Recurrence.EveryMonths -> stringResource(Res.string.rec_every_months, recurrence.months.toString())
        is Recurrence.Weekly -> stringResource(Res.string.rec_weekly, recurrence.weeks.toString())
    }
    val until = (recurrence as? Recurrence.Repeating)?.until ?: return base
    return base + " " + stringResource(Res.string.rec_until, DateFormat.date(until))
}

/** "2,6" para 2.588.147.712 bytes (GB decimales, un decimal). */
private fun Long.toGigabytes(): String {
    val tenths = (this + HALF_TENTH) / TENTH_GB
    return "${tenths / 10},${tenths % 10}"
}

private const val TENTH_GB = 100_000_000L
private const val HALF_TENTH = TENTH_GB / 2

private fun UnavailableReason.message(): StringResource = when (this) {
    UnavailableReason.NOT_IMPLEMENTED -> Res.string.assistant_unavailable_platform
    UnavailableReason.UNSUPPORTED_DEVICE -> Res.string.assistant_unavailable_device
    UnavailableReason.INSUFFICIENT_STORAGE -> Res.string.assistant_unavailable_storage
}

private fun AssistantUiError.message(): StringResource = when (this) {
    AssistantUiError.ModelUnavailable -> Res.string.assistant_error_unavailable
    AssistantUiError.NoAnswer -> Res.string.assistant_error_no_answer
    AssistantUiError.Unexpected -> Res.string.assistant_error_unexpected
    is AssistantUiError.Validation -> error.message()
    is AssistantUiError.Installation -> when (error) {
        AssistantError.METERED_NETWORK -> Res.string.assistant_error_metered
        AssistantError.INSUFFICIENT_STORAGE -> Res.string.assistant_error_storage
        else -> Res.string.assistant_error_download
    }
}
