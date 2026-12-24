package io.github.uraniummc

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/**
 * Keeps the built-in servers at the top of Minecraft's multiplayer list (servers.dat,
 * uncompressed NBT). Servers the player added stay below them. If the file cannot be
 * read it is left untouched.
 */
object DefaultServers {
    // Display name to address, in the order they appear.
    private val SERVERS = listOf(
        "Outplay SMP" to "outplaysmp.playsmp.xyz",
        "Clover SMP" to "cloversmp.playsmp.xyz"
    )

    private const val END = 0
    private const val STRING = 8
    private const val LIST = 9
    private const val COMPOUND = 10

    /** One saved server: its address and its complete compound payload. */
    private class Entry(val ip: String, val payload: ByteArray)

    @JvmStatic
    fun ensure(gameDir: File) {
        runCatching {
            gameDir.mkdirs()
            val file = File(gameDir, "servers.dat")
            val saved = if (file.length() > 0) read(file.readBytes()) else emptyList()

            val builtIn = SERVERS.map { (name, ip) ->
                saved.firstOrNull { it.ip.equals(ip, true) } ?: create(name, ip)
            }
            val others = saved.filter { entry -> SERVERS.none { it.second.equals(entry.ip, true) } }

            val temp = File(gameDir, "servers.dat.tmp")
            temp.writeBytes(write(builtIn + others))
            if (!temp.renameTo(file)) {
                temp.copyTo(file, true)
                temp.delete()
            }
        }
    }

    private fun read(bytes: ByteArray): List<Entry> {
        val input = DataInputStream(ByteArrayInputStream(bytes))
        require(input.readByte().toInt() == COMPOUND)
        input.readUTF()
        while (true) {
            val type = input.readByte().toInt()
            require(type != END) { "no server list" }
            val name = input.readUTF()
            if (type == LIST && name == "servers") {
                val itemType = input.readByte().toInt()
                val count = input.readInt()
                if (count <= 0) return emptyList()
                require(itemType == COMPOUND)
                return List(count) { readEntry(input) }
            }
            copy(input, DataOutputStream(ByteArrayOutputStream()), type)
        }
    }

    private fun readEntry(input: DataInputStream): Entry {
        val buffer = ByteArrayOutputStream()
        val output = DataOutputStream(buffer)
        var ip = ""
        while (true) {
            val type = input.readByte().toInt()
            output.writeByte(type)
            if (type == END) break
            val name = input.readUTF()
            output.writeUTF(name)
            if (type == STRING && name == "ip") {
                ip = input.readUTF()
                output.writeUTF(ip)
            } else copy(input, output, type)
        }
        return Entry(ip, buffer.toByteArray())
    }

    /** Copies one tag payload of the given type. */
    private fun copy(input: DataInputStream, output: DataOutputStream, type: Int) {
        fun bytes(count: Int) {
            val data = ByteArray(count)
            input.readFully(data)
            output.write(data)
        }
        fun length(): Int = input.readInt().also { output.writeInt(it) }

        when (type) {
            1 -> bytes(1)
            2 -> bytes(2)
            3, 5 -> bytes(4)
            4, 6 -> bytes(8)
            7 -> bytes(length())
            STRING -> output.writeUTF(input.readUTF())
            LIST -> {
                val itemType = input.readByte().toInt()
                output.writeByte(itemType)
                repeat(length()) { copy(input, output, itemType) }
            }
            COMPOUND -> while (true) {
                val child = input.readByte().toInt()
                output.writeByte(child)
                if (child == END) break
                output.writeUTF(input.readUTF())
                copy(input, output, child)
            }
            11 -> repeat(length()) { bytes(4) }
            12 -> repeat(length()) { bytes(8) }
            else -> error("unknown tag $type")
        }
    }

    private fun create(name: String, ip: String): Entry {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).apply {
            writeByte(STRING); writeUTF("name"); writeUTF(name)
            writeByte(STRING); writeUTF("ip"); writeUTF(ip)
            writeByte(END)
        }
        return Entry(ip, buffer.toByteArray())
    }

    private fun write(entries: List<Entry>): ByteArray {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).apply {
            writeByte(COMPOUND); writeUTF("")
            writeByte(LIST); writeUTF("servers")
            writeByte(COMPOUND); writeInt(entries.size)
            entries.forEach { write(it.payload) }
            writeByte(END)
        }
        return buffer.toByteArray()
    }
}
