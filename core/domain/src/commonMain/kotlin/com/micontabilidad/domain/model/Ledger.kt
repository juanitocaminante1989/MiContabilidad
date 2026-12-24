package com.micontabilidad.domain.model

/** Una contabilidad independiente: tiene sus movimientos, presupuestos y saldo de partida. */
data class Ledger(val id: Long, val name: String)

/** Errores de negocio al gestionar contabilidades. */
enum class LedgerError {
    EMPTY_NAME,
    DUPLICATE_NAME,
    NOT_FOUND,
}

class LedgerValidationException(val error: LedgerError) : IllegalArgumentException(error.name)
