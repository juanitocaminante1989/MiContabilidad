package com.micontabilidad.domain.repository

import com.micontabilidad.domain.backup.BackupData

/** Lectura y sustitución atómica de los datos de una contabilidad. */
interface BackupRepository {

    suspend fun snapshot(ledgerId: Long): BackupData

    /**
     * Sustituye movimientos, presupuestos y saldo de la contabilidad por los de [data], en una única
     * transacción. Las categorías son comunes: se emparejan por nombre y solo se añaden las que falten.
     */
    suspend fun restore(ledgerId: Long, data: BackupData)
}
