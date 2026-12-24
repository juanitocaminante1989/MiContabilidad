package com.micontabilidad.domain.repository

import com.micontabilidad.domain.model.Ledger
import com.micontabilidad.domain.model.Money
import kotlinx.coroutines.flow.Flow

interface LedgerRepository {

    fun observeLedgers(): Flow<List<Ledger>>

    suspend fun add(name: String): Long

    suspend fun rename(id: Long, name: String)

    /** Borra la contabilidad con sus movimientos y presupuestos, de forma atómica. */
    suspend fun delete(id: Long)

    /** Saldo que el usuario indica como punto de partida de la previsión (0 si no hay). */
    fun observeStartingBalance(id: Long): Flow<Money>

    suspend fun setStartingBalance(id: Long, balance: Money)
}
