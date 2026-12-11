package com.micontabilidad.app.presentation.month

import com.micontabilidad.domain.model.MonthSummary
import kotlinx.datetime.YearMonth

data class MonthUiState(
    val month: YearMonth,
    val isCurrentMonth: Boolean,
    val summary: MonthSummary? = null,
) {
    val isLoading: Boolean get() = summary == null
}
