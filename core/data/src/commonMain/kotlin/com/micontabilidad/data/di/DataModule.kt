package com.micontabilidad.data.di

import app.cash.sqldelight.db.SqlDriver
import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.data.repository.SqlCategoryRepository
import com.micontabilidad.data.repository.SqlMovementRepository
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Crea el driver SQL propio de cada plataforma. */
fun interface SqlDriverFactory {
    fun create(): SqlDriver
}

internal const val DATABASE_NAME = "micontabilidad.db"
private val IoDispatcher = named("io")

/** Módulo de datos. Cada plataforma aporta su [SqlDriverFactory] mediante [platformDataModule]. */
val dataModule: Module = module {
    includes(platformDataModule)
    single<CoroutineDispatcher>(IoDispatcher) { Dispatchers.IO }
    single { AccountingDatabase(get<SqlDriverFactory>().create()) }
    single<MovementRepository> { SqlMovementRepository(get(), get(IoDispatcher)) }
    single<CategoryRepository> { SqlCategoryRepository(get(), get(IoDispatcher)) }
}

internal expect val platformDataModule: Module
