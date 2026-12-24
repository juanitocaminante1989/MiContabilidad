package com.micontabilidad.data.di

import com.micontabilidad.domain.repository.LedgerRepository
import com.micontabilidad.data.repository.SqlLedgerRepository
import app.cash.sqldelight.db.SqlDriver
import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.data.repository.SqlBackupRepository
import com.micontabilidad.data.repository.SqlBudgetRepository
import com.micontabilidad.data.repository.SqlCategoryRepository
import com.micontabilidad.data.repository.SqlMovementRepository
import com.micontabilidad.data.repository.SqlSettingsRepository
import com.micontabilidad.domain.repository.BackupRepository
import com.micontabilidad.domain.repository.BudgetRepository
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import com.micontabilidad.domain.repository.SettingsRepository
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
    single<BudgetRepository> { SqlBudgetRepository(get(), get(IoDispatcher)) }
    single<SettingsRepository> { SqlSettingsRepository(get(), get(IoDispatcher)) }
    single<LedgerRepository> { SqlLedgerRepository(get(), get(IoDispatcher)) }
    single<BackupRepository> { SqlBackupRepository(get(), get(IoDispatcher)) }
}

internal expect val platformDataModule: Module
