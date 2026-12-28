package com.gbz.os.backup

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BackupCodecTest {
    private fun payload(withNotes: Boolean = true) = BackupPayload(
        settings = JSONArray().put(JSONObject().put("key", "theme_id").put("type", "s").put("value", "emerald")),
        favorites = listOf(BackupFavorite("com.a", "home", 0), BackupFavorite("com.b", "dock", 0)),
        hidden = listOf("com.h"),
        folders = listOf(BackupFolder("Work", listOf("com.a"))),
        notes = if (withNotes) listOf(BackupNote("T", "B", true, 5L)) else null,
        reminders = if (withNotes) listOf(BackupReminder("R", 99L, false)) else null,
        createdAt = 123L, appVersion = "1.0.0",
    )

    @Test fun roundTrip() {
        val text = BackupCodec.encode(payload())
        val r = BackupCodec.decode(text) as DecodeResult.Ok
        assertEquals(2, r.preview.favorites); assertEquals(1, r.preview.hidden); assertEquals(1, r.preview.folders)
        assertEquals(1, r.preview.notes); assertEquals(1, r.preview.reminders); assertEquals(1, r.preview.schemaVersion)
        assertEquals("Work", r.payload.folders.single().name)
    }

    @Test fun notesOptional() {
        val r = BackupCodec.decode(BackupCodec.encode(payload(false))) as DecodeResult.Ok
        assertNull(r.preview.notes); assertNull(r.preview.reminders)
    }

    @Test fun rejectsGarbageAndWrongFormat() {
        assertTrue(BackupCodec.decode("not json") is DecodeResult.Error)
        assertTrue(BackupCodec.decode("{\"format\":\"other\",\"schemaVersion\":1}") is DecodeResult.Error)
        assertTrue(BackupCodec.decode("{}") is DecodeResult.Error)
    }

    @Test fun rejectsFutureSchema() {
        val e = BackupCodec.decode("{\"format\":\"gbz-os-backup\",\"schemaVersion\":99}") as DecodeResult.Error
        assertTrue(e.message.contains("newer"))
    }

    @Test fun rejectsInvalidFavoriteEntries() {
        val bad = "{\"format\":\"gbz-os-backup\",\"schemaVersion\":1,\"favorites\":[{\"packageName\":\"\",\"area\":\"home\"}]}"
        assertTrue(BackupCodec.decode(bad) is DecodeResult.Error)
        val bad2 = "{\"format\":\"gbz-os-backup\",\"schemaVersion\":1,\"favorites\":[{\"packageName\":\"x\",\"area\":\"nowhere\"}]}"
        assertTrue(BackupCodec.decode(bad2) is DecodeResult.Error)
    }

    @Test fun truncatedFileIsCorruption() {
        val text = BackupCodec.encode(payload())
        assertTrue(BackupCodec.decode(text.take(text.length / 2)) is DecodeResult.Error)
    }

    @Test fun encryptionRoundTripAndWrongPassword() {
        val plain = BackupCodec.encode(payload())
        val enc = BackupCodec.encrypt(plain, "correct horse".toCharArray())
        assertTrue(BackupCodec.isEncrypted(enc)); assertFalse(enc.contains("emerald"))
        assertTrue(BackupCodec.decode(enc) is DecodeResult.NeedsPassword)
        assertTrue(BackupCodec.decode(enc, "wrong".toCharArray()) is DecodeResult.Error)
        assertTrue(BackupCodec.decode(enc, "correct horse".toCharArray()) is DecodeResult.Ok)
    }

    @Test fun tamperedCiphertextFails() {
        val enc = JSONObject(BackupCodec.encrypt(BackupCodec.encode(payload()), "pw".toCharArray()))
        val data = enc.getString("data")
        enc.put("data", (if (data[0] == 'A') "B" else "A") + data.substring(1))
        assertTrue(BackupCodec.decode(enc.toString(), "pw".toCharArray()) is DecodeResult.Error)
    }
}
