package com.micontabilidad.domain.repository

import com.micontabilidad.domain.model.Category
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {

    fun observeCategories(): Flow<List<Category>>

    suspend fun add(name: String, color: Long?): Long

    suspend fun update(id: Long, name: String, color: Long?)

    /** Borra la categoría; sus movimientos pasan a [reassignTo] y su presupuesto se elimina. */
    suspend fun delete(id: Long, reassignTo: Long)
}
