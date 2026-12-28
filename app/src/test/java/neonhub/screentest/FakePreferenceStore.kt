package neonhub.screentest

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * Preferences in memory that tell their observers about a change, so a switch moves on screen. The app's own
 * InMemoryPreferenceStore never emits.
 */
class FakePreferenceStore : PreferenceStore {

    private val values = MutableStateFlow(emptyMap<String, Any>())

    private inner class Value<T>(private val key: String, private val default: T) : Preference<T> {
        override fun key() = key

        @Suppress("UNCHECKED_CAST")
        override fun get(): T = values.value[key] as T? ?: default

        override fun set(value: T) = values.update { it + (key to value as Any) }

        override fun isSet() = key in values.value

        override fun delete() = values.update { it - key }

        override fun defaultValue() = default

        override fun changes(): Flow<T> = values.map { get() }.distinctUntilChanged()

        override fun stateIn(scope: CoroutineScope): StateFlow<T> =
            changes().stateIn(scope, SharingStarted.Eagerly, get())
    }

    override fun getString(key: String, defaultValue: String): Preference<String> = Value(key, defaultValue)

    override fun getLong(key: String, defaultValue: Long): Preference<Long> = Value(key, defaultValue)

    override fun getInt(key: String, defaultValue: Int): Preference<Int> = Value(key, defaultValue)

    override fun getFloat(key: String, defaultValue: Float): Preference<Float> = Value(key, defaultValue)

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> = Value(key, defaultValue)

    override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
        Value(key, defaultValue)

    override fun <T> getObject(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> = Value(key, defaultValue)

    override fun <T> getObjectFromInt(
        key: String,
        defaultValue: T,
        serializer: (T) -> Int,
        deserializer: (Int) -> T,
    ): Preference<T> = Value(key, defaultValue)

    override fun <T> getObjectSetFromStringSet(
        key: String,
        defaultValue: Set<T>,
        serializer: (T) -> String,
        deserializer: (String) -> T?,
    ): Preference<Set<T>> = Value(key, defaultValue)

    override fun getAll(): Map<String, *> = values.value
}
