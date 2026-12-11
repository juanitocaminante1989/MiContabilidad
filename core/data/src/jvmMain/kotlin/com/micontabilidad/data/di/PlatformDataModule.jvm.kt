package com.micontabilidad.data.di

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.micontabilidad.data.db.AccountingDatabase
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File
import java.util.Properties

internal actual val platformDataModule: Module = module {
    single<SqlDriverFactory> {
        SqlDriverFactory {
            val dir = File(System.getProperty("user.home"), ".micontabilidad").apply { mkdirs() }
            JdbcSqliteDriver(
                url = "jdbc:sqlite:${File(dir, DATABASE_NAME).absolutePath}",
                properties = Properties(),
                schema = AccountingDatabase.Schema,
            )
        }
    }
}
