package com.heykay.snapkeymap

import android.content.SharedPreferences

internal enum class CommitOutcome { TRUE, FALSE, THROW }

/** In-memory SharedPreferences. commit() can be made to fail; disk holds only what a successful commit wrote. */
internal class FakePreferences(
    initial: Map<String, Any> = mapOf(
        "setup_complete" to true, "key_code" to 141, "scan_code" to 87, "theme" to "LIGHT",
        "other_boolean" to false, "other_int" to 12, "other_long" to 13L,
        "other_float" to 1.5f, "other_string" to "retained", "other_set" to setOf("retained"),
    ),
) : SharedPreferences {
    private val memory = initial.toMutableMap()
    var disk: Map<String, Any> = memory.toMap()
        private set
    val outcomes = ArrayDeque<CommitOutcome>()
    var duringCommit: (() -> Unit)? = null
    var commits = 0
        private set
    var applies = 0
        private set

    override fun getAll(): MutableMap<String, *> = memory.toMutableMap()
    override fun contains(key: String): Boolean = key in memory
    override fun getString(key: String, defValue: String?): String? = memory[key] as? String ?: defValue
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        (memory[key] as? Set<*>)?.filterIsInstance<String>()?.toMutableSet() ?: defValues
    override fun getInt(key: String, defValue: Int): Int = memory[key] as? Int ?: defValue
    override fun getLong(key: String, defValue: Long): Long = memory[key] as? Long ?: defValue
    override fun getFloat(key: String, defValue: Float): Float = memory[key] as? Float ?: defValue
    override fun getBoolean(key: String, defValue: Boolean): Boolean = memory[key] as? Boolean ?: defValue
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val changes = mutableMapOf<String, Any?>()
        private var clear = false

        override fun putString(key: String, value: String?): SharedPreferences.Editor = apply { changes[key] = value }
        override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor =
            apply { changes[key] = values?.toSet() }
        override fun putInt(key: String, value: Int): SharedPreferences.Editor = apply { changes[key] = value }
        override fun putLong(key: String, value: Long): SharedPreferences.Editor = apply { changes[key] = value }
        override fun putFloat(key: String, value: Float): SharedPreferences.Editor = apply { changes[key] = value }
        override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = apply { changes[key] = value }
        override fun remove(key: String): SharedPreferences.Editor = apply { changes[key] = null }
        override fun clear(): SharedPreferences.Editor = apply { clear = true }

        private fun publishMemory() {
            if (clear) memory.clear()
            changes.forEach { (key, value) -> if (value == null) memory.remove(key) else memory[key] = value }
        }

        override fun commit(): Boolean {
            commits++
            publishMemory()
            duringCommit?.invoke()
            return when (outcomes.removeFirstOrNull() ?: CommitOutcome.TRUE) {
                CommitOutcome.TRUE -> { disk = memory.toMap(); true }
                CommitOutcome.FALSE -> false
                CommitOutcome.THROW -> throw IllegalStateException("Injected write failure after memory changed")
            }
        }

        override fun apply() {
            applies++
            publishMemory()
        }
    }
}
