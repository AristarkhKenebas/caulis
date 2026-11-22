package dev.caulis.wm

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StepsTest {

    @Test
    fun `steps that come while one waits are added to it and none is lost or run twice`() {
        val steps = Steps()
        assertTrue(steps.add(5))
        assertFalse(steps.add(5))
        assertFalse(steps.add(5))
        assertEquals(15, steps.take())
        assertEquals(0, steps.take())
        assertTrue(steps.add(-5))
        assertFalse(steps.add(5))
        assertEquals(0, steps.take())
    }

    @Test
    fun `a key held down on a slow worker ends with the last turn, not long after`() {
        val steps = Steps()
        val worker = Executors.newSingleThreadExecutor()
        val applied = AtomicInteger()
        val turns = AtomicInteger()
        val started = CountDownLatch(1)
        worker.execute { started.await() }
        repeat(30) {
            if (steps.add(5)) {
                worker.execute {
                    turns.incrementAndGet()
                    applied.addAndGet(steps.take())
                    Thread.sleep(20)
                }
            }
        }
        started.countDown()
        worker.shutdown()
        assertTrue(worker.awaitTermination(5, TimeUnit.SECONDS))
        assertEquals(150, applied.get())
        assertEquals(1, turns.get())
    }
}
