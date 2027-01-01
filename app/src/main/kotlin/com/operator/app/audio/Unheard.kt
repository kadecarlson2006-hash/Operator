package com.operator.app.audio

import com.operator.app.backend.BackendException
import com.operator.core.wake.Admission

/**
 * Says so when something meant for Operator never came back as words, without going on about it.
 *
 * Each line has its own clock. One shared clock let a remark in the room start an hour in which
 * "Hey Operator" met silence.
 */
class Unheard(
    private val cues: Cues,
    private val clock: () -> Long,
    /** Whether the phone can tell its name from other talk. If not, any of this could be the room. */
    private val spotsName: () -> Boolean,
) {
    private enum class Line { SAVING, SPENT, FAILED }

    private val quietUntil = HashMap<Line, Long>()

    fun report(failure: BackendException, admission: Admission) = when {
        admission == Admission.OVERHEARD -> if (failure.spent) once(Line.SAVING, HALF_A_DAY_MILLIS) { cues.savingMoney() } else Unit
        // Most likely the room.
        admission == Admission.NAME_CHECK -> Unit
        failure.spent -> once(Line.SPENT, if (spotsName()) REPEAT_MILLIS else HOUR_MILLIS) { cues.failed(failure) }
        spotsName() -> once(Line.FAILED, REPEAT_MILLIS) { cues.failed(failure) }
        // It may have been the room, but a computer that is gone should not go unmentioned all day.
        failure.unreachable -> once(Line.FAILED, HOUR_MILLIS) { cues.failed(failure) }
        else -> Unit
    }

    private fun once(line: Line, everyMillis: Long, say: () -> Unit) {
        val now = clock()
        if (now < (quietUntil[line] ?: Long.MIN_VALUE)) return
        quietUntil[line] = now + everyMillis
        say()
    }

    private companion object {
        const val REPEAT_MILLIS = 15_000L
        const val HOUR_MILLIS = 3_600_000L
        const val HALF_A_DAY_MILLIS = 12 * HOUR_MILLIS
    }
}
