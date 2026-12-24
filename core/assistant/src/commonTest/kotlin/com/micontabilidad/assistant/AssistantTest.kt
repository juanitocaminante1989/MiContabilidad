package com.micontabilidad.assistant

import com.micontabilidad.domain.model.AppLanguage
import com.micontabilidad.assistant.conversation.AskAssistantUseCase
import com.micontabilidad.assistant.llm.UnavailableLanguageModel
import com.micontabilidad.assistant.model.AssistantError
import com.micontabilidad.assistant.model.AssistantException
import com.micontabilidad.assistant.model.ChatMessage
import com.micontabilidad.assistant.model.ModelReply
import com.micontabilidad.assistant.proposal.AppliedProposal
import com.micontabilidad.assistant.proposal.ApplyProposalUseCase
import com.micontabilidad.assistant.proposal.AssistantProposal
import com.micontabilidad.assistant.proposal.MovementChanges
import com.micontabilidad.assistant.proposal.UndoAppliedProposalUseCase
import com.micontabilidad.assistant.tool.CategoriesTool
import com.micontabilidad.assistant.tool.ForecastTool
import com.micontabilidad.assistant.tool.MonthSummaryTool
import com.micontabilidad.assistant.tool.ProposeMovementEditTool
import com.micontabilidad.assistant.tool.ProposeNewMovementTool
import com.micontabilidad.assistant.tool.SearchMovementsTool
import com.micontabilidad.assistant.tool.ToolRegistry
import com.micontabilidad.assistant.tool.YearSummaryTool
import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.ChangeAmountFromDateUseCase
import com.micontabilidad.domain.usecase.GetMovementUseCase
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import com.micontabilidad.domain.usecase.ObserveForecastUseCase
import com.micontabilidad.domain.usecase.ObserveMonthSummaryUseCase
import com.micontabilidad.domain.usecase.ObserveYearSummaryUseCase
import com.micontabilidad.domain.usecase.SaveMovementUseCase
import com.micontabilidad.domain.usecase.StopRecurrenceUseCase
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssistantTest {

    private val today = LocalDate(2027, 3, 15)
    private val dateProvider = DateProvider { today }
    private val netflix = movement(id = 1, title = "Netflix", amount = euros(10))
    private val salary = movement(id = 2, title = "Nómina", type = MovementType.INCOME, amount = euros(2000), categoryId = 2)
    private val dinner = movement(
        id = 3,
        title = "Cena",
        start = LocalDate(2027, 3, 2),
        recurrence = Recurrence.None,
        amount = euros(40),
        categoryId = 3,
    )
    private val movements = InMemoryMovementRepository(listOf(netflix, salary, dinner))
    private val categories = InMemoryCategoryRepository()
    private val observeCategories = ObserveCategoriesUseCase(categories)
    private val monthSummary = ObserveMonthSummaryUseCase(movements, categories, InMemoryBudgetRepository())
    private val save = SaveMovementUseCase(movements, categories)
    private val apply = ApplyProposalUseCase(
        save,
        ChangeAmountFromDateUseCase(movements),
        StopRecurrenceUseCase(movements),
        movements,
    )
    private val tools = ToolRegistry(
        listOf(
            MonthSummaryTool(1, monthSummary),
            YearSummaryTool(1, ObserveYearSummaryUseCase(movements, categories)),
            SearchMovementsTool(1, monthSummary),
            ForecastTool(1, ObserveForecastUseCase(movements, InMemoryLedgerRepository(), dateProvider)),
            CategoriesTool(observeCategories),
            ProposeNewMovementTool(1, observeCategories, dateProvider),
            ProposeMovementEditTool(1, GetMovementUseCase(movements), observeCategories, dateProvider),
        ),
    )

    private fun ask(model: ScriptedLanguageModel) = AskAssistantUseCase(model, { tools }, dateProvider)

    private fun ChatMessage.ToolResult.field(name: String) = content.jsonObject[name]?.jsonPrimitive?.content

    @Test
    fun readToolResultsAreSentBackToTheModelWithDomainTotals() = runTest {
        val model = ScriptedLanguageModel(
            toolCall("resumen_mes", args("mes" to "2027-03")),
            ModelReply.Text("Este mes has gastado 50 €."),
        )

        val turn = ask(model)(1, emptyList(), "¿Cuánto he gastado?").getOrThrow()

        assertEquals("Este mes has gastado 50 €.", turn.reply)
        val result = turn.newMessages.filterIsInstance<ChatMessage.ToolResult>().single()
        assertEquals("50.00", result.field("gastos_eur"))
        assertEquals("2000.00", result.field("ingresos_eur"))
        // La segunda petición al modelo ya incluye el resultado de la herramienta.
        assertTrue(model.requests[1].messages.any { it is ChatMessage.ToolResult })
        assertTrue(model.requests[0].systemPrompt.contains("2027-03-15"))
        assertTrue(turn.proposals.isEmpty())
    }

    @Test
    fun searchReturnsMovementIdsForLaterEdits() = runTest {
        val model = ScriptedLanguageModel(toolCall("buscar_movimientos", args("mes" to "2027-03", "texto" to "netflix")), ModelReply.Text("ok"))

        val result = ask(model)(1, emptyList(), "netflix").getOrThrow().newMessages
            .filterIsInstance<ChatMessage.ToolResult>().single()

        val found = result.content.jsonObject["movimientos"]!!.jsonArray.single().jsonObject
        assertEquals("1", found["id"]!!.jsonPrimitive.content)
        assertEquals("10.00", found["importe_eur"]!!.jsonPrimitive.content)
    }

    @Test
    fun invalidArgumentsAndUnknownToolsAreReportedToTheModel() = runTest {
        val model = ScriptedLanguageModel(
            toolCall("resumen_mes", args("mes" to "marzo")),
            toolCall("borrar_todo"),
            ModelReply.Text("Lo siento"),
        )

        val results = ask(model)(1, emptyList(), "hola").getOrThrow().newMessages.filterIsInstance<ChatMessage.ToolResult>()

        assertTrue(results[0].field("error")!!.contains("AAAA-MM"))
        assertTrue(results[1].field("error")!!.contains("no existe"))
    }

    @Test
    fun newMovementIsOnlyProposedNeverSaved() = runTest {
        val model = ScriptedLanguageModel(
            toolCall(
                "proponer_alta",
                args("titulo" to "Mercadona", "tipo" to "gasto", "importe" to "34,50", "categoria_id" to 3, "fecha" to "2027-03-14"),
            ),
            ModelReply.Text("Revisa la propuesta."),
        )

        val turn = ask(model)(1, emptyList(), "Ayer gasté 34,50 en Mercadona").getOrThrow()

        val proposal = assertIs<AssistantProposal.NewMovement>(turn.proposals.single())
        assertEquals("Mercadona", proposal.input.title)
        assertEquals(euros(34) + com.micontabilidad.domain.model.Money(50), proposal.input.amount)
        assertEquals(LocalDate(2027, 3, 14), proposal.input.date)
        assertEquals(Recurrence.None, proposal.input.recurrence)
        assertEquals(MovementNature.VARIABLE, proposal.input.nature)
        assertEquals(3, movements.all.size)
    }

    @Test
    fun proposalWithUnknownCategoryIsRejected() = runTest {
        val model = ScriptedLanguageModel(
            toolCall("proponer_alta", args("titulo" to "X", "tipo" to "gasto", "importe" to "5", "categoria_id" to 99)),
            ModelReply.Text("ok"),
        )

        val turn = ask(model)(1, emptyList(), "x").getOrThrow()

        assertTrue(turn.proposals.isEmpty())
        assertTrue(turn.newMessages.filterIsInstance<ChatMessage.ToolResult>().single().field("error")!!.contains("categorias"))
    }

    @Test
    fun proposalsPerTurnAreLimited() = runTest {
        val call = toolCall("proponer_alta", args("titulo" to "Café", "tipo" to "gasto", "importe" to "2", "categoria_id" to 3))
        val model = ScriptedLanguageModel(call, call, call, call, ModelReply.Text("ok"))

        val turn = ask(model)(1, emptyList(), "cafés").getOrThrow()

        assertEquals(AskAssistantUseCase.MAX_PROPOSALS_PER_TURN, turn.proposals.size)
    }

    @Test
    fun endlessToolLoopsStop() = runTest {
        val result = ask(ScriptedLanguageModel())(1, emptyList(), "hola")

        assertEquals(AssistantError.TOO_MANY_STEPS, (result.exceptionOrNull() as AssistantException).error)
    }

    @Test
    fun unavailableModelFailsWithoutTouchingData() = runTest {
        val result = AskAssistantUseCase(UnavailableLanguageModel(), { tools }, dateProvider)(1, emptyList(), "hola")

        assertEquals(AssistantError.MODEL_UNAVAILABLE, (result.exceptionOrNull() as AssistantException).error)
    }

    @Test
    fun editOfRecurringAmountDefaultsToTodaySoPastMonthsKeepTheirAmount() = runTest {
        val tool = ProposeMovementEditTool(1, GetMovementUseCase(movements), observeCategories, dateProvider)

        val outcome = tool.execute(args("movimiento_id" to 1, "importe" to "15.99"))

        val proposal = (outcome as com.micontabilidad.assistant.tool.ToolOutcome.Proposed).proposal as AssistantProposal.EditMovement
        assertEquals(AmountChange(today, com.micontabilidad.domain.model.Money(1599)), proposal.changes.amountChange)
        assertEquals(netflix, proposal.before)
    }

    @Test
    fun editOfOneOffAmountCorrectsItsOnlyOccurrence() = runTest {
        val tool = ProposeMovementEditTool(1, GetMovementUseCase(movements), observeCategories, dateProvider)

        val outcome = tool.execute(args("movimiento_id" to 3, "importe" to "45"))

        val proposal = (outcome as com.micontabilidad.assistant.tool.ToolOutcome.Proposed).proposal as AssistantProposal.EditMovement
        assertEquals(LocalDate(2027, 3, 2), proposal.changes.amountChange?.effectiveFrom)
    }

    @Test
    fun appliedEditKeepsEarlierMonthsAndCanBeUndone() = runTest {
        val proposal = AssistantProposal.EditMovement(
            netflix,
            MovementChanges(title = "Netflix Premium", amountChange = AmountChange(LocalDate(2027, 4, 1), euros(18))),
        )

        val applied = apply(proposal).getOrThrow()

        val edited = movements.getMovement(1)!!
        assertEquals("Netflix Premium", edited.title)
        assertEquals(euros(10), edited.amountAt(LocalDate(2027, 3, 10)))
        assertEquals(euros(18), edited.amountAt(LocalDate(2027, 4, 10)))

        UndoAppliedProposalUseCase(movements)(applied).getOrThrow()
        assertEquals(netflix, movements.getMovement(1))
    }

    @Test
    fun failedEditIsRolledBackCompletely() = runTest {
        // Cambia el título y luego intenta dejar de repetir un movimiento puntual: debe fallar sin dejar nada a medias.
        val proposal = AssistantProposal.EditMovement(
            dinner,
            MovementChanges(title = "Cena cumpleaños", stopFrom = LocalDate(2027, 4, 1)),
        )

        val result = apply(proposal)

        assertEquals(MovementError.NOT_RECURRING, (result.exceptionOrNull() as MovementValidationException).error)
        assertEquals(dinner, movements.getMovement(3))
    }

    @Test
    fun appliedNewMovementCanBeUndone() = runTest {
        val proposal = AssistantProposal.NewMovement(
            com.micontabilidad.domain.usecase.MovementInput(
                ledgerId = 1,
                title = "Mercadona",
                type = MovementType.EXPENSE,
                nature = MovementNature.VARIABLE,
                categoryId = 3,
                date = today,
                recurrence = Recurrence.None,
                amount = euros(30),
            ),
        )

        val applied = assertIs<AppliedProposal.Created>(apply(proposal).getOrThrow())
        assertEquals("Mercadona", movements.getMovement(applied.movementId)?.title)

        UndoAppliedProposalUseCase(movements)(applied).getOrThrow()
        assertNull(movements.getMovement(applied.movementId))
    }

    @Test
    fun stopOnNonRecurringIsRejectedWhenProposing() = runTest {
        val tool = ProposeMovementEditTool(1, GetMovementUseCase(movements), observeCategories, dateProvider)

        val error = runCatching { tool.execute(args("movimiento_id" to 3, "dejar_de_repetir_desde" to "2027-04-01")) }

        assertIs<com.micontabilidad.assistant.tool.ToolArgumentException>(error.exceptionOrNull())
        assertIs<com.micontabilidad.assistant.tool.ToolArgumentException>(
            runCatching { tool.execute(args("movimiento_id" to 1)) }.exceptionOrNull(),
        )
        assertIs<com.micontabilidad.assistant.tool.ToolArgumentException>(
            runCatching { tool.execute(JsonObject(emptyMap())) }.exceptionOrNull(),
        )
    }

    @Test
    fun movementsFromAnotherLedgerCannotBeEdited() = runTest {
        val other = movement(id = 9, ledgerId = 2, title = "De otra contabilidad")
        movements.save(other)
        val model = ScriptedLanguageModel(
            toolCall("proponer_edicion", args("movimiento_id" to 9, "titulo" to "x")),
            ModelReply.Text("No lo encuentro"),
        )

        val turn = ask(model)(1, emptyList(), "cambia el movimiento 9").getOrThrow()

        assertTrue(turn.proposals.isEmpty())
        assertTrue(turn.newMessages.filterIsInstance<ChatMessage.ToolResult>().single().field("error") != null)
    }

    @Test
    fun theAssistantAnswersInTheAppLanguage() = runTest {
        val model = ScriptedLanguageModel(ModelReply.Text("ok"), ModelReply.Text("ok"))
        ask(model)(1, emptyList(), "hola").getOrThrow()
        ask(model)(1, emptyList(), "hi", AppLanguage.ENGLISH).getOrThrow()

        assertTrue("Respondes en español" in model.requests[0].systemPrompt)
        assertTrue("Respondes en inglés" in model.requests[1].systemPrompt)
    }
}
