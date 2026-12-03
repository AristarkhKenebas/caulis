// Generated from virtual-keyboard-unstable-v1.xml. Do not edit: run ./gradlew :caulis-protocol:generateProtocols
@file:Suppress("unused", "UNUSED_PARAMETER", "RedundantVisibilityModifier")

package dev.caulis.protocol.client.virtualkeyboardunstablev1

import dev.caulis.protocol.Wire
import dev.caulis.protocol.client.Connection
import dev.caulis.protocol.client.EventReader
import dev.caulis.protocol.client.Proxy
import dev.caulis.protocol.client.ProxyType
import dev.caulis.protocol.client.wayland.WlSeat

/**
 * Virtual keyboard manager
 *
 * A virtual keyboard manager allows an application to provide keyboard
 * input events as if they came from a physical keyboard.
 */
public class ZwpVirtualKeyboardManagerV1 private constructor(connection: Connection, id: Int, version: Int) : Proxy(connection, id, version) {

    override val type: ProxyType<ZwpVirtualKeyboardManagerV1> get() = Companion

    /**
     * Create a new virtual keyboard
     *
     * Creates a new virtual keyboard associated to a seat.
     *
     * If the compositor enables a keyboard to perform arbitrary actions, it
     * should present an error when an untrusted client requests a new
     * keyboard.
     */
    public fun createVirtualKeyboard(seat: WlSeat): ZwpVirtualKeyboardV1 {
        val created = connection.createProxy(ZwpVirtualKeyboardV1, this.version)
        if (Wire.tracing) Wire.sent(this, "create_virtual_keyboard", "seat=${Wire.show(seat)}, id=${Wire.show(created)}")
        request(0).obj(seat).newId(created).end()
        return created
    }

    public object Error {
        /** client not authorized to use the interface */
        public const val UNAUTHORIZED: Int = 0
    }

    override fun dispatchEvent(opcode: Int, args: EventReader) {
    }

    public companion object : ProxyType<ZwpVirtualKeyboardManagerV1>("zwp_virtual_keyboard_manager_v1", 1) {
        internal override fun create(connection: Connection, id: Int, version: Int): ZwpVirtualKeyboardManagerV1 = ZwpVirtualKeyboardManagerV1(connection, id, version)
    }
}
