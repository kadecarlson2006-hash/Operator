package com.operator.app.config

import android.content.Context
import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel

/** What the user has chosen, kept between runs. Null means they have not chosen yet. */
interface OperatorSettings {
    var mode: OperatorMode?
    var wit: WitLevel?
    /** Whether Operator may speak up by itself. Takes effect at START, never by opening the app. */
    var volunteers: Boolean?
    /** Where the backend was last found. */
    var backendAddress: String?
    /** Where the user says it is. Never replaced by what was found. */
    var typedAddress: String?
    /** Timers and reminders not yet due, as [com.operator.app.tools.Reminders] writes them. */
    var reminders: String?
    /** The first-run steps are done. */
    var setUp: Boolean
    /** Listening, and not muted, when last seen. */
    var listening: Boolean
}

class SavedOperatorSettings(context: Context) : OperatorSettings {
    private val saved = context.getSharedPreferences("operator", Context.MODE_PRIVATE)

    override var mode: OperatorMode?
        get() = text(MODE)?.let { name -> OperatorMode.entries.firstOrNull { it.name == name } }
        set(value) = put(MODE, value?.name)

    override var wit: WitLevel?
        get() = text(WIT)?.let { label -> WitLevel.all.firstOrNull { it.label == label } }
        set(value) = put(WIT, value?.label)

    override var volunteers: Boolean?
        get() = text(VOLUNTEERS)?.toBooleanStrictOrNull()
        set(value) = put(VOLUNTEERS, value?.toString())

    override var backendAddress: String?
        get() = text(ADDRESS)
        set(value) = put(ADDRESS, value)

    override var typedAddress: String?
        get() = text(TYPED)
        set(value) = put(TYPED, value)

    override var reminders: String?
        get() = text(REMINDERS)
        set(value) = put(REMINDERS, value)

    override var setUp: Boolean
        get() = text(SET_UP).toBoolean()
        set(value) = put(SET_UP, value.toString())

    override var listening: Boolean
        get() = text(LISTENING).toBoolean()
        set(value) = put(LISTENING, value.toString())

    private fun text(key: String): String? = saved.getString(key, null)
    private fun put(key: String, value: String?) = saved.edit().putString(key, value).apply()

    private companion object {
        const val MODE = "mode"
        const val SET_UP = "set-up"
        const val LISTENING = "listening"
        const val WIT = "wit"
        const val VOLUNTEERS = "volunteers"
        const val REMINDERS = "reminders"
        const val TYPED = "typed-address"
        const val ADDRESS = "backend-address"
    }
}
