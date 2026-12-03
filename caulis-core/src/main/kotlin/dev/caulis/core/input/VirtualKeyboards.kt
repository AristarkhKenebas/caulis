package dev.caulis.core.input

import dev.caulis.core.Desktop
import dev.caulis.ffi.Fd
import dev.caulis.ffi.SharedMemory
import dev.caulis.log.Logger
import dev.caulis.protocol.Client
import dev.caulis.protocol.Display
import dev.caulis.protocol.virtualkeyboardunstablev1.ZwpVirtualKeyboardManagerV1
import dev.caulis.protocol.virtualkeyboardunstablev1.ZwpVirtualKeyboardV1
import dev.caulis.protocol.wayland.WlKeyboard
import dev.caulis.protocol.wayland.WlSeat
import java.lang.foreign.ValueLayout

class VirtualKeyboards(display: Display, private val desktop: Desktop) {

    var mayType: (Client) -> Boolean = { false }

    private val log = Logger("keys")
    private val seat = desktop.seat
    private val keyboards = LinkedHashSet<VirtualKeyboard>()

    init {
        display.addPrivilegedGlobal(ZwpVirtualKeyboardManagerV1, VERSION, FEATURE) { manager ->
            manager.requests = object : ZwpVirtualKeyboardManagerV1.Requests {
                override fun createVirtualKeyboard(resource: ZwpVirtualKeyboardManagerV1, seat: WlSeat, id: ZwpVirtualKeyboardV1) {
                    val keyboard = VirtualKeyboard()
                    keyboards += keyboard
                    id.requests = keyboard
                    id.onDestroy { keyboard.gone() }
                    log.info { "${id.client.name} made a virtual keyboard" }
                    mayType(id.client)
                }
            }
        }
        desktop.onLockChanged { locked -> if (locked) keyboards.forEach { it.letGo() } }
    }

    private fun now() = (System.nanoTime() / 1_000_000).toInt()

    private inner class VirtualKeyboard : ZwpVirtualKeyboardV1.Requests {
        private var text: String? = null
        private var keys: VirtualKeys? = null

        override fun keymap(resource: ZwpVirtualKeyboardV1, format: Int, fd: Fd, size: Int) {
            val read = read(format, fd, size)
            if (read == null) {
                log.warn("${resource.client.name} gave its virtual keyboard a keymap that cannot be read")
                resource.postError(ZwpVirtualKeyboardV1.Error.NO_KEYMAP, "the keymap is not XKB text of 1 to $MOST_KEYMAP_BYTES bytes in a file")
                return
            }
            letGo()
            keys?.close()
            keys = null
            text = read
        }

        override fun key(resource: ZwpVirtualKeyboardV1, time: Int, key: Int, state: Int) {
            if (key !in 0..MOST_KEY_CODE) return
            when (state) {
                WlKeyboard.KeyState.PRESSED -> ready(resource)?.let { seat.virtualKey(it, now(), key, true) }
                WlKeyboard.KeyState.RELEASED -> keys?.let { seat.virtualKey(it, now(), key, false) }
            }
        }

        override fun modifiers(resource: ZwpVirtualKeyboardV1, modsDepressed: Int, modsLatched: Int, modsLocked: Int, group: Int) {
            ready(resource)?.let { seat.virtualModifiers(it, modsDepressed, modsLatched, modsLocked, group) }
        }

        override fun destroy(resource: ZwpVirtualKeyboardV1) {}

        fun letGo() {
            keys?.let(seat::dropVirtual)
        }

        fun gone() {
            letGo()
            keys?.close()
            keys = null
            text = null
            keyboards -= this
        }

        private fun ready(resource: ZwpVirtualKeyboardV1): VirtualKeys? {
            if (desktop.locked || !mayType(resource.client)) return null
            keys?.let { return it }
            val source = text
            if (source == null) {
                resource.postError(ZwpVirtualKeyboardV1.Error.NO_KEYMAP, "a key or modifiers came before the keymap")
                return null
            }
            text = null
            val keymap = Keymap.fromText(source)
            if (keymap == null) {
                log.warn("${resource.client.name} gave its virtual keyboard a keymap xkbcommon cannot compile")
                resource.postError(ZwpVirtualKeyboardV1.Error.NO_KEYMAP, "xkbcommon cannot compile the keymap")
                return null
            }
            return VirtualKeys(keymap).also { keys = it }
        }
    }

    private fun read(format: Int, fd: Fd, size: Int): String? {
        if (format != WlKeyboard.KeymapFormat.XKB_V1 || size !in 1..MOST_KEYMAP_BYTES) {
            fd.close()
            return null
        }
        return try {
            SharedMemory.map(fd, size.toLong()).use { memory ->
                val bytes = memory.read { it.toArray(ValueLayout.JAVA_BYTE) }
                val end = bytes.indexOf(0).takeIf { it >= 0 } ?: bytes.size
                String(bytes, 0, end, Charsets.UTF_8)
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val VERSION = 1
        const val FEATURE = "virtual-keyboard"
        const val MOST_KEYMAP_BYTES = 1 shl 20
        const val MOST_KEY_CODE = 0x2ff
    }
}

internal class VirtualKeys(val keymap: Keymap) : AutoCloseable {
    val state = keymap.newState()
    val held = LinkedHashSet<Int>()

    override fun close() {
        state.close()
        keymap.close()
    }
}
