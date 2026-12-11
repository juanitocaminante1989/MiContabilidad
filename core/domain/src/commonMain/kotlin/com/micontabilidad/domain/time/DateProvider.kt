package com.micontabilidad.domain.time

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** Abstrae la fecha actual para poder sustituirla en tests. */
fun interface DateProvider {
    fun today(): LocalDate
}

class SystemDateProvider(
    private val clock: Clock = Clock.System,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) : DateProvider {
    override fun today(): LocalDate = clock.todayIn(timeZone)
}
