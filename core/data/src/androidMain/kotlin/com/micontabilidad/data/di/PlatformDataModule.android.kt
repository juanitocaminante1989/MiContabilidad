package com.micontabilidad.data.di

import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.micontabilidad.data.db.AccountingDatabase
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformDataModule: Module = module {
    single<SqlDriverFactory> {
        SqlDriverFactory { AndroidSqliteDriver(AccountingDatabase.Schema, get(), DATABASE_NAME) }
    }
}
