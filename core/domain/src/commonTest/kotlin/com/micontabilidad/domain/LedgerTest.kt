package com.micontabilidad.domain

import com.micontabilidad.domain.model.AppLanguage
import com.micontabilidad.domain.model.AppSettings
import com.micontabilidad.domain.model.LedgerError
import com.micontabilidad.domain.model.LedgerValidationException
import com.micontabilidad.domain.model.ThemeMode
import com.micontabilidad.domain.usecase.CreateLedgerUseCase
import com.micontabilidad.domain.usecase.DeleteLedgerUseCase
import com.micontabilidad.domain.usecase.GetMovementUseCase
import com.micontabilidad.domain.usecase.ObserveAppSettingsUseCase
import com.micontabilidad.domain.usecase.RenameLedgerUseCase
import com.micontabilidad.domain.usecase.SetLanguageUseCase
import com.micontabilidad.domain.usecase.SetNotificationsEnabledUseCase
import com.micontabilidad.domain.usecase.SetThemeModeUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LedgerTest {

    private val ledgers = InMemoryLedgerRepository()

    private fun Result<*>.ledgerError() = (exceptionOrNull() as LedgerValidationException).error

    @Test
    fun namesAreTrimmedAndMustBeUniqueAndNotEmpty() = runTest {
        val id = CreateLedgerUseCase(ledgers)("  Casa  ").getOrThrow()
        assertEquals("Casa", ledgers.items.value.first { it.id == id }.name)
        assertEquals(LedgerError.EMPTY_NAME, CreateLedgerUseCase(ledgers)("  ").ledgerError())
        assertEquals(LedgerError.DUPLICATE_NAME, CreateLedgerUseCase(ledgers)("casa").ledgerError())
        assertEquals(LedgerError.DUPLICATE_NAME, RenameLedgerUseCase(ledgers)(id, "personal").ledgerError())
        // Cambiar solo las mayúsculas del propio nombre está permitido.
        RenameLedgerUseCase(ledgers)(id, "CASA").getOrThrow()
    }

    @Test
    fun missingLedgersCannotBeRenamedOrDeleted() = runTest {
        assertEquals(LedgerError.NOT_FOUND, RenameLedgerUseCase(ledgers)(99, "x").ledgerError())
        assertEquals(LedgerError.NOT_FOUND, DeleteLedgerUseCase(ledgers)(99).ledgerError())
    }

    @Test
    fun aMovementIsNotVisibleFromAnotherLedger() = runTest {
        val movements = InMemoryMovementRepository()
        val id = movements.save(movement(id = 0, ledgerId = 1))
        assertNotNull(GetMovementUseCase(movements)(1, id))
        assertNull(GetMovementUseCase(movements)(2, id))
    }

    @Test
    fun settingsHaveDefaultsAndArePersisted() = runTest {
        val settings = InMemorySettingsRepository()
        assertEquals(AppSettings(), ObserveAppSettingsUseCase(settings)().first())

        SetLanguageUseCase(settings)(AppLanguage.ENGLISH)
        SetThemeModeUseCase(settings)(ThemeMode.DARK)
        SetNotificationsEnabledUseCase(settings)(false)

        assertEquals(
            AppSettings(AppLanguage.ENGLISH, ThemeMode.DARK, notificationsEnabled = false),
            ObserveAppSettingsUseCase(settings)().first(),
        )
    }
}
