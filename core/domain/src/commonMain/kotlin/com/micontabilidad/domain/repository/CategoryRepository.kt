package com.micontabilidad.domain.repository

import com.micontabilidad.domain.model.Category
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {

    fun observeCategories(): Flow<List<Category>>

    suspend fun add(name: String): Long
}
