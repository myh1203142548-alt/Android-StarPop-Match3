package com.xiaoxiaole.game

import com.xiaoxiaole.game.data.BackupDecodeResult
import com.xiaoxiaole.game.data.PlayerProgress
import com.xiaoxiaole.game.data.ProgressBackupCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressBackupCodecTest {

    @Test
    fun saveCodeRoundTripForDefaultAndRichProgress() {
        val defaultProgress = PlayerProgress()
        val defaultCode = ProgressBackupCodec.encodeToCode(defaultProgress)
        assertTrue(defaultCode.startsWith(ProgressBackupCodec.CODE_PREFIX))
        val decodedDefault = ProgressBackupCodec.decodeAny(defaultCode)
        assertTrue(decodedDefault is BackupDecodeResult.Success)
        assertEquals(defaultProgress, (decodedDefault as BackupDecodeResult.Success).progress)

        val richProgress = PlayerProgress(
            highestUnlockedLevel = 8,
            levelStars = mapOf(1 to 3, 2 to 2, 3 to 3, 4 to 1, 5 to 3, 6 to 2, 7 to 1),
            levelBestScores = mapOf(1 to 3800, 2 to 2900, 3 to 5100, 4 to 2100, 5 to 7000, 6 to 4300, 7 to 3000),
            endlessBestScore = 4200,
            endlessBestWave = 3,
            soundEnabled = false,
            hapticsEnabled = true
        )
        val richCode = ProgressBackupCodec.encodeToCode(richProgress)
        // Simulate copy/paste with whitespace and line wraps
        val messyInput = "  ${richCode.chunked(16).joinToString("\n")}  "
        val decodedRich = ProgressBackupCodec.decodeAny(messyInput)
        assertTrue(decodedRich is BackupDecodeResult.Success)
        assertEquals(richProgress, (decodedRich as BackupDecodeResult.Success).progress)
    }

    @Test
    fun jsonRoundTripForFullProgress() {
        val fullStars = (1..15).associateWith { if (it % 2 == 0) 2 else 3 }
        val fullScores = (1..15).associateWith { 1500 + it * 600 }
        val fullProgress = PlayerProgress(
            highestUnlockedLevel = 15,
            levelStars = fullStars,
            levelBestScores = fullScores,
            endlessBestScore = 18500,
            endlessBestWave = 7,
            soundEnabled = true,
            hapticsEnabled = false
        )
        val json = ProgressBackupCodec.encodeToJson(fullProgress)
        val decoded = ProgressBackupCodec.decodeAny(json)
        assertTrue(decoded is BackupDecodeResult.Success)
        assertEquals(fullProgress, (decoded as BackupDecodeResult.Success).progress)
    }

    @Test
    fun tamperedChecksumAndMalformedInputsAreRejected() {
        val progress = PlayerProgress(
            highestUnlockedLevel = 5,
            levelStars = mapOf(1 to 3, 2 to 3, 3 to 2, 4 to 2),
            levelBestScores = mapOf(1 to 3500, 2 to 4100, 3 to 3900, 4 to 3600),
            endlessBestScore = 2500,
            endlessBestWave = 2
        )

        val code = ProgressBackupCodec.encodeToCode(progress)
        val lastChar = code.last()
        val flippedChar = if (lastChar == '0') '1' else '0'
        val tamperedCode = code.dropLast(1) + flippedChar
        assertTrue(ProgressBackupCodec.decodeAny(tamperedCode) is BackupDecodeResult.Failure)

        val json = ProgressBackupCodec.encodeToJson(progress)
        val tamperedJson = json.replace("\"highestUnlockedLevel\": 5", "\"highestUnlockedLevel\": 15")
        assertTrue(ProgressBackupCodec.decodeAny(tamperedJson) is BackupDecodeResult.Failure)

        assertTrue(ProgressBackupCodec.decodeAny("") is BackupDecodeResult.Failure)
        assertTrue(ProgressBackupCodec.decodeAny("   \n ") is BackupDecodeResult.Failure)
        assertTrue(ProgressBackupCodec.decodeAny("random text") is BackupDecodeResult.Failure)
        assertTrue(ProgressBackupCodec.decodeAny("{\"version\": 99}") is BackupDecodeResult.Failure)
    }

    @Test
    fun sanitizeClampsOutOfRangeValues() {
        val sanitized = ProgressBackupCodec.sanitizeProgress(
            highestUnlockedLevel = 99,
            levelStars = mapOf(0 to 3, 1 to 5, 2 to 0, 20 to 3),
            levelBestScores = mapOf(1 to -100, 2 to 2400, 18 to 9999),
            endlessBestScore = -50,
            endlessBestWave = 0,
            soundEnabled = true,
            hapticsEnabled = false,
            totalCampaignLevels = 15
        )
        assertEquals(15, sanitized.highestUnlockedLevel)
        assertEquals(mapOf(1 to 3), sanitized.levelStars)
        assertEquals(mapOf(2 to 2400), sanitized.levelBestScores)
        assertEquals(0, sanitized.endlessBestScore)
        assertEquals(1, sanitized.endlessBestWave)
    }
}
