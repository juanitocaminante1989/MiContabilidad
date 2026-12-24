package com.micontabilidad.app.presentation.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.ChangeAmountFromDateUseCase
import com.micontabilidad.domain.usecase.DeleteMovementUseCase
import com.micontabilidad.domain.usecase.GetMovementUseCase
import com.micontabilidad.domain.usecase.MovementInput
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import com.micontabilidad.domain.usecase.SaveMovementUseCase
import com.micontabilidad.domain.usecase.StopRecurrenceUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * Alta y edición de un movimiento.
 * @param movementId movimiento a editar, o `null` para crear uno nuevo.
 * @param initialDate fecha propuesta para un movimiento nuevo (p. ej. un día del mes que se está viendo).
 */
@Suppress("LongParameterList")
class MovementEditorViewModel(
    private val ledgerId: Long,
    private val movementId: Long?,
    initialDate: LocalDate?,
    dateProvider: DateProvider,
    private val getMovement: GetMovementUseCase,
    private val observeCategories: ObserveCategoriesUseCase,
    private val saveMovement: SaveMovementUseCase,
    private val changeAmountFromDate: ChangeAmountFromDateUseCase,
    private val deleteMovement: DeleteMovementUseCase,
    private val stopRecurrence: StopRecurrenceUseCase,
) : ViewModel() {

    private val today = dateProvider.today()
    private val startDate = initialDate ?: today

    private val _uiState = MutableStateFlow(
        MovementEditorUiState(
            movementId = movementId,
            isLoading = movementId != null,
            date = startDate,
            amountChange = AmountChangeForm(from = startDate),
            stopFrom = startDate,
        ),
    )
    val uiState: StateFlow<MovementEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeCategories().collect { categories ->
                _uiState.update { state ->
                    state.copy(categories = categories, categoryId = state.categoryId ?: categories.firstOrNull()?.id)
                }
            }
        }
        movementId?.let(::load)
    }

    private fun load(id: Long) = viewModelScope.launch {
        val movement = getMovement(ledgerId, id)
        if (movement == null) {
            _uiState.update { it.copy(isLoading = false, isFinished = true) }
            return@launch
        }
        _uiState.update { it.fillWith(movement) }
    }

    fun onTitleChange(value: String) = _uiState.update { it.copy(title = value, error = null) }

    fun onAmountChange(value: String) = _uiState.update { it.copy(amountText = value, error = null) }

    fun onTypeChange(value: MovementType) = _uiState.update { it.copy(type = value) }

    fun onNatureChange(value: MovementNature) = _uiState.update { it.copy(nature = value) }

    fun onCategoryChange(id: Long) = _uiState.update { it.copy(categoryId = id, error = null) }

    fun onDateChange(value: LocalDate) = _uiState.update { it.copy(date = value, error = null) }

    /** Atajo para el interruptor "se repite": mensual si se activa, sin repetición si se desactiva. */
    fun onRecurringChange(value: Boolean) =
        onFrequencyChange(if (value) RecurrenceFrequency.MONTHLY else RecurrenceFrequency.NONE)

    fun onFrequencyChange(value: RecurrenceFrequency) = _uiState.update {
        it.copy(frequency = value, endDate = if (value == RecurrenceFrequency.NONE) null else it.endDate, error = null)
    }

    fun onIntervalChange(value: String) = _uiState.update { it.copy(intervalText = value.filter(Char::isDigit).take(3), error = null) }

    fun onStopFromChange(value: LocalDate) = _uiState.update { it.copy(stopFrom = value) }

    fun onEndDateChange(value: LocalDate?) = _uiState.update { it.copy(endDate = value, error = null) }

    fun onAmountChangeDateChange(value: LocalDate) =
        _uiState.update { it.copy(amountChange = it.amountChange.copy(from = value)) }

    fun onAmountChangeAmountChange(value: String) =
        _uiState.update { it.copy(amountChange = it.amountChange.copy(amountText = value), error = null) }

    fun onSave() {
        val state = _uiState.value
        val amount = MoneyFormat.parse(state.amountText)
            ?: return _uiState.update { it.copy(error = EditorError.InvalidAmount) }
        val categoryId = state.categoryId
            ?: return _uiState.update { it.copy(error = EditorError.MissingCategory) }
        val recurrence = state.toRecurrence()
            ?: return _uiState.update { it.copy(error = EditorError.InvalidInterval) }
        val input = MovementInput(
            id = state.movementId,
            ledgerId = ledgerId,
            title = state.title,
            type = state.type,
            nature = state.nature,
            categoryId = categoryId,
            date = state.date,
            recurrence = recurrence,
            amount = amount,
        )
        runAction { saveMovement(input).map { } }
    }

    /** Aplica el nuevo importe desde la fecha indicada y recarga el historial. */
    fun onApplyAmountChange() {
        val id = movementId ?: return
        val form = _uiState.value.amountChange
        val amount = MoneyFormat.parse(form.amountText)
            ?: return _uiState.update { it.copy(error = EditorError.InvalidAmount) }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            changeAmountFromDate(id, form.from, amount)
                .onSuccess {
                    val movement = getMovement(ledgerId, id)
                    _uiState.update { state ->
                        val refreshed = movement?.let { state.copy(amountHistory = it.amountHistory) } ?: state
                        refreshed.copy(isSaving = false, amountChange = AmountChangeForm(from = form.from))
                    }
                }
                .onFailure { error -> _uiState.update { it.copy(isSaving = false, error = error.toEditorError()) } }
        }
    }

    /** Termina la repetición en la fecha elegida y recarga el movimiento con su nueva fecha de fin. */
    fun onStopRecurrence() {
        val id = movementId ?: return
        val from = _uiState.value.stopFrom
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            stopRecurrence(id, from)
                .onSuccess {
                    val movement = getMovement(ledgerId, id)
                    _uiState.update { state ->
                        movement?.let { state.fillWith(it).copy(isSaving = false, categories = state.categories) }
                            ?: state.copy(isSaving = false)
                    }
                }
                .onFailure { error -> _uiState.update { it.copy(isSaving = false, error = error.toEditorError()) } }
        }
    }

    fun onDelete() {
        val id = movementId ?: return
        runAction { runCatching { deleteMovement(id) } }
    }

    fun onErrorShown() = _uiState.update { it.copy(error = null) }

    private fun runAction(action: suspend () -> Result<Unit>) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            action()
                .onSuccess { _uiState.update { it.copy(isSaving = false, isFinished = true) } }
                .onFailure { error -> _uiState.update { it.copy(isSaving = false, error = error.toEditorError()) } }
        }
    }

    private fun MovementEditorUiState.fillWith(movement: Movement): MovementEditorUiState {
        val (frequency, interval) = movement.recurrence.toFrequency()
        return copy(
            isLoading = false,
            title = movement.title,
            amountText = MoneyFormat.toInput(movement.amountHistory.first().amount),
            type = movement.type,
            nature = movement.nature,
            categoryId = movement.categoryId,
            date = movement.startDate,
            frequency = frequency,
            intervalText = interval?.toString() ?: intervalText,
            endDate = (movement.recurrence as? Recurrence.Repeating)?.until,
            amountHistory = movement.amountHistory,
            amountChange = AmountChangeForm(from = maxOf(today, movement.startDate)),
            stopFrom = maxOf(today, movement.startDate.plus(1, DateTimeUnit.DAY)),
        )
    }

    private fun Throwable.toEditorError(): EditorError =
        (this as? MovementValidationException)?.let { EditorError.Validation(it.error) } ?: EditorError.Unexpected
}
