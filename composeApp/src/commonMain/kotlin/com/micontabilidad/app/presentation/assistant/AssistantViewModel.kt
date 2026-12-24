package com.micontabilidad.app.presentation.assistant

import kotlinx.coroutines.flow.first
import com.micontabilidad.domain.usecase.ObserveAppSettingsUseCase
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.micontabilidad.assistant.conversation.AskAssistantUseCase
import com.micontabilidad.assistant.llm.ModelInstaller
import com.micontabilidad.assistant.model.AssistantError
import com.micontabilidad.assistant.model.AssistantException
import com.micontabilidad.assistant.model.ChatMessage
import com.micontabilidad.assistant.proposal.AppliedProposal
import com.micontabilidad.assistant.proposal.ApplyProposalUseCase
import com.micontabilidad.assistant.proposal.UndoAppliedProposalUseCase
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Conversación con el asistente local. Las propuestas de alta o edición quedan pendientes hasta que el
 * usuario las confirma; tras aplicar una, se puede deshacer.
 */
class AssistantViewModel(
    private val ledgerId: Long,
    private val modelInstaller: ModelInstaller,
    private val askAssistant: AskAssistantUseCase,
    private val applyProposal: ApplyProposalUseCase,
    private val undoAppliedProposal: UndoAppliedProposalUseCase,
    observeCategories: ObserveCategoriesUseCase,
    private val observeSettings: ObserveAppSettingsUseCase,
) : ViewModel() {

    private val state = MutableStateFlow(AssistantUiState())

    /** Historial completo que se envía al modelo, incluidas las llamadas a herramientas. */
    private var history: List<ChatMessage> = emptyList()
    private var lastApplied: AppliedProposal? = null
    private var nextProposalId = 1L

    val uiState: StateFlow<AssistantUiState> = combine(
        state,
        modelInstaller.availability,
        observeCategories(),
    ) { state, availability, categories ->
        state.copy(availability = availability, categoryNames = categories.associate { it.id to it.name })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AssistantUiState())

    fun onInstallModel() {
        viewModelScope.launch { runCatching { modelInstaller.install() }.onFailure { showError(it) } }
    }

    fun onSend(text: String) {
        if (text.isBlank() || state.value.isThinking) return
        state.update {
            it.copy(conversation = it.conversation + ConversationItem.User(text.trim()), isThinking = true, error = null)
        }
        viewModelScope.launch {
            askAssistant(ledgerId, history, text, observeSettings().first().language)
                .onSuccess { turn ->
                    history = history + turn.newMessages
                    state.update { current ->
                        current.copy(
                            conversation = current.conversation + ConversationItem.Assistant(turn.reply),
                            proposals = current.proposals + turn.proposals.map { PendingProposal(nextProposalId++, it) },
                            isThinking = false,
                        )
                    }
                }
                .onFailure { error ->
                    state.update { it.copy(isThinking = false) }
                    showError(error)
                }
        }
    }

    fun onConfirmProposal(id: Long) {
        val pending = state.value.proposals.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            applyProposal(pending.proposal)
                .onSuccess { applied ->
                    lastApplied = applied
                    state.update { current -> current.copy(proposals = current.proposals - pending, canUndo = true) }
                }
                .onFailure { showError(it) }
        }
    }

    fun onRejectProposal(id: Long) = state.update { current ->
        current.copy(proposals = current.proposals.filterNot { it.id == id })
    }

    fun onUndo() {
        val applied = lastApplied ?: return
        viewModelScope.launch {
            undoAppliedProposal(applied)
                .onSuccess {
                    lastApplied = null
                    state.update { it.copy(canUndo = false) }
                }
                .onFailure { showError(it) }
        }
    }

    fun onErrorShown() = state.update { it.copy(error = null) }

    private fun showError(error: Throwable) = state.update {
        it.copy(
            error = when {
                error is MovementValidationException -> AssistantUiError.Validation(error.error)
                error is AssistantException -> when (error.error) {
                    AssistantError.MODEL_UNAVAILABLE -> AssistantUiError.ModelUnavailable
                    AssistantError.TOO_MANY_STEPS -> AssistantUiError.NoAnswer
                    AssistantError.METERED_NETWORK,
                    AssistantError.INSUFFICIENT_STORAGE,
                    AssistantError.DOWNLOAD_FAILED,
                    -> AssistantUiError.Installation(error.error)
                }
                else -> AssistantUiError.Unexpected
            },
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
