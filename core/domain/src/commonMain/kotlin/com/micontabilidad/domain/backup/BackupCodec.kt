package com.micontabilidad.domain.backup

import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Convierte [BackupData] a JSON y viceversa. El formato lleva versión para poder evolucionar. */
object BackupCodec {

    const val FORMAT_VERSION = 1

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun encode(data: BackupData): String = json.encodeToString(BackupDto.serializer(), data.toDto())

    fun decode(text: String): BackupData {
        val dto = try {
            json.decodeFromString(BackupDto.serializer(), text)
        } catch (e: kotlinx.serialization.SerializationException) {
            throw BackupFormatException("El archivo no es una copia de seguridad válida", e)
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException("El archivo no es una copia de seguridad válida", e)
        }
        if (dto.version > FORMAT_VERSION) {
            throw BackupFormatException("La copia es de una versión más reciente de la app (${dto.version})")
        }
        return try {
            dto.toDomain()
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException("La copia de seguridad contiene datos incorrectos", e)
        }
    }

    @Serializable
    private data class BackupDto(
        val version: Int,
        val categories: List<CategoryDto>,
        val movements: List<MovementDto>,
        val budgets: List<BudgetDto>,
        val settings: Map<String, String> = emptyMap(),
    )

    @Serializable
    private data class CategoryDto(val id: Long, val name: String, val color: Long? = null)

    @Serializable
    private data class BudgetDto(val categoryId: Long, val limitCents: Long)

    @Serializable
    private data class AmountDto(val from: String, val cents: Long)

    @Serializable
    private data class MovementDto(
        val id: Long,
        val title: String,
        val type: String,
        val nature: String,
        val categoryId: Long,
        val startDate: String,
        /** NONE, WEEKS o MONTHS. */
        val repeat: String,
        val interval: Int = 1,
        val until: String? = null,
        val amounts: List<AmountDto>,
    )

    private fun BackupData.toDto() = BackupDto(
        version = FORMAT_VERSION,
        categories = categories.map { CategoryDto(it.id, it.name, it.color) },
        movements = movements.map { it.toDto() },
        budgets = budgets.map { BudgetDto(it.categoryId, it.limit.cents) },
        settings = settings,
    )

    private fun Movement.toDto(): MovementDto {
        val (repeat, interval) = when (val rule = recurrence) {
            Recurrence.None -> "NONE" to 1
            is Recurrence.Monthly -> "MONTHS" to 1
            is Recurrence.EveryMonths -> "MONTHS" to rule.months
            is Recurrence.Weekly -> "WEEKS" to rule.weeks
        }
        return MovementDto(
            id = id,
            title = title,
            type = type.name,
            nature = nature.name,
            categoryId = categoryId,
            startDate = startDate.toString(),
            repeat = repeat,
            interval = interval,
            until = (recurrence as? Recurrence.Repeating)?.until?.toString(),
            amounts = amountHistory.map { AmountDto(it.effectiveFrom.toString(), it.amount.cents) },
        )
    }

    private fun BackupDto.toDomain(): BackupData {
        val categoryIds = categories.map { it.id }.toSet()
        return BackupData(
            categories = categories.map { Category(it.id, it.name, it.color) },
            movements = movements.map { dto ->
                require(dto.categoryId in categoryIds) { "Categoría inexistente: ${dto.categoryId}" }
                dto.toDomain()
            },
            budgets = budgets.map { dto ->
                require(dto.categoryId in categoryIds) { "Categoría inexistente: ${dto.categoryId}" }
                Budget(dto.categoryId, Money(dto.limitCents))
            },
            settings = settings,
        )
    }

    private fun MovementDto.toDomain(): Movement {
        val untilDate = until?.let(LocalDate::parse)
        val recurrence = when (repeat) {
            "NONE" -> Recurrence.None
            "MONTHS" -> Recurrence.everyMonths(interval, untilDate)
            "WEEKS" -> Recurrence.Weekly(interval, untilDate)
            else -> throw IllegalArgumentException("Repetición desconocida: $repeat")
        }
        return Movement(
            id = id,
            // La copia no guarda la contabilidad: se asigna al restaurar.
            ledgerId = 0,
            title = title,
            type = MovementType.valueOf(type),
            nature = MovementNature.valueOf(nature),
            categoryId = categoryId,
            startDate = LocalDate.parse(startDate),
            recurrence = recurrence,
            amountHistory = amounts.map { AmountChange(LocalDate.parse(it.from), Money(it.cents)) },
        )
    }
}
