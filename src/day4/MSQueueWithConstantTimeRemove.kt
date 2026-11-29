@file:Suppress("DuplicatedCode", "FoldInitializerAndIfToElvis")

package day4

import java.util.concurrent.atomic.*

class MSQueueWithConstantTimeRemove<E> : QueueWithRemove<E> {
    private val head: AtomicReference<Node>
    private val tail: AtomicReference<Node>

    init {
        val dummy = Node(element = null, prev = null)
        head = AtomicReference(dummy)
        tail = AtomicReference(dummy)
    }

    override fun enqueue(element: E) {
        while (true) {
            val curTail = tail.get()
            val tailNext = curTail.next.get()
            if (curTail !== tail.get()) continue
            if (tailNext == null) {
                val newNode = Node(element = element, prev = curTail)
                if (curTail.next.compareAndSet(null, newNode)) {
                    tail.compareAndSet(curTail, newNode)
                    if (curTail.extractedOrRemoved) cleanRemovedNodes()
                    return
                }
            } else {
                tail.compareAndSet(curTail, tailNext)
            }
        }
    }

    override fun dequeue(): E? {
        while (true) {
            val curHead = head.get()
            val curTail = tail.get()
            val next = curHead.next.get() ?: return null
            if (curHead !== head.get()) continue
            if (curHead === curTail) {
                tail.compareAndSet(curTail, next)
                continue
            }
            if (head.compareAndSet(curHead, next)) {
                next.prev.set(null)
                val element = next.element
                if (next.markExtractedOrRemoved()) {
                    cleanRemovedNodes()
                    return element
                }
                cleanRemovedNodes()
            }
        }
    }

    override fun remove(element: E): Boolean {
        // Traverse the linked list, searching the specified
        // element. Try to remove the corresponding node if found.
        // DO NOT CHANGE THIS CODE.
        var node = head.get()
        while (true) {
            val next = node.next.get()
            if (next == null) return false
            node = next
            if (node.element == element && node.remove()) return true
        }
    }

    /**
     * This is an internal function for tests.
     * DO NOT CHANGE THIS CODE.
     */
    override fun validate() {
        check(head.get().prev.get() == null) {
            "`head.prev` must be null"
        }
        check(tail.get().next.get() == null) {
            "tail.next must be null"
        }
        // Traverse the linked list
        var node = head.get()
        while (true) {
            if (node !== head.get() && node !== tail.get()) {
                check(!node.extractedOrRemoved) {
                    "Removed node with element ${node.element} found in the middle of the queue"
                }
            }
            val nodeNext = node.next.get()
            // Is this the end of the linked list?
            if (nodeNext == null) break
            // Is next.prev points to the current node?
            val nodeNextPrev = nodeNext.prev.get()
            check(nodeNextPrev != null) {
                "The `prev` pointer of node with element ${nodeNext.element} is `null`, while the node is in the middle of the queue"
            }
            check(nodeNextPrev == node) {
                "node.next.prev != node; `node` contains ${node.element}, `node.next` contains ${nodeNext.element}"
            }
            // Process the next node.
            node = nodeNext
        }
    }

    private fun cleanRemovedNodes() {
        restart@ while (true) {
            val startHead = head.get()
            startHead.prev.set(null)
            var prev = startHead
            var cur = prev.next.get()
            while (cur != null) {
                if (head.get() !== startHead) continue@restart
                val next = cur.next.get()
                if (cur.extractedOrRemoved) {
                    if (next == null) {
                        prev = cur
                        cur = null
                    } else if (cur === tail.get()) {
                        tail.compareAndSet(cur, next)
                        continue@restart
                    } else if (cur !== head.get()) {
                        if (!prev.next.compareAndSet(cur, next)) continue@restart
                        if (head.get() !== startHead) continue@restart
                        if (prev !== startHead && prev.extractedOrRemoved) continue@restart
                        val nextPrev = next.prev.get()
                        if (head.get() !== startHead) continue@restart
                        if (prev !== startHead && prev.extractedOrRemoved) continue@restart
                        next.prev.compareAndSet(nextPrev, prev)
                        cur = next
                    } else {
                        prev = cur
                        cur = next
                    }
                } else {
                    if (head.get() !== startHead) continue@restart
                    if (prev !== startHead && prev.extractedOrRemoved) continue@restart
                    val curPrev = cur.prev.get()
                    if (head.get() !== startHead) continue@restart
                    if (prev !== startHead && prev.extractedOrRemoved) continue@restart
                    if (cur !== head.get()) cur.prev.compareAndSet(curPrev, prev)
                    prev = cur
                    cur = next
                }
            }
            return
        }
    }

    private inner class Node(
        var element: E?,
        prev: Node?
    ) {
        val next = AtomicReference<Node?>(null)
        val prev = AtomicReference(prev)

        private val _extractedOrRemoved = AtomicBoolean(false)
        val extractedOrRemoved
            get() =
                _extractedOrRemoved.get()

        fun markExtractedOrRemoved(): Boolean =
            _extractedOrRemoved.compareAndSet(false, true)

        /**
         * Removes this node from the queue structure.
         * Returns `true` if this node was successfully
         * removed, or `false` if it has already been
         * removed by [remove] or extracted by [dequeue].
         */
        fun remove(): Boolean {
            if (!markExtractedOrRemoved()) return false
            cleanRemovedNodes()
            return true
        }
    }
}
