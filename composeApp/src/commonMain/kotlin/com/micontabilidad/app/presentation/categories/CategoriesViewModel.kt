package com.micontabilidad.app.presentation.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.CategoryError
import com.micontabilidad.domain.model.CategoryValidationException
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.usecase.AddCategoryUseCase
import com.micontabilidad.domain.usecase.DeleteCategoryUseCase
import com.micontabilidad.domain.usecase.ObserveBudgetsUseCase
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import com.micontabilidad.domain.usecase.RemoveBudgetUseCase
import com.micontabilidad.domain.usecase.SetBudgetUseCase
import com.micontabilidad.domain.usecase.UpdateCategoryUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Una categoría con su presupuesto mensual, si lo tiene. */
data class CategoryItem(val category: Category, val budget: Money?)

sealed interface CategoriesError {
    data class Validation(val error: CategoryError) : CategoriesError
    data object InvalidAmount : CategoriesError
    data object Unexpected : CategoriesError
}

data class CategoriesUiState(
    val items: List<CategoryItem> = emptyList(),
    val error: CategoriesError? = null,
)

/** Alta, edición y borrado de categorías, y su presupuesto mensual. */
@Suppress("LongParameterList")
class CategoriesViewModel(
    private val ledgerId: Long,
    observeCategories: ObserveCategoriesUseCase,
    observeBudgets: ObserveBudgetsUseCase,
    private val addCategory: AddCategoryUseCase,
    private val updateCategory: UpdateCategoryUseCase,
    private val deleteCategory: DeleteCategoryUseCase,
    private val setBudget: SetBudgetUseCase,
    private val removeBudget: RemoveBudgetUseCase,
) : ViewModel() {

    private val error = MutableStateFlow<CategoriesError?>(null)

    val uiState: StateFlow<CategoriesUiState> = combine(observeCategories(), observeBudgets(ledgerId), error) { categories, budgets, error ->
        val limits = budgets.associate { it.categoryId to it.limit }
        CategoriesUiState(categories.map { CategoryItem(it, limits[it.id]) }, error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CategoriesUiState())

    fun onAdd(name: String, color: Long?) = run { addCategory(name, color).map { } }

    fun onUpdate(id: Long, name: String, color: Long?) = run { updateCategory(id, name, color) }

    fun onDelete(id: Long, reassignTo: Long) = run { deleteCategory(id, reassignTo) }

    /** Fija el límite mensual; un texto vacío quita el presupuesto. */
    fun onBudgetChange(categoryId: Long, text: String) {
        if (text.isBlank()) return run { runCatching { removeBudget(ledgerId, categoryId) } }
        val limit = MoneyFormat.parse(text)
        if (limit == null || !limit.isPositive) {
            error.value = CategoriesError.InvalidAmount
            return
        }
        run { setBudget(ledgerId, categoryId, limit) }
    }

    fun onErrorShown() {
        error.value = null
    }

    private fun run(action: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            error.value = null
            action().onFailure { failure ->
                error.value = (failure as? CategoryValidationException)?.let { CategoriesError.Validation(it.error) }
                    ?: CategoriesError.Unexpected
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
