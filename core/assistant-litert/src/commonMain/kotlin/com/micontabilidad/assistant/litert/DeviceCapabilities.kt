package com.micontabilidad.assistant.litert

import com.micontabilidad.assistant.model.UnavailableReason

/** Lo que cada plataforma sabe del dispositivo y de la red. */
interface DeviceCapabilities {

    /** Motivo por el que el modelo no puede funcionar aquí (poca RAM, arquitectura...), o `null` si puede. */
    fun unsupportedReason(): UnavailableReason?

    /** `true` si la red actual tiene límite de datos (datos móviles); la descarga se evita en ese caso. */
    fun isOnMeteredNetwork(): Boolean
}
