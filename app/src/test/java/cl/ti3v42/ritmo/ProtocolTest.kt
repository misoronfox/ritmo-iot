package cl.ti3v42.ritmo.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProtocolTest {

    @Test
    fun crc_vectors_from_spec() {
        // Vectores normativos (firmware/protocolo.md §2)
        assertEquals(0x71, Protocol.crc8("00,H,"))
        assertEquals(0xE6, Protocol.crc8("01,V,"))
        assertEquals(0x64, Protocol.crc8("02,T,8"))
    }

    @Test
    fun encode_matches_vectors() {
        assertEquals("\$00,H,*71\n", Protocol.encode(0x00, 'H', ""))
        assertEquals("\$01,V,*E6\n", Protocol.encode(0x01, 'V', ""))
        assertEquals("\$02,T,8*64\n", Protocol.encode(0x02, 'T', "8"))
    }

    @Test
    fun decode_round_trip() {
        val f = Protocol.decode("\$02,T,8*64")
        assertNotNull(f)
        assertEquals(0x02, f!!.seq)
        assertEquals('T', f.cmd)
        assertEquals("8", f.value)
    }

    @Test
    fun decode_rejects_bad_crc() {
        assertNull(Protocol.decode("\$00,H,*00"))
    }

    @Test
    fun decode_rejects_garbage() {
        assertNull(Protocol.decode("hola"))
        assertNull(Protocol.decode(""))
        assertNull(Protocol.decode("\$00,H,"))
    }
}
