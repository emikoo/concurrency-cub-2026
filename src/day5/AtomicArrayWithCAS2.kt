@file:Suppress("DuplicatedCode", "UNCHECKED_CAST")

package day5

import java.util.concurrent.atomic.*

// This implementation never stores `null` values.
class AtomicArrayWithCAS2<E : Any>(size: Int, initialValue: E) {
    private val array = AtomicReferenceArray<Any?>(size)

    init {
        // Fill array with the initial value.
        for (i in 0 until size) {
            array[i] = initialValue
        }
    }

    fun get(index: Int): E? {
        while (true) {
            val value = array[index]
            if (value is Descriptor) {
                value.complete()
                continue
            }
            return value as E?
        }
    }

    fun cas2(
        index1: Int, expected1: E?, update1: E?,
        index2: Int, expected2: E?, update2: E?
    ): Boolean {
        require(index1 != index2) { "The indices should be different" }
        if (index1 < index2) {
            return cas2Ordered(index1, expected1, update1, index2, expected2, update2)
        }
        return cas2Ordered(index2, expected2, update2, index1, expected1, update1)
    }

    private fun cas2Ordered(
        index1: Int, expected1: E?, update1: E?,
        index2: Int, expected2: E?, update2: E?
    ): Boolean {
        val descriptor = CAS2Descriptor(index1, expected1, update1, index2, expected2, update2)
        while (true) {
            val value = array[index1]
            when {
                value is Descriptor -> value.complete()
                value != expected1 -> return false
                array.compareAndSet(index1, value, descriptor) -> {
                    descriptor.complete()
                    return descriptor.outcome.get() == Outcome.SUCCESS
                }
            }
        }
    }

    private interface Descriptor {
        fun complete()
    }

    private inner class CAS2Descriptor(
        private val index1: Int,
        private val expected1: E?,
        private val update1: E?,
        private val index2: Int,
        private val expected2: E?,
        private val update2: E?
    ) : Descriptor {
        val outcome = AtomicReference(Outcome.UNDECIDED)

        override fun complete() {
            if (outcome.get() == Outcome.UNDECIDED) {
                if (acquire(index2, expected2)) {
                    outcome.compareAndSet(Outcome.UNDECIDED, Outcome.SUCCESS)
                } else {
                    outcome.compareAndSet(Outcome.UNDECIDED, Outcome.FAILED)
                }
            }
            val success = outcome.get() == Outcome.SUCCESS
            release(index2, if (success) update2 else expected2)
            release(index1, if (success) update1 else expected1)
        }

        private fun acquire(index: Int, expected: E?): Boolean {
            while (true) {
                val value = array[index]
                when {
                    value === this -> return true
                    value is Descriptor -> value.complete()
                    value != expected -> return false
                    outcome.get() != Outcome.UNDECIDED -> return false
                    array.compareAndSet(index, value, this) -> {
                        if (outcome.get() == Outcome.FAILED || array[index1] !== this) {
                            array.compareAndSet(index, this, value)
                            return false
                        }
                        return true
                    }
                }
            }
        }

        private fun release(index: Int, value: E?) {
            array.compareAndSet(index, this, value)
        }
    }

    private enum class Outcome {
        UNDECIDED,
        SUCCESS,
        FAILED
    }
}
