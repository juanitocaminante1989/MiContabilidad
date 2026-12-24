package com.micontabilidad.app

import com.micontabilidad.domain.usecase.ObserveAppSettingsUseCase
import app.cash.turbine.test
import com.micontabilidad.app.presentation.assistant.AssistantUiError
import com.micontabilidad.app.presentation.assistant.AssistantViewModel
import com.micontabilidad.app.presentation.assistant.ConversationItem
import com.micontabilidad.assistant.conversation.AskAssistantUseCase
import com.micontabilidad.assistant.llm.LocalLanguageModel
import com.micontabilidad.assistant.llm.ModelInstaller
import com.micontabilidad.assistant.llm.UnavailableLanguageModel
import com.micontabilidad.assistant.model.ModelAvailability
import com.micontabilidad.assistant.model.ModelReply
import com.micontabilidad.assistant.model.ToolCall
import com.micontabilidad.assistant.proposal.ApplyProposalUseCase
import com.micontabilidad.assistant.proposal.UndoAppliedProposalUseCase
import com.micontabilidad.assistant.tool.CategoriesTool
import com.micontabilidad.assistant.tool.ProposeNewMovementTool
import com.micontabilidad.assistant.tool.ToolRegistry
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.ChangeAmountFromDateUseCase
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import com.micontabilidad.domain.usecase.SaveMovementUseCase
import com.micontabilidad.domain.usecase.StopRecurrenceUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AssistantViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val dateProvider = DateProvider { LocalDate(2027, 3, 15) }
    private val movements = FakeMovementRepository()
    private val categories = FakeCategoryRepository()

    private class ReadyInstaller : ModelInstaller {
        override val availability: StateFlow<ModelAvailability> = MutableStateFlow(ModelAvailability.Ready)
        override suspend fun install() = Unit
    }

    private class Scripted(vararg replies: ModelReply) : LocalLanguageModel {
        private val pending = ArrayDeque(replies.toList())
        override suspend fun generate(request: com.micontabilidad.assistant.model.GenerationRequest) = pending.removeFirst()
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(model: LocalLanguageModel, installer: ModelInstaller = ReadyInstaller()): AssistantViewModel {
        val observeCategories = ObserveCategoriesUseCase(categories)
        val tools = ToolRegistry(listOf(CategoriesTool(observeCategories), ProposeNewMovementTool(1, observeCategories, dateProvider)))
        return AssistantViewModel(
            ledgerId = 1,
            modelInstaller = installer,
            askAssistant = AskAssistantUseCase(model, { tools }, dateProvider),
            applyProposal = ApplyProposalUseCase(
                SaveMovementUseCase(movements, categories),
                ChangeAmountFromDateUseCase(movements),
                StopRecurrenceUseCase(movements),
                movements,
            ),
            undoAppliedProposal = UndoAppliedProposalUseCase(movements),
            observeCategories = observeCategories,
            observeSettings = ObserveAppSettingsUseCase(FakeSettingsRepository()),
        )
    }

    private val proposeCoffee = ModelReply.ToolCalls(
        listOf(
            ToolCall(
                "1",
                "proponer_alta",
                JsonObject(
                    mapOf(
                        "titulo" to JsonPrimitive("Café"),
                        "tipo" to JsonPrimitive("gasto"),
                        "importe" to JsonPrimitive("2,50"),
                        "categoria_id" to JsonPrimitive(3),
                    ),
                ),
            ),
        ),
    )

    @Test
    fun proposalIsSavedOnlyAfterConfirmationAndCanBeUndone() = runTest(dispatcher) {
        val viewModel = viewModel(Scripted(proposeCoffee, ModelReply.Text("Revisa la propuesta")))
        viewModel.uiState.test {
            awaitItem()
            viewModel.onSend("Un café de 2,50")
            advanceUntilIdle()
            val afterReply = expectMostRecentItem()
            assertEquals(ConversationItem.Assistant("Revisa la propuesta"), afterReply.conversation.last())
            assertEquals(1, afterReply.proposals.size)
            assertTrue(movements.items.value.isEmpty())

            viewModel.onConfirmProposal(afterReply.proposals.single().id)
            advanceUntilIdle()
            val afterConfirm = expectMostRecentItem()
            assertTrue(afterConfirm.proposals.isEmpty())
            assertTrue(afterConfirm.canUndo)
            assertEquals("Café", movements.items.value.values.single().title)

            viewModel.onUndo()
            advanceUntilIdle()
            assertFalse(expectMostRecentItem().canUndo)
            assertTrue(movements.items.value.isEmpty())
        }
    }

    @Test
    fun rejectedProposalIsDiscarded() = runTest(dispatcher) {
        val viewModel = viewModel(Scripted(proposeCoffee, ModelReply.Text("ok")))
        viewModel.uiState.test {
            awaitItem()
            viewModel.onSend("café")
            advanceUntilIdle()
            viewModel.onRejectProposal(expectMostRecentItem().proposals.single().id)
            assertTrue(awaitItem().proposals.isEmpty())
            assertTrue(movements.items.value.isEmpty())
        }
    }

    @Test
    fun withoutEngineTheAssistantIsUnavailable() = runTest(dispatcher) {
        val engine = UnavailableLanguageModel()
        val viewModel = viewModel(engine, engine)
        viewModel.uiState.test {
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertFalse(state.canSend)
            viewModel.onSend("hola")
            advanceUntilIdle()
            assertEquals(AssistantUiError.ModelUnavailable, expectMostRecentItem().error)
        }
    }

    @Test
    fun downloadErrorsAreShownAsInstallationErrors() = runTest(dispatcher) {
        val installer = object : ModelInstaller {
            override val availability: StateFlow<ModelAvailability> =
                MutableStateFlow(ModelAvailability.Downloadable(2_588_147_712L))
            override suspend fun install() =
                throw com.micontabilidad.assistant.model.AssistantException(
                    com.micontabilidad.assistant.model.AssistantError.METERED_NETWORK,
                )
        }
        val viewModel = viewModel(Scripted(), installer)
        viewModel.uiState.test {
            awaitItem()
            viewModel.onInstallModel()
            advanceUntilIdle()
            assertEquals(
                AssistantUiError.Installation(com.micontabilidad.assistant.model.AssistantError.METERED_NETWORK),
                expectMostRecentItem().error,
            )
        }
    }

    @Test
    fun categoryNamesAreExposedForProposalCards() = runTest(dispatcher) {
        val viewModel = viewModel(Scripted())
        viewModel.uiState.test {
            advanceUntilIdle()
            assertEquals("Otros", expectMostRecentItem().categoryNames[3])
        }
    }
}
