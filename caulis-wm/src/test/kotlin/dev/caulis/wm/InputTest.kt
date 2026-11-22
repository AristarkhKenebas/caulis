package dev.caulis.wm

import dev.caulis.ipc.CaulisIpc
import dev.caulis.ipc.v1.EventKind
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Your own keys: modes, the mouse, the wheel, repeating; and the focus following the pointer. */
class InputTest {

    private val harness = CaulisTest()

    @Test
    fun `key modes, mouse buttons, the wheel and repeating keys`() = with(harness) {
        val inMode = AtomicInteger()
        val side = AtomicInteger()
        val louder = AtomicInteger()
        withCaulis({
            configName = "inputtest"
            repeatDelayMillis = 150
            repeatRate = 20
            bind("Super+R") { enterKeyMode("resize") }
            keyMode("resize") {
                bind("H") { inMode.incrementAndGet() }
                bind("Escape") { enterKeyMode(null) }
            }
            bind("MouseSide") { side.incrementAndGet() }
            bind("Super+WheelDown") { run("workspace 3") }
            bind("XF86AudioRaiseVolume", BindOptions(repeat = true)) { louder.incrementAndGet() }
        }) { caulis, _ ->
            val socket = caulis.socketDirectory!!.resolve("inputtest-${caulis.onLoop { it.socket }}.sock")
            CaulisIpc.connect(socket).use { ipc ->
                ipc.subscribe(EventKind.EVENT_KIND_KEYS)
                fun tap(vararg codes: Int) = caulis.onLoop { r ->
                    codes.forEach { r.rinput.key(0, it, true) }
                    codes.reversed().forEach { r.rinput.key(0, it, false) }
                }
                tap(SUPER, R)
                assertEquals("resize", ipc.nextEvent()!!.keyModeChanged)
                assertEquals("resize", ipc.state().keyMode)
                tap(H)
                tap(SUPER, R) // the usual keys are off in the mode
                assertEquals(1, inMode.get())
                tap(ESC)
                assertEquals("", ipc.nextEvent()!!.keyModeChanged)
                assertNull(caulis.keyModeNow)
            }

            caulis.onLoop { r ->
                r.rinput.pointerButton(0, 0x113, true)
                r.rinput.pointerButton(0, 0x113, false)
                r.rinput.key(0, SUPER, true)
                r.rinput.pointerAxis(0, dev.caulis.core.input.Scroll(dev.caulis.core.input.Scroll.Source.WHEEL, vertical = 15.0, vertical120 = 120))
                r.rinput.key(0, SUPER, false)
            }
            assertEquals(1, side.get())
            assertEquals(3, caulis.onLoop { it.desktop.activeWorkspace.number }, "Super+WheelDown")

            caulis.onLoop { r -> r.rinput.key(0, VOLUME_UP, true) }
            Thread.sleep(400) // 150 ms, then every 50 ms
            caulis.onLoop { r -> r.rinput.key(0, VOLUME_UP, false) }
            val count = louder.get()
            assertTrue(count in 4..9, "repeated while held: $count")
            Thread.sleep(150)
            assertEquals(count, louder.get(), "and stopped when let go")
        }
    }

    @Test
    fun `a key held in a mode stops repeating when the keys are bound again`() = with(harness) {
        val held = AtomicInteger()
        withCaulis({
            configName = "inputtest"
            repeatDelayMillis = 150
            repeatRate = 20
            bind("Super+R") { enterKeyMode("resize") }
            keyMode("resize") {
                bind("H", BindOptions(repeat = true)) { held.incrementAndGet() }
            }
        }) { caulis, _ ->
            caulis.onLoop { r ->
                r.rinput.key(0, SUPER, true)
                r.rinput.key(0, R, true)
                r.rinput.key(0, R, false)
                r.rinput.key(0, SUPER, false)
                r.rinput.key(0, H, true)
            }
            Thread.sleep(300)
            caulis.onLoop { r -> r.rapply.rebindKeys() }
            caulis.onLoop { r -> r.rinput.key(0, H, false) }
            val count = held.get()
            assertTrue(count >= 2, "repeated while held: $count")
            Thread.sleep(300)
            assertEquals(count, held.get(), "no repeats once the key is let go")
        }
    }

    @Test
    fun `key repeat outside what the seat can tell programs is refused at once`() {
        val caulis = Caulis()
        kotlin.test.assertFailsWith<IllegalArgumentException> { caulis.repeatRate = 150 }
        kotlin.test.assertFailsWith<IllegalArgumentException> { caulis.repeatDelayMillis = 50 }
        caulis.repeatRate = 100
        caulis.repeatDelayMillis = 2000
        assertEquals(100 to 2000L, caulis.repeatRate to caulis.repeatDelayMillis)
    }

    @Test
    fun `the focus follows the pointer`() = with(harness) {
        withCaulis({
            focusFollowsMouse = true
            layout = dev.caulis.tiling.Columns()
        }) { caulis, client ->
            client.window { it.setAppId("left") }.draw()
            client.window { it.setAppId("right") }.draw()
            client.waitFor { caulis.onLoop { r -> r.desktop.windows.size == 2 && r.desktop.focusedWindow?.appId == "right" } }
            val left = caulis.onLoop { r -> r.desktop.windows.single { it.appId == "left" }.let { it.x + 20.0 to it.y + 40.0 } }
            caulis.onLoop { r -> r.desktop.pointerMoved(0, left.first, left.second) }
            assertEquals("left", caulis.onLoop { r -> r.desktop.focusedWindow?.appId })
        }
    }

    private companion object {
        const val SUPER = 125
        const val R = 19
        const val H = 35
        const val ESC = 1
        const val VOLUME_UP = 115
    }
}
