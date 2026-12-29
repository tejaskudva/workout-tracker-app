package com.workouttracker.app

import com.workouttracker.app.data.local.JsonListCodec
import com.workouttracker.app.data.local.entity.SetEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonListCodecTest {
    @Test
    fun stringListRoundTrips() {
        val tags = listOf("push", "chest", "compound")
        val encoded = JsonListCodec.encodeStringList(tags)
        assertEquals(tags, JsonListCodec.decodeStringList(encoded))
    }

    @Test
    fun blankOrNullStringListReturnsEmpty() {
        assertTrue(JsonListCodec.decodeStringList(null).isEmpty())
        assertTrue(JsonListCodec.decodeStringList("").isEmpty())
    }

    @Test
    fun setsRoundTrip() {
        val sets = listOf(SetEntry(20.0, 10), SetEntry(22.5, 8))
        val encoded = JsonListCodec.encodeSets(sets)
        assertEquals(sets, JsonListCodec.decodeSets(encoded))
    }
}
