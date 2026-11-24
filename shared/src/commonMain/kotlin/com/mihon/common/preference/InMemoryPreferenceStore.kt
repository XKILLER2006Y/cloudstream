package com.mihon.common.preference

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Local-copy implementation of PreferenceStore mostly for test and preview purposes
 */
class InMemoryPreferenceStore(
    initialPreferences: Sequence<InMemoryPreference<*>> = sequenceOf(),
) : PreferenceStore {

    private val preferences: MutableMap<String, PreferenceData<*>> =
        initialPreferences.associateBy { it.key() }.toMutableMap()

    @Suppress("UNCHECKED_CAST")
    override fun getString(key: String, defaultValue: String): PreferenceData<String> {
        return preferences.getOrPut(key) {
            InMemoryPreference(key, null, defaultValue)
        } as PreferenceData<String>
    }

    @Suppress("UNCHECKED_CAST")
    override fun getLong(key: String, defaultValue: Long): PreferenceData<Long> {
        return preferences.getOrPut(key) {
            InMemoryPreference(key, null, defaultValue)
        } as PreferenceData<Long>
    }

    @Suppress("UNCHECKED_CAST")
    override fun getInt(key: String, defaultValue: Int): PreferenceData<Int> {
        return preferences.getOrPut(key) {
            InMemoryPreference(key, null, defaultValue)
        } as PreferenceData<Int>
    }

    @Suppress("UNCHECKED_CAST")
    override fun getFloat(key: String, defaultValue: Float): PreferenceData<Float> {
        return preferences.getOrPut(key) {
            InMemoryPreference(key, null, defaultValue)
        } as PreferenceData<Float>
    }

    @Suppress("UNCHECKED_CAST")
    override fun getBoolean(key: String, defaultValue: Boolean): PreferenceData<Boolean> {
        return preferences.getOrPut(key) {
            InMemoryPreference(key, null, defaultValue)
        } as PreferenceData<Boolean>
    }

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defaultValue: Set<String>): PreferenceData<Set<String>> {
        return preferences.getOrPut(key) {
            InMemoryPreference(key, null, defaultValue)
        } as PreferenceData<Set<String>>
    }

    @Suppress("UNCHECKED_CAST")
    override fun <T> getObjectFromString(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): PreferenceData<T> {
        return preferences.getOrPut(key) {
            InMemoryPreference(key, null, defaultValue)
        } as PreferenceData<T>
    }

    @Suppress("UNCHECKED_CAST")
    override fun <T> getObjectFromInt(
        key: String,
        defaultValue: T,
        serializer: (T) -> Int,
        deserializer: (Int) -> T,
    ): PreferenceData<T> {
        return preferences.getOrPut(key) {
            InMemoryPreference(key, null, defaultValue)
        } as PreferenceData<T>
    }

    @Suppress("UNCHECKED_CAST")
    override fun <T> getObjectSetFromStringSet(
        key: String,
        defaultValue: Set<T>,
        serializer: (T) -> String,
        deserializer: (String) -> T?,
    ): PreferenceData<Set<T>> {
        return preferences.getOrPut(key) {
            InMemoryPreference(key, null, defaultValue)
        } as PreferenceData<Set<T>>
    }

    override fun getAll(): Map<String, *> {
        return preferences
    }

    class InMemoryPreference<T>(
        private val key: String,
        private var data: T?,
        private val defaultValue: T,
    ) : PreferenceData<T> {
        private val stateFlow = MutableStateFlow(data ?: defaultValue)

        override fun key(): String = key

        override fun get(): T = data ?: defaultValue()

        override fun isSet(): Boolean = data != null

        override fun delete() {
            data = null
            stateFlow.value = defaultValue
        }

        override fun defaultValue(): T = defaultValue

        override fun changes(): Flow<T> = stateFlow.asStateFlow()

        override fun stateIn(scope: CoroutineScope): StateFlow<T> {
            return stateFlow.asStateFlow()
        }

        override fun set(value: T) {
            data = value
            stateFlow.value = value
        }
    }
}
