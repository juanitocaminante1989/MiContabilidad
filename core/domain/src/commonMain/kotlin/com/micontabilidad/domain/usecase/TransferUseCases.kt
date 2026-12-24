package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.backup.BackupCodec
import com.micontabilidad.domain.csv.BankCsvParser
import com.micontabilidad.domain.csv.Csv
import com.micontabilidad.domain.csv.CsvParseResult
import com.micontabilidad.domain.csv.ImportedRow
import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.repository.BackupRepository
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.coroutines.flow.first
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

/** Genera el JSON de la copia de seguridad de una contabilidad. */
class ExportBackupUseCase(private val repository: BackupRepository) {
    suspend operator fun invoke(ledgerId: Long): String = BackupCodec.encode(repository.snapshot(ledgerId))
}

/** Sustituye los datos de una contabilidad por los de una copia de seguridad. Si el archivo es inválido no cambia nada. */
class ImportBackupUseCase(private val repository: BackupRepository) {
    suspend operator fun invoke(ledgerId: Long, json: String): Result<BackupCounts> = runCatching {
        val data = BackupCodec.decode(json)
        repository.restore(ledgerId, data)
        BackupCounts(data.categories.size, data.movements.size)
    }
}

data class BackupCounts(val categories: Int, val movements: Int)

/** Exporta a CSV (separador `;`, importes con coma, listo para Excel) todas las apariciones de un año. */
class ExportCsvUseCase(private val observeYearSummary: ObserveYearSummaryUseCase) {

    suspend operator fun invoke(ledgerId: Long, year: Int): String {
        val summary = observeYearSummary(ledgerId, year).first()
        val header = listOf("Fecha", "Título", "Tipo", "Naturaleza", "Categoría", "Recurrente", "Importe")
        val rows = summary.months.flatMap { it.occurrences }.map { o ->
            val sign = if (o.type == MovementType.INCOME) "" else "-"
            listOf(
                o.date.toString(),
                o.title,
                if (o.type == MovementType.INCOME) "Ingreso" else "Gasto",
                if (o.nature == MovementNature.FIXED) "Fijo" else "Variable",
                o.category?.name.orEmpty(),
                if (o.isRecurring) "Sí" else "No",
                sign + formatPlain(o.amount.cents),
            )
        }
        return Csv.BOM + Csv.format(listOf(header) + rows)
    }

    private fun formatPlain(cents: Long) = "${cents / 100},${(cents % 100).toString().padStart(2, '0')}"
}

/** Resultado de analizar un extracto: filas nuevas y filas que ya estaban importadas. */
data class CsvImportPreview(val parsed: CsvParseResult, val newRows: List<ImportedRow>) {
    val duplicates: Int get() = parsed.rows.size - newRows.size
}

/** Importa un extracto bancario como movimientos puntuales, sin duplicar los ya existentes. */
class ImportCsvUseCase(
    private val movementRepository: MovementRepository,
    private val categoryRepository: CategoryRepository,
) {
    suspend fun preview(ledgerId: Long, csv: String): CsvImportPreview {
        val parsed = BankCsvParser.parse(csv)
        val dates = parsed.rows.map { it.date }
        if (dates.isEmpty()) return CsvImportPreview(parsed, emptyList())
        val existing = movementRepository
            .observeMovementsBetween(ledgerId, dates.min().yearMonth, dates.max().yearMonth).first()
            .filter { !it.isRecurring }
            .map { Key(it.startDate.toString(), it.title, it.type, it.amountHistory.first().amount.cents) }
            .toMutableSet()
        val fresh = parsed.rows.filter { row ->
            // `add` devuelve false si ya existía: también evita duplicados dentro del mismo archivo.
            existing.add(Key(row.date.toString(), row.title, row.type, row.amount.cents))
        }
        return CsvImportPreview(parsed, fresh)
    }

    /** Guarda las filas como movimientos variables en la categoría "Otros" (o la primera). Devuelve cuántas. */
    suspend operator fun invoke(ledgerId: Long, rows: List<ImportedRow>): Result<Int> = runCatching {
        val categories = categoryRepository.observeCategories().first()
        val category = categories.firstOrNull { it.name.equals(DEFAULT_CATEGORY, ignoreCase = true) }
            ?: categories.firstOrNull()
            ?: throw IllegalStateException("No hay categorías")
        rows.forEach { row ->
            movementRepository.save(
                Movement(
                    ledgerId = ledgerId,
                    title = row.title,
                    type = row.type,
                    nature = MovementNature.VARIABLE,
                    categoryId = category.id,
                    startDate = row.date,
                    recurrence = Recurrence.None,
                    amountHistory = listOf(AmountChange(row.date, row.amount)),
                ),
            )
        }
        rows.size
    }

    private data class Key(val date: String, val title: String, val type: MovementType, val cents: Long)

    private companion object {
        const val DEFAULT_CATEGORY = "Otros"
    }
}
