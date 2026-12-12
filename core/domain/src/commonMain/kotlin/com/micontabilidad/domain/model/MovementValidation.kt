package com.micontabilidad.domain.model

/** Errores de negocio al guardar un movimiento. */
enum class MovementError {
    EMPTY_TITLE,
    NON_POSITIVE_AMOUNT,
    END_BEFORE_START,
    NOT_FOUND,
    NOT_RECURRING,
    CATEGORY_NOT_FOUND,
}

class MovementValidationException(val error: MovementError) : IllegalArgumentException(error.name)
