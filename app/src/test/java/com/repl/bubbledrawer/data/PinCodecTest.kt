package com.repl.bubbledrawer.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** PinCodec round-trip + cap (scheduled overall round; pure JVM). */
class PinCodecTest {

    @Test
    fun roundTripKeepsOrderAndUsers() {
        val pins = listOf(PinnedRef("com.a", 0), PinnedRef("com.b", 10), PinnedRef("com.c"))
        val encoded = PinCodec.encode(pins)
        assertEquals("com.a#0;com.b#10;com.c#0", encoded)
        assertEquals(pins, PinCodec.decode(encoded))
    }

    @Test
    fun decodeSkipsGarbage() {
        val got = PinCodec.decode("com.a#0;;  ;#1;com.b")
        assertEquals(listOf(PinnedRef("com.a", 0), PinnedRef("com.b", 0)), got)
    }

    @Test
    fun legacyDuplicatesAreRemovedWithoutMergingTheClone() {
        val raw = "com.a#0;com.a#999;com.a;com.a#999"
        val unique = listOf(PinnedRef("com.a", 0), PinnedRef("com.a", 999))
        assertEquals(unique, PinCodec.decode(raw))
        assertEquals("com.a#0;com.a#999", PinCodec.encode(unique + unique))
    }

    @Test
    fun oneUnpinRemovesAllLegacyDuplicatesButKeepsTheClone() {
        var raw = "com.a#0;com.a#0;com.a#999"
        val store = PinStore(object : PinBackend {
            override fun read(): String = raw
            override fun write(value: String) { raw = value }
        })
        org.junit.Assert.assertFalse(store.toggle(com.repl.bubbledrawer.pinyin.BubbleApp("com.a", "A")))
        assertEquals(listOf(PinnedRef("com.a", 999)), store.pins())
    }

    @Test
    fun capAtSix() {
        val many = (1..9).map { PinnedRef("p$it") }
        assertEquals(9, many.size)
        // store applies the cap; codec itself is lossless, cap via take()
        assertEquals(6, many.take(PinCodec.MAX_PINS).size)
    }

    @Test
    fun plausiblePinsValidation() {
        org.junit.Assert.assertTrue(com.repl.bubbledrawer.xposed.PinSyncReceiver.isPlausiblePinsValue(""))
        org.junit.Assert.assertTrue(com.repl.bubbledrawer.xposed.PinSyncReceiver.isPlausiblePinsValue("com.tencent.mm#0"))
        org.junit.Assert.assertTrue(com.repl.bubbledrawer.xposed.PinSyncReceiver.isPlausiblePinsValue("com.tencent.mm#0;com.tencent.mobileqq#999;"))
        org.junit.Assert.assertFalse(com.repl.bubbledrawer.xposed.PinSyncReceiver.isPlausiblePinsValue("#0;com.bad"))
    }
}
