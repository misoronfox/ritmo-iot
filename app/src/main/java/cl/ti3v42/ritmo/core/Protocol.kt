package cl.ti3v42.ritmo.core

/**
 * Protocolo v2 (ver firmware/protocolo.md).
 * Trama: $<seq>,<CMD>,<VAL>*<CRC8>\n
 * CRC-8/SMBUS (poly 0x07, init 0x00) sobre "seq,CMD,VAL".
 */
object Protocol {
    const val SPP_UUID: String = "00001101-0000-1000-8000-00805F9B34FB"
    const val MAX_BODY = 20

    data class Frame(
        val seq: Int,
        val cmd: Char,
        val value: String
    )

    fun crc8(body: String): Int {
        var c = 0
        for (ch in body) {
            c = c xor (ch.code and 0xFF)
            repeat(8) {
                c = if ((c and 0x80) != 0) ((c shl 1) xor 0x07) and 0xFF else (c shl 1) and 0xFF
            }
        }
        return c and 0xFF
    }

    fun encode(seq: Int, cmd: Char, value: String = ""): String {
        val s = (seq and 0xFF).toString(16).uppercase().padStart(2, '0')
        val safe = value.filter { it in '0'..'9' || it in 'A'..'Z' || it in 'a'..'z' || it == '.' || it == '-' }
            .take(8)
        val body = "$s,$cmd,$safe"
        val crc = crc8(body).toString(16).uppercase().padStart(2, '0')
        return "\$$body*$crc\n"
    }

    fun decode(line: String): Frame? {
        val trimmed = line.trim()
        if (trimmed.length < 9 || !trimmed.startsWith('$')) return null
        val star = trimmed.lastIndexOf('*')
        if (star < 6 || star + 2 >= trimmed.length) return null
        val body = trimmed.substring(1, star)
        val crcStr = trimmed.substring(star + 1, star + 3)
        val expected = crcStr.toIntOrNull(16) ?: return null
        if (crc8(body) != expected) return null
        val parts = body.split(',', limit = 3)
        if (parts.size != 3) return null
        val seq = parts[0].toIntOrNull(16) ?: return null
        val cmd = parts[1].singleOrNull()?.uppercaseChar() ?: return null
        return Frame(seq = seq, cmd = cmd, value = parts[2])
    }
}
