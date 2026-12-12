package com.micontabilidad.domain.model

/**
 * Tipo o categoría de un movimiento (Streaming, Supermercados, Casa...).
 * @param color color opcional en formato ARGB (0xAARRGGBB) para distinguirla en las listas.
 */
data class Category(
    val id: Long,
    val name: String,
    val color: Long? = null,
)

/** Errores de negocio al gestionar categorías. */
enum class CategoryError {
    EMPTY_NAME,
    DUPLICATE_NAME,
    NOT_FOUND,
    INVALID_REPLACEMENT,
}

class CategoryValidationException(val error: CategoryError) : IllegalArgumentException(error.name)
