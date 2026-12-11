package com.micontabilidad.domain.model

/** Tipo o categoría de un movimiento (Streaming, Supermercados, Casa...). */
data class Category(
    val id: Long,
    val name: String,
)
