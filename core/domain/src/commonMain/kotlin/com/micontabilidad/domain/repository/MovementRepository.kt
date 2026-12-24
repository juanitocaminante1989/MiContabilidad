package com.micontabilidad.domain.repository

import com.micontabilidad.domain.model.Movement
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.YearMonth

/** Acceso a los movimientos persistidos. El dominio no conoce la tecnología de almacenamiento. */
interface MovementRepository {

    /** Movimientos de la contabilidad que pueden tener alguna ocurrencia entre los meses [from] y [to], ambos incluidos. */
    fun observeMovementsBetween(ledgerId: Long, from: YearMonth, to: YearMonth): Flow<List<Movement>>

    /** Movimientos que pueden tener alguna ocurrencia en [month]. */
    fun observeMovementsIn(ledgerId: Long, month: YearMonth): Flow<List<Movement>> =
        observeMovementsBetween(ledgerId, month, month)

    suspend fun getMovement(id: Long): Movement?

    /** Inserta o actualiza el movimiento completo (incluido su historial). Devuelve su id. */
    suspend fun save(movement: Movement): Long

    suspend fun delete(id: Long)
}
