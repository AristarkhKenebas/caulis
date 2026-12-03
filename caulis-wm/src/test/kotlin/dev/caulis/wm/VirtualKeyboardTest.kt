package dev.caulis.wm

import dev.caulis.core.TestClient
import dev.caulis.ffi.Fd
import dev.caulis.ffi.SharedMemory
import dev.caulis.protocol.client.Connection
import dev.caulis.protocol.client.extsessionlockv1.ExtSessionLockSurfaceV1
import dev.caulis.protocol.client.extsessionlockv1.ExtSessionLockV1
import dev.caulis.protocol.client.virtualkeyboardunstablev1.ZwpVirtualKeyboardManagerV1
import dev.caulis.protocol.client.virtualkeyboardunstablev1.ZwpVirtualKeyboardV1
import dev.caulis.protocol.client.wayland.WlKeyboard
import java.lang.foreign.ValueLayout
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VirtualKeyboardTest {

    private val harness = CaulisTest()

    private class Watched(client: TestClient) {
        val keymaps: MutableList<String> = Collections.synchronizedList(ArrayList())
        val keys: MutableList<String> = Collections.synchronizedList(ArrayList())

        init {
            client.seat.getKeyboard().events = object : WlKeyboard.Events {
                override fun keymap(proxy: WlKeyboard, format: Int, fd: Fd, size: Int) {
                    keymaps += SharedMemory.map(fd, size.toLong()).use { memory -> String(memory.read { it.toArray(ValueLayout.JAVA_BYTE) }).trimEnd('\u0000') }
                }

                override fun key(proxy: WlKeyboard, serial: Int, time: Int, key: Int, state: Int) {
                    keys += "$key ${if (state == 1) "down" else "up"}"
                }
            }
        }

        val typedKeymap: Boolean get() = synchronized(keymaps) { keymaps.lastOrNull()?.contains("<TYPE>") == true }
    }

    private fun TestClient.typist(): ZwpVirtualKeyboardV1 {
        val keyboard = bind("zwp_virtual_keyboard_manager_v1", ZwpVirtualKeyboardManagerV1, 1).createVirtualKeyboard(seat)
        SharedMemory.sealed("typed-keymap", KEYMAP.toByteArray() + 0).use { memory -> keyboard.keymap(XKB_V1, memory.fd, memory.size.toInt()) }
        return keyboard
    }

    private fun TestClient.settle() {
        var looks = 0
        waitFor { ++looks > 3 }
    }

    @Test
    fun `a program types with its own keymap, only the window with the keyboard is given it, and no binding fires`() = with(harness) {
        val bound = AtomicInteger()
        withCaulis({
            bind("Super+B") { bound.incrementAndGet() }
            permissions { rule(".*", "virtual-keyboard", "allow") }
        }, headless = true) { caulis, client ->
            val socket = caulis.socketDirectory!!.resolve(caulis.onLoop { it.socket })
            TestClient(Connection.connect(socket)).use { other ->
                val elsewhere = Watched(other)
                other.waitFor { elsewhere.keymaps.isNotEmpty() }
                client.window { it.setAppId("terminal") }.also { it.draw() }
                client.waitFor { caulis.onLoop { r -> r.desktop.focusedWindow?.appId } == "terminal" }
                val seen = Watched(client)
                client.waitFor { seen.keymaps.isNotEmpty() }

                val typist = client.typist()
                typist.key(0, KEY_SUPER, 1)
                typist.key(0, KEY_B, 1)
                typist.key(0, KEY_B, 0)
                typist.key(0, KEY_SUPER, 0)
                typist.key(0, KEY_TYPED, 1)
                typist.key(0, KEY_TYPED, 0)
                client.waitFor { "$KEY_TYPED up" in seen.keys }
                assertTrue(seen.typedKeymap, "the window has the program's keymap")
                assertEquals(listOf("$KEY_SUPER down", "$KEY_B down", "$KEY_B up", "$KEY_SUPER up", "$KEY_TYPED down", "$KEY_TYPED up"), seen.keys.toList())
                assertEquals(0, bound.get(), "a typed Super+B is not the binding")
                other.settle()
                assertEquals(1, elsewhere.keymaps.size, "no other program is given the typed keymap")

                caulis.onLoop { r ->
                    r.rinput.key(0, KEY_H, true)
                    r.rinput.key(0, KEY_H, false)
                }
                client.waitFor { "$KEY_H up" in seen.keys }
                assertFalse(seen.typedKeymap, "the real keymap is back before a real key")
            }
        }
    }

    @Test
    fun `nothing is typed while the screen is locked, and a key held before is let go`() = with(harness) {
        withCaulis({ permissions { rule(".*", "virtual-keyboard", "allow") } }, headless = true) { caulis, client ->
            client.window().draw()
            client.waitFor { caulis.onLoop { it.desktop.windows.size } == 1 }
            val seen = Watched(client)
            val typist = client.typist()
            typist.key(0, KEY_TYPED, 1)
            client.waitFor { "$KEY_TYPED down" in seen.keys }

            var locked = false
            var shown = false
            val lock = client.sessionLock!!.lock()
            lock.events = object : ExtSessionLockV1.Events {
                override fun locked(proxy: ExtSessionLockV1) {
                    locked = true
                }
            }
            val surface = client.compositor.createSurface()
            lock.getLockSurface(surface, client.output!!).events = object : ExtSessionLockSurfaceV1.Events {
                override fun configure(proxy: ExtSessionLockSurfaceV1, serial: Int, width: Int, height: Int) {
                    proxy.ackConfigure(serial)
                    client.draw(surface, width, height)
                    shown = true
                }
            }
            client.waitFor { locked && shown }
            client.settle()
            val before = seen.keys.toList()
            typist.key(0, KEY_B, 1)
            typist.key(0, KEY_B, 0)
            typist.key(0, KEY_TYPED, 0)
            client.settle()
            assertEquals(before, seen.keys.toList(), "the lock screen got nothing")

            lock.unlockAndDestroy()
            client.waitFor { !caulis.onLoop { it.desktop.locked } }
            client.waitFor { caulis.onLoop { r -> r.desktop.focusedWindow != null } }
            typist.key(0, KEY_TYPED, 1)
            typist.key(0, KEY_TYPED, 0)
            client.waitFor { seen.keys.count { it == "$KEY_TYPED down" } == 2 }
        }
    }

    @Test
    fun `unless a rule says otherwise the person is asked once, and keys before the answer are dropped`() = with(harness) {
        val questions = Collections.synchronizedList(ArrayList<PermissionQuestion>())
        withCaulis({ askPermission = { questions += it } }, headless = true) { caulis, client ->
            client.window().draw()
            client.waitFor { caulis.onLoop { it.desktop.windows.size } == 1 }
            val seen = Watched(client)
            val typist = client.typist()
            client.waitFor { questions.isNotEmpty() }
            assertEquals("virtual-keyboard", questions.single().feature)
            typist.key(0, KEY_TYPED, 1)
            typist.key(0, KEY_TYPED, 0)
            client.settle()
            assertTrue(seen.keys.isEmpty(), "nothing is typed before the answer")

            caulis.onLoop { questions.single().answer(PermissionAnswer.ALLOW_WHILE_RUNNING) }
            typist.key(0, KEY_TYPED, 1)
            typist.key(0, KEY_TYPED, 0)
            client.waitFor { "$KEY_TYPED up" in seen.keys }
            client.typist().key(0, KEY_B, 1)
            client.waitFor { "$KEY_B down" in seen.keys }
            assertEquals(1, questions.size, "asked once")
        }
    }

    @Test
    fun `a program denied the virtual keyboard is not offered it`() = with(harness) {
        withCaulis({ permissions { rule(".*", "virtual-keyboard", "deny") } }, headless = true) { _, client ->
            assertFailsWith<IllegalStateException> { client.bind("zwp_virtual_keyboard_manager_v1", ZwpVirtualKeyboardManagerV1, 1) }
        }
    }

    private companion object {
        const val XKB_V1 = 1
        const val KEY_TYPED = 1
        const val KEY_H = 35
        const val KEY_B = 48
        const val KEY_SUPER = 125
        const val KEYMAP = """xkb_keymap {
xkb_keycodes "typed" { minimum = 8; maximum = 255; <TYPE> = 9; <AB05> = 56; <LWIN> = 133; };
xkb_types "typed" { include "complete" };
xkb_compatibility "typed" { include "complete" };
xkb_symbols "typed" { key <TYPE> { [ Cyrillic_pe ] }; key <AB05> { [ b ] }; key <LWIN> { [ Super_L ] }; modifier_map Mod4 { <LWIN> }; };
};
"""
    }
}
