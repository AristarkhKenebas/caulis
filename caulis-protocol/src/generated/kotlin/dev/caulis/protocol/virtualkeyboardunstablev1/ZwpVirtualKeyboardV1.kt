// Generated from virtual-keyboard-unstable-v1.xml. Do not edit: run ./gradlew :caulis-protocol:generateProtocols
@file:Suppress("unused", "UNUSED_PARAMETER", "RedundantVisibilityModifier")

package dev.caulis.protocol.virtualkeyboardunstablev1

import dev.caulis.ffi.Fd
import dev.caulis.protocol.Client
import dev.caulis.protocol.MessageReader
import dev.caulis.protocol.ProtocolException
import dev.caulis.protocol.Resource
import dev.caulis.protocol.ResourceType
import dev.caulis.protocol.Wire
import dev.caulis.protocol.wayland.WlDisplay

/**
 * Virtual keyboard
 *
 * The virtual keyboard provides an application with requests which emulate
 * the behaviour of a physical keyboard.
 *
 * This interface can be used by clients on its own to provide raw input
 * events, or it can accompany the input method protocol.
 */
public class ZwpVirtualKeyboardV1 private constructor(client: Client, id: Int, version: Int) : Resource(client, id, version) {

    override val type: ResourceType<ZwpVirtualKeyboardV1> get() = Companion

    /** Handles the requests clients send to this object; set by the code that implements zwp_virtual_keyboard_v1. */
    public var requests: Requests? = null

    public interface Requests {
        /**
         * Keyboard mapping
         *
         * Provide a file descriptor to the compositor which can be
         * memory-mapped to provide a keyboard mapping description.
         *
         * Format carries a value from the keymap_format enumeration.
         */
        public fun keymap(resource: ZwpVirtualKeyboardV1, format: Int, fd: Fd, size: Int)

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
        public fun key(resource: ZwpVirtualKeyboardV1, time: Int, key: Int, state: Int)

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
        public fun modifiers(resource: ZwpVirtualKeyboardV1, modsDepressed: Int, modsLatched: Int, modsLocked: Int, group: Int)

        /**
         * Destroy the virtual keyboard keyboard object
         */
        public fun destroy(resource: ZwpVirtualKeyboardV1)
    }

    public object Error {
        /** No keymap was set */
        public const val NO_KEYMAP: Int = 0
    }

    override fun dispatch(opcode: Int, args: MessageReader) {
        val handler = requests
            ?: throw ProtocolException(client.displayObject, WlDisplay.Error.IMPLEMENTATION, "zwp_virtual_keyboard_v1 is not implemented")
        when (opcode) {
            0 -> {
                val format = args.uint()
                val fd = args.fd()
                val size = args.uint()
                args.end()
                if (Wire.tracing) Wire.request(this, "keymap", "format=${Wire.show(format)}, fd=${Wire.show(fd)}, size=${Wire.show(size)}")
                handler.keymap(this, format, fd, size)
            }
            1 -> {
                val time = args.uint()
                val key = args.uint()
                val state = args.uint()
                args.end()
                if (Wire.tracing) Wire.request(this, "key", "time=${Wire.show(time)}, key=${Wire.show(key)}, state=${Wire.show(state)}")
                handler.key(this, time, key, state)
            }
            2 -> {
                val modsDepressed = args.uint()
                val modsLatched = args.uint()
                val modsLocked = args.uint()
                val group = args.uint()
                args.end()
                if (Wire.tracing) Wire.request(this, "modifiers", "mods_depressed=${Wire.show(modsDepressed)}, mods_latched=${Wire.show(modsLatched)}, mods_locked=${Wire.show(modsLocked)}, group=${Wire.show(group)}")
                handler.modifiers(this, modsDepressed, modsLatched, modsLocked, group)
            }
            3 -> {
                args.end()
                if (Wire.tracing) Wire.request(this, "destroy", "")
                handler.destroy(this)
                client.destroyResource(this)
            }
            else -> throw ProtocolException(client.displayObject, WlDisplay.Error.INVALID_METHOD, "unknown zwp_virtual_keyboard_v1 request $opcode")
        }
    }

    public companion object : ResourceType<ZwpVirtualKeyboardV1>("zwp_virtual_keyboard_v1", 1) {
        internal override fun create(client: Client, id: Int, version: Int): ZwpVirtualKeyboardV1 = ZwpVirtualKeyboardV1(client, id, version)
    }
}
