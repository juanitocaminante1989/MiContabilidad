package com.micontabilidad.data.di

import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.micontabilidad.data.db.AccountingDatabase
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformDataModule: Module = module {
    single<SqlDriverFactory> {
        SqlDriverFactory { NativeSqliteDriver(AccountingDatabase.Schema, DATABASE_NAME) }
    }
}
