package dev.caulis.core.dbus

import dev.caulis.event.EventLoop
import dev.caulis.ffi.Fd
import org.junit.jupiter.api.Assumptions.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The D-Bus client against the real system bus: only questions, and a sleep lock let go at once. */
class DBusTest {

    @Test
    fun `asks the bus and logind, and holds a sleep delay lock`() {
        EventLoop().use { loop ->
            val bus = DBusConnection.system(loop)
            assumeTrue(bus != null, "no system bus")
            bus!!.use {
                var id: String? = null
                var canSuspend: String? = null
                var session: ObjectPath? = null
                var lock: Fd? = null
                var problem: String? = null
                bus.call("org.freedesktop.DBus", ObjectPath("/org/freedesktop/DBus"), "org.freedesktop.DBus", "GetId") { id = it.body.firstOrNull() as String? }
                bus.call(LOGIN, ObjectPath(MANAGER_PATH), MANAGER, "CanSuspend") { canSuspend = it.body.firstOrNull() as String? }
                bus.call(LOGIN, ObjectPath(MANAGER_PATH), MANAGER, "Inhibit", "ssss", listOf("sleep", "Caulis test", "testing", "delay")) { reply ->
                    if (reply.isError) problem = "${reply.errorName}: ${reply.body}" else (reply.body.firstOrNull() as Fd?)?.let { fd -> bus.keep(fd); lock = fd }
                }
                bus.call(LOGIN, ObjectPath(MANAGER_PATH), MANAGER, "GetSessionByPID", "u", listOf(ProcessHandle.current().pid().toInt())) { reply ->
                    if (!reply.isError) session = reply.body.firstOrNull() as ObjectPath? // (the test runner may be in no session)
                }
                val until = System.nanoTime() + 5_000_000_000
                while ((id == null || canSuspend == null || (lock == null && problem == null)) && System.nanoTime() < until) loop.dispatch(50)
                assertEquals(32, id?.length, "the bus's id: $id")
                assertTrue(canSuspend in setOf("yes", "no", "challenge", "na"), "$canSuspend")
                assertNotNull(lock, "a delay lock: $problem")
                lock.close()
                println("session: $session")
            }
        }
    }

    @Test
    fun `dicts are written, descriptors belong to their own message`() {
        EventLoop().use { loop ->
            val server = DBusConnection.session(loop)
            assumeTrue(server != null, "no session bus")
            val client = DBusConnection.session(loop)!!
            server!!.use { client.use {
                fun until(done: () -> Boolean) {
                    val end = System.nanoTime() + 5_000_000_000
                    while (!done() && System.nanoTime() < end) loop.dispatch(20)
                    check(done()) { "timed out" }
                }
                until { server.uniqueName != null && client.uniqueName != null }
                server.export("/dev/caulis/Test", "dev.caulis.Test", mapOf(
                    "Props" to DBusMethod("", "a{sv}") { listOf(mapOf("Volume" to Variant("i", 40), "Name" to Variant("s", "x"))) },
                    "Ignore" to DBusMethod("", "") { emptyList() },
                    "Write" to DBusMethod("h", "") { call ->
                        java.lang.foreign.Arena.ofConfined().use { arena -> (call.body[0] as Fd).write(arena.allocate(1)) }
                        emptyList()
                    },
                ))
                val name = server.uniqueName!!
                var props: Map<Any?, Any?>? = null
                @Suppress("UNCHECKED_CAST")
                client.call(name, ObjectPath("/dev/caulis/Test"), "dev.caulis.Test", "Props") { reply ->
                    props = (reply.body.firstOrNull() as List<List<Any?>>?)?.associate { it[0] to (it[1] as Variant).value }
                }
                // A descriptor sent along with no "h" for it is not handed to the next call.
                val (stray, strayWrite) = Fd.pipe()
                val (read, write) = Fd.pipe()
                var done = 0
                client.call(name, ObjectPath("/dev/caulis/Test"), "dev.caulis.Test", "Ignore", fds = listOf(strayWrite)) { done++ }
                client.call(name, ObjectPath("/dev/caulis/Test"), "dev.caulis.Test", "Write", "h", listOf(0), fds = listOf(write)) { done++ }
                strayWrite.close()
                write.close()
                until { props != null && done == 2 }
                assertEquals(mapOf<Any?, Any?>("Volume" to 40, "Name" to "x"), props)
                read.use { stray.use {
                    read.setNonBlocking()
                    java.lang.foreign.Arena.ofConfined().use { arena -> assertEquals(1L, read.read(arena.allocate(8)), "written into its own descriptor") }
                } }
            } }
        }
    }

    @Test
    fun `a big byte array and a burst of messages arrive whole, the bytes kept compact`() {
        EventLoop().use { loop ->
            val server = DBusConnection.session(loop)
            assumeTrue(server != null, "no session bus")
            val client = DBusConnection.session(loop)!!
            server!!.use { client.use {
                fun until(done: () -> Boolean) {
                    val end = System.nanoTime() + 20_000_000_000
                    while (!done() && System.nanoTime() < end) loop.dispatch(20)
                    check(done()) { "timed out" }
                }
                until { server.uniqueName != null && client.uniqueName != null }
                var received: List<*>? = null
                var calls = 0
                server.export("/dev/caulis/Test", "dev.caulis.Test", mapOf(
                    "Picture" to DBusMethod("ay", "u") { call -> val bytes = call.body[0] as List<*>; received = bytes; listOf(bytes.size) },
                    "Ping" to DBusMethod("u", "u") { call -> calls++; listOf(call.body[0]) },
                ))
                val name = server.uniqueName!!
                // (A notification's screenshot: 4 MB, read in many pieces.)
                val picture = List(4 shl 20) { (it * 7) and 0xff }
                var answer: Int? = null
                client.call(name, ObjectPath("/dev/caulis/Test"), "dev.caulis.Test", "Picture", "ay", listOf(picture)) { answer = it.body.firstOrNull() as Int? }
                val answers = ArrayList<Int>()
                repeat(100) { n -> client.call(name, ObjectPath("/dev/caulis/Test"), "dev.caulis.Test", "Ping", "u", listOf(n)) { answers += it.body.first() as Int } }
                until { answer != null && answers.size == 100 }
                assertEquals(picture.size, answer)
                assertEquals(picture, received, "every byte as sent, 0 to 255")
                assertTrue(received !is java.util.ArrayList<*>, "bytes, not a boxed number each")
                assertEquals((0 until 100).toList(), answers, "in order")
                assertEquals(100, calls)
            } }
        }
    }

    @Test
    fun `a message too big to keep is skipped and answered, and the connection goes on`() {
        val dir = java.nio.file.Files.createTempDirectory("caulis-bus")
        val socket = dir.resolve("bus")
        val config = dir.resolve("bus.conf")
        java.nio.file.Files.writeString(
            config,
            "<busconfig><type>session</type><listen>unix:path=$socket</listen><auth>EXTERNAL</auth>" +
                "<policy context=\"default\"><allow send_destination=\"*\" eavesdrop=\"true\"/><allow eavesdrop=\"true\"/><allow own=\"*\"/></policy>" +
                "<limit name=\"max_message_size\">134217728</limit></busconfig>",
        )
        val daemon = runCatching {
            ProcessBuilder("dbus-daemon", "--config-file=$config", "--nofork").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        }.getOrNull()
        try {
            assumeTrue(daemon != null, "no dbus-daemon")
            val ready = System.nanoTime() + 5_000_000_000
            while (!java.nio.file.Files.exists(socket) && System.nanoTime() < ready) Thread.sleep(20)
            EventLoop().use { loop ->
                val server = DBusConnection.open(loop, "unix:path=$socket")!!
                val client = DBusConnection.open(loop, "unix:path=$socket")!!
                server.use { client.use {
                    fun until(done: () -> Boolean) {
                        val end = System.nanoTime() + 60_000_000_000
                        while (!done() && System.nanoTime() < end) loop.dispatch(20)
                        check(done()) { "timed out" }
                    }
                    until { server.uniqueName != null && client.uniqueName != null }
                    var pictures = 0
                    val path = ObjectPath("/dev/caulis/Test")
                    server.export(path.value, "dev.caulis.Test", mapOf(
                        "Picture" to DBusMethod("ay", "u") { call -> pictures++; listOf((call.body[0] as List<*>).size) },
                        "Ping" to DBusMethod("u", "u") { call -> listOf(call.body[0]) },
                        "Huge" to DBusMethod("", "ay") { listOf(UnsignedBytes(ByteArray(30 shl 20))) },
                    ))
                    val name = server.uniqueName!!
                    var refused: String? = null
                    var pong: Int? = null
                    client.call(name, path, "dev.caulis.Test", "Picture", "ay", listOf(UnsignedBytes(ByteArray(30 shl 20)))) { refused = it.errorName ?: "answered" }
                    client.call(name, path, "dev.caulis.Test", "Ping", "u", listOf(7)) { pong = it.body.firstOrNull() as Int? }
                    until { refused != null && pong != null }
                    assertEquals("org.freedesktop.DBus.Error.LimitsExceeded", refused)
                    assertEquals(0, pictures)
                    assertEquals(7, pong)
                    var huge: String? = null
                    var again: Int? = null
                    client.call(name, path, "dev.caulis.Test", "Huge") { huge = it.errorName ?: "kept" }
                    client.call(name, path, "dev.caulis.Test", "Ping", "u", listOf(8)) { again = it.body.firstOrNull() as Int? }
                    until { huge != null && again != null }
                    assertEquals("org.freedesktop.DBus.Error.LimitsExceeded", huge)
                    assertEquals(8, again)
                } }
            }
        } finally {
            daemon?.destroy()
            daemon?.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `an exported object answers calls, says what it has, and sends signals`() {
        EventLoop().use { loop ->
            val server = DBusConnection.session(loop)
            assumeTrue(server != null, "no session bus")
            val client = DBusConnection.session(loop)!!
            server!!.use { client.use {
                fun until(done: () -> Boolean) {
                    val end = System.nanoTime() + 5_000_000_000
                    while (!done() && System.nanoTime() < end) loop.dispatch(20)
                    check(done()) { "timed out" }
                }
                until { server.uniqueName != null && client.uniqueName != null }
                server.export("/dev/caulis/Test", "dev.caulis.Test", mapOf(
                    "Add" to DBusMethod("ii", "i") { call -> listOf((call.body[0] as Int) + (call.body[1] as Int)) },
                    "Fail" to DBusMethod("", "") { throw DBusError("dev.caulis.Test.Error.No", "not today") },
                ))
                val name = server.uniqueName!!
                var sum: Int? = null
                var error: String? = null
                var missing: String? = null
                var xml: String? = null
                var signal: List<Any?>? = null
                client.onSignal("dev.caulis.Test", "Changed") { signal = it.body }
                client.call(name, ObjectPath("/dev/caulis/Test"), "dev.caulis.Test", "Add", "ii", listOf(2, 40)) { sum = it.body.firstOrNull() as Int? }
                client.call(name, ObjectPath("/dev/caulis/Test"), "dev.caulis.Test", "Fail") { error = it.errorName }
                client.call(name, ObjectPath("/dev/caulis/Test"), "dev.caulis.Test", "Nothing") { missing = it.errorName }
                client.call(name, ObjectPath("/dev/caulis/Test"), "org.freedesktop.DBus.Introspectable", "Introspect") { xml = it.body.firstOrNull() as String? }
                until { sum != null && error != null && missing != null && xml != null }
                assertEquals(42, sum)
                assertEquals("dev.caulis.Test.Error.No", error)
                assertEquals("org.freedesktop.DBus.Error.UnknownMethod", missing)
                assertTrue("<method name=\"Add\"><arg direction=\"in\" type=\"i\"/>" in xml!!, xml)
                Thread.sleep(200) // (the match rule reaches the bus first)
                loop.dispatch(50)
                server.emitSignal("/dev/caulis/Test", "dev.caulis.Test", "Changed", "s", listOf("hello"))
                until { signal != null }
                assertEquals(listOf<Any?>("hello"), signal)
            } }
        }
    }

    @Test
    fun `a signal from someone else than the sender asked for is not heard`() {
        EventLoop().use { loop ->
            val server = DBusConnection.session(loop)
            assumeTrue(server != null, "no session bus")
            val client = DBusConnection.session(loop)!!
            val forger = DBusConnection.session(loop)!!
            server!!.use { client.use { forger.use {
                fun until(done: () -> Boolean) {
                    val end = System.nanoTime() + 5_000_000_000
                    while (!done() && System.nanoTime() < end) loop.dispatch(20)
                    check(done()) { "timed out" }
                }
                until { server.uniqueName != null && client.uniqueName != null && forger.uniqueName != null }
                val name = "dev.caulis.SenderTest.p${ProcessHandle.current().pid()}"
                var owned: Boolean? = null
                server.requestName(name) { owned = it }
                until { owned != null }
                assumeTrue(owned == true, "the name $name could not be had")
                val heard = ArrayList<Any?>()
                val any = ArrayList<Any?>()
                client.onSignal("dev.caulis.SenderTest", "Changed", sender = name) { heard += it.body.firstOrNull() }
                client.onSignal("dev.caulis.SenderTest", "Changed") { any += it.body.firstOrNull() }
                Thread.sleep(200) // (the match rules and the owner's name reach us first)
                loop.dispatch(50)
                forger.emitSignal("/dev/caulis/Test", "dev.caulis.SenderTest", "Changed", "s", listOf("forged"))
                server.emitSignal("/dev/caulis/Test", "dev.caulis.SenderTest", "Changed", "s", listOf("real"))
                until { "real" in heard && any.size == 2 }
                Thread.sleep(100)
                loop.dispatch(20)
                assertEquals(listOf<Any?>("real"), heard, "only the owner of $name")
            } } }
        }
    }

    private companion object {
        const val LOGIN = "org.freedesktop.login1"
        const val MANAGER = "org.freedesktop.login1.Manager"
        const val MANAGER_PATH = "/org/freedesktop/login1"
    }

    @Test
    fun `told of one name's owner, the others' stay away`() {
        EventLoop().use { loop ->
            val listener = DBusConnection.session(loop)
            assumeTrue(listener != null, "no session bus")
            val other = DBusConnection.session(loop)!!
            listener!!.use { other.use {
                fun until(done: () -> Boolean) {
                    val end = System.nanoTime() + 5_000_000_000
                    while (!done() && System.nanoTime() < end) loop.dispatch(20)
                    check(done()) { "timed out" }
                }
                until { listener.uniqueName != null && other.uniqueName != null }
                val wanted = "dev.caulis.WantedName.p${ProcessHandle.current().pid()}"
                val otherName = "dev.caulis.OtherName.p${ProcessHandle.current().pid()}"
                val heard = ArrayList<Any?>()
                listener.onSignal("org.freedesktop.DBus", "NameOwnerChanged", "/org/freedesktop/DBus", "org.freedesktop.DBus", wanted) { heard += it.body[0] }
                var asked = 0
                listener.call("org.freedesktop.DBus", ObjectPath("/org/freedesktop/DBus"), "org.freedesktop.DBus", "GetId", "", emptyList()) { asked++ }
                until { asked == 1 }
                other.requestName(otherName) { asked++ }
                other.requestName(wanted) { asked++ }
                until { asked == 3 && heard.isNotEmpty() }
                assertEquals(listOf<Any?>(wanted), heard)
            } }
        }
    }
}
