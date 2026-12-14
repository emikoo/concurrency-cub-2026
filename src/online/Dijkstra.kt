package online

import java.util.*
import java.util.concurrent.*
import java.util.concurrent.atomic.*
import kotlin.concurrent.*

private val NODE_DISTANCE_COMPARATOR = Comparator<Node> { o1, o2 -> Integer.compare(o1!!.distance, o2!!.distance) }

// Returns `Integer.MAX_VALUE` if a path has not been found.
fun shortestPathParallel(start: Node) {
    data class QueueEntry(val node: Node, val distance: Int)

    val workers = Runtime.getRuntime().availableProcessors()
    // The distance to the start node is `0`
    start.distance = 0
    // Create a priority (by distance) queue and add the start node into it
    val q = PriorityQueue<QueueEntry>(compareBy { it.distance })
    q.add(QueueEntry(start, 0))
    val activeWorkers = AtomicInteger(0)
    // Run worker threads and wait until the total work is done
    val onFinish = Phaser(workers + 1) // `arrive()` should be invoked at the end by each worker
    repeat(workers) {
        thread {
            while (true) {
                val cur = synchronized(q) {
                    val item = q.poll()
                    if (item != null) activeWorkers.incrementAndGet()
                    item
                }
                if (cur == null) {
                    val done = synchronized(q) { q.isEmpty() && activeWorkers.get() == 0 }
                    if (done) break
                    Thread.yield()
                    continue
                }
                if (cur.distance == cur.node.distance) {
                    for (e in cur.node.outgoingEdges) {
                        while (true) {
                            val oldDistance = e.to.distance
                            val newDistance = cur.distance + e.weight
                            if (newDistance >= oldDistance) break
                            if (e.to.casDistance(oldDistance, newDistance)) {
                                synchronized(q) {
                                    q.add(QueueEntry(e.to, newDistance))
                                }
                                break
                            }
                        }
                    }
                }
                activeWorkers.decrementAndGet()
            }
            onFinish.arrive()
        }
    }
    onFinish.arriveAndAwaitAdvance()
}
