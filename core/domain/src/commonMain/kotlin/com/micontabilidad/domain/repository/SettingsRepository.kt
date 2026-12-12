package com.micontabilidad.domain.repository

import kotlinx.coroutines.flow.Flow

/** Preferencias sencillas clave-valor de la app. */
interface SettingsRepository {

    fun observe(key: String): Flow<String?>

    suspend fun put(key: String, value: String)

    suspend fun remove(key: String)
}
