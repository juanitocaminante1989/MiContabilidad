package com.micontabilidad.domain.model

/** Criterios para filtrar las ocurrencias de un mes. Los criterios vacíos no filtran. */
data class MovementFilter(
    val query: String = "",
    val type: MovementType? = null,
    val nature: MovementNature? = null,
    val categoryId: Long? = null,
) {
    val isActive: Boolean
        get() = query.isNotBlank() || type != null || nature != null || categoryId != null

    fun matches(occurrence: MovementOccurrence): Boolean =
        (type == null || occurrence.type == type) &&
            (nature == null || occurrence.nature == nature) &&
            (categoryId == null || occurrence.category?.id == categoryId) &&
            matchesQuery(occurrence)

    private fun matchesQuery(occurrence: MovementOccurrence): Boolean {
        val needle = query.trim().fold()
        if (needle.isEmpty()) return true
        return occurrence.title.fold().contains(needle) ||
            occurrence.category?.name?.fold()?.contains(needle) == true
    }

    private fun String.fold(): String = lowercase().map { ACCENTS[it] ?: it }.joinToString("")

    private companion object {
        val ACCENTS = mapOf('á' to 'a', 'é' to 'e', 'í' to 'i', 'ó' to 'o', 'ú' to 'u', 'ü' to 'u')
    }
}
