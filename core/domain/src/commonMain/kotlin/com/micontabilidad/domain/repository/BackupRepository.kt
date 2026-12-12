package com.micontabilidad.domain.repository

import com.micontabilidad.domain.backup.BackupData

/** Lectura y sustitución atómica de todos los datos de la app. */
interface BackupRepository {

    suspend fun snapshot(): BackupData

    /** Borra los datos actuales y los sustituye por [data], todo en una única transacción. */
    suspend fun restore(data: BackupData)
}
