package com.micontabilidad.domain.repository

import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Money
import kotlinx.coroutines.flow.Flow

interface BudgetRepository {

    fun observeBudgets(): Flow<List<Budget>>

    /** Crea o sustituye el presupuesto de la categoría. */
    suspend fun set(categoryId: Long, limit: Money)

    suspend fun remove(categoryId: Long)
}
