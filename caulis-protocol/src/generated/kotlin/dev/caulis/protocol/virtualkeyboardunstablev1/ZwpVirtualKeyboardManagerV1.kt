// Generated from virtual-keyboard-unstable-v1.xml. Do not edit: run ./gradlew :caulis-protocol:generateProtocols
@file:Suppress("unused", "UNUSED_PARAMETER", "RedundantVisibilityModifier")

package dev.caulis.protocol.virtualkeyboardunstablev1

import dev.caulis.protocol.Client
import dev.caulis.protocol.MessageReader
import dev.caulis.protocol.ProtocolException
import dev.caulis.protocol.Resource
import dev.caulis.protocol.ResourceType
import dev.caulis.protocol.Wire
import dev.caulis.protocol.wayland.WlDisplay
import dev.caulis.protocol.wayland.WlSeat

/**
 * Virtual keyboard manager
 *
 * A virtual keyboard manager allows an application to provide keyboard
 * input events as if they came from a physical keyboard.
 */
public class ZwpVirtualKeyboardManagerV1 private constructor(client: Client, id: Int, version: Int) : Resource(client, id, version) {

    override val type: ResourceType<ZwpVirtualKeyboardManagerV1> get() = Companion

    /** Handles the requests clients send to this object; set by the code that implements zwp_virtual_keyboard_manager_v1. */
    public var requests: Requests? = null

    public interface Requests {
        /**
         * Create a new virtual keyboard
         *
         * Creates a new virtual keyboard associated to a seat.
         *
         * If the compositor enables a keyboard to perform arbitrary actions, it
         * should present an error when an untrusted client requests a new
         * keyboard.
         */
        public fun createVirtualKeyboard(resource: ZwpVirtualKeyboardManagerV1, seat: WlSeat, id: ZwpVirtualKeyboardV1)
    }

    public object Error {
        /** client not authorized to use the interface */
        public const val UNAUTHORIZED: Int = 0
    }

    override fun dispatch(opcode: Int, args: MessageReader) {
        val handler = requests
            ?: throw ProtocolException(client.displayObject, WlDisplay.Error.IMPLEMENTATION, "zwp_virtual_keyboard_manager_v1 is not implemented")
        when (opcode) {
            0 -> {
                val seat = args.obj(WlSeat::class.java)
                val idId = args.newId()
                args.end()
                val id = client.register(ZwpVirtualKeyboardV1.create(client, idId, version))
                if (Wire.tracing) Wire.request(this, "create_virtual_keyboard", "seat=${Wire.show(seat)}, id=${Wire.show(id)}")
                handler.createVirtualKeyboard(this, seat, id)
            }
            else -> throw ProtocolException(client.displayObject, WlDisplay.Error.INVALID_METHOD, "unknown zwp_virtual_keyboard_manager_v1 request $opcode")
        }
    }

    public companion object : ResourceType<ZwpVirtualKeyboardManagerV1>("zwp_virtual_keyboard_manager_v1", 1) {
        internal override fun create(client: Client, id: Int, version: Int): ZwpVirtualKeyboardManagerV1 = ZwpVirtualKeyboardManagerV1(client, id, version)
    }
}
