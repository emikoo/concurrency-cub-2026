@file:Suppress("UNCHECKED_CAST")

package online

import java.util.concurrent.atomic.*

class ConcurrentHashTable<K : Any, V : Any>(initialCapacity: Int) {
    private val table = AtomicReference(Table<K, V>(maxOf(initialCapacity.coerceAtLeast(2), MIN_CAPACITY)))

    fun put(key: K, value: V): V? = table.get().put(key, value)

    fun get(key: K): V? = table.get().get(key)

    fun remove(key: K): V? = table.get().remove(key)

    class Table<K : Any, V : Any>(val capacity: Int) {
        val keys = AtomicReferenceArray<Any?>(capacity)
        val values = AtomicReferenceArray<V?>(capacity)

        fun put(key: K, value: V): V? {
            val start = index(key)
            var offset = 0
            while (offset < capacity) {
                val index = (start + offset) % capacity
                val curKey = keys[index]
                when {
                    curKey == null -> {
                        if (!keys.compareAndSet(index, null, key)) continue
                        return values.getAndSet(index, value)
                    }
                    curKey == key -> {
                        while (true) {
                            val oldValue = values[index]
                            if (values.compareAndSet(index, oldValue, value)) return oldValue
                        }
                    }
                }
                offset++
            }
            error("ConcurrentHashTable capacity exceeded")
        }

        fun get(key: K): V? {
            val start = index(key)
            repeat(capacity) { offset ->
                val index = (start + offset) % capacity
                val curKey = keys[index]
                when {
                    curKey == null -> return null
                    curKey == key -> return values[index]
                }
            }
            return null
        }

        fun remove(key: K): V? {
            val start = index(key)
            repeat(capacity) { offset ->
                val index = (start + offset) % capacity
                val curKey = keys[index]
                when {
                    curKey == null -> return null
                    curKey == key -> {
                        while (true) {
                            val oldValue = values[index] ?: return null
                            if (values.compareAndSet(index, oldValue, null)) return oldValue
                        }
                    }
                }
            }
            return null
        }

        private fun index(key: K): Int =
            (key.hashCode() and Int.MAX_VALUE) % capacity
    }
}

private const val MIN_CAPACITY = 1 shl 16
