// Generated from virtual-keyboard-unstable-v1.xml. Do not edit: run ./gradlew :caulis-protocol:generateProtocols
@file:Suppress("unused", "UNUSED_PARAMETER", "RedundantVisibilityModifier")

package dev.caulis.protocol.client.virtualkeyboardunstablev1

import dev.caulis.ffi.Fd
import dev.caulis.protocol.Wire
import dev.caulis.protocol.client.Connection
import dev.caulis.protocol.client.EventReader
import dev.caulis.protocol.client.Proxy
import dev.caulis.protocol.client.ProxyType

/**
 * Virtual keyboard
 *
 * The virtual keyboard provides an application with requests which emulate
 * the behaviour of a physical keyboard.
 *
 * This interface can be used by clients on its own to provide raw input
 * events, or it can accompany the input method protocol.
 */
public class ZwpVirtualKeyboardV1 private constructor(connection: Connection, id: Int, version: Int) : Proxy(connection, id, version) {

    override val type: ProxyType<ZwpVirtualKeyboardV1> get() = Companion

    /**
     * Keyboard mapping
     *
     * Provide a file descriptor to the compositor which can be
     * memory-mapped to provide a keyboard mapping description.
     *
     * Format carries a value from the keymap_format enumeration.
     */
    public fun keymap(format: Int, fd: Fd, size: Int): Unit {
        if (Wire.tracing) Wire.sent(this, "keymap", "format=${Wire.show(format)}, fd=${Wire.show(fd)}, size=${Wire.show(size)}")
        request(0).uint(format).fd(fd).uint(size).end()
    }

    /**
     * Key event
     *
     * A key was pressed or released.
     * The time argument is a timestamp with millisecond granularity, with an
     * undefined base. All requests regarding a single object must share the
     * same clock.
     *
     * Keymap must be set before issuing this request.
     *
     * State carries a value from the key_state enumeration.
     */
    public fun key(time: Int, key: Int, state: Int): Unit {
        if (Wire.tracing) Wire.sent(this, "key", "time=${Wire.show(time)}, key=${Wire.show(key)}, state=${Wire.show(state)}")
        request(1).uint(time).uint(key).uint(state).end()
    }

    /**
     * Modifier and group state
     *
     * Notifies the compositor that the modifier and/or group state has
     * changed, and it should update state.
     *
     * The client should use wl_keyboard.modifiers event to synchronize its
     * internal state with seat state.
     *
     * Keymap must be set before issuing this request.
     */
    public fun modifiers(modsDepressed: Int, modsLatched: Int, modsLocked: Int, group: Int): Unit {
        if (Wire.tracing) Wire.sent(this, "modifiers", "mods_depressed=${Wire.show(modsDepressed)}, mods_latched=${Wire.show(modsLatched)}, mods_locked=${Wire.show(modsLocked)}, group=${Wire.show(group)}")
        request(2).uint(modsDepressed).uint(modsLatched).uint(modsLocked).uint(group).end()
    }

    /**
     * Destroy the virtual keyboard keyboard object
     */
    public fun destroy(): Unit {
        if (Wire.tracing) Wire.sent(this, "destroy", "")
        request(3).end()
        connection.destroyProxy(this)
    }

    public object Error {
        /** No keymap was set */
        public const val NO_KEYMAP: Int = 0
    }

    override fun dispatchEvent(opcode: Int, args: EventReader) {
    }

    public companion object : ProxyType<ZwpVirtualKeyboardV1>("zwp_virtual_keyboard_v1", 1) {
        internal override fun create(connection: Connection, id: Int, version: Int): ZwpVirtualKeyboardV1 = ZwpVirtualKeyboardV1(connection, id, version)
    }
}
