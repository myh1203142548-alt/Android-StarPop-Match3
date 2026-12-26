package com.xiaoxiaole.game.data

import java.util.zip.CRC32

sealed class BackupDecodeResult {
    data class Success(val progress: PlayerProgress) : BackupDecodeResult()
    data class Failure(val reason: String) : BackupDecodeResult()
}

object ProgressBackupCodec {
    const val FORMAT_VERSION = 1
    const val CODE_PREFIX = "XXLS1-"
    private const val APP_TAG = "StarPopMatch3"

    private const val URL_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    private val reverseAlphabet: IntArray = IntArray(128) { -1 }.apply {
        for (i in URL_ALPHABET.indices) {
            this[URL_ALPHABET[i].code] = i
        }
    }

    fun canonicalPayload(progress: PlayerProgress): String {
        val starsCsv = progress.levelStars.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        val scoresCsv = progress.levelBestScores.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        val soundInt = if (progress.soundEnabled) 1 else 0
        val hapticsInt = if (progress.hapticsEnabled) 1 else 0
        return "v$FORMAT_VERSION|${progress.highestUnlockedLevel}|${progress.endlessBestScore}|" +
            "${progress.endlessBestWave}|$soundInt|$hapticsInt|$starsCsv|$scoresCsv"
    }

    fun crc32Hex(canonical: String): String {
        val crc = CRC32()
        crc.update(canonical.toByteArray(Charsets.UTF_8))
        return crc.value.toString(16).padStart(8, '0')
    }

    fun encodeToCode(progress: PlayerProgress): String {
        val canonical = canonicalPayload(progress)
        val encoded = base64UrlEncode(canonical.toByteArray(Charsets.UTF_8))
        return "$CODE_PREFIX$encoded-${crc32Hex(canonical)}"
    }

    fun encodeToJson(progress: PlayerProgress): String {
        val canonical = canonicalPayload(progress)
        val checksum = crc32Hex(canonical)
        val starsBody = progress.levelStars.entries
            .sortedBy { it.key }
            .joinToString(", ") { "\"${it.key}\": ${it.value}" }
        val scoresBody = progress.levelBestScores.entries
            .sortedBy { it.key }
            .joinToString(", ") { "\"${it.key}\": ${it.value}" }

        return buildString {
            appendLine("{")
            appendLine("  \"app\": \"$APP_TAG\",")
            appendLine("  \"version\": $FORMAT_VERSION,")
            appendLine("  \"highestUnlockedLevel\": ${progress.highestUnlockedLevel},")
            appendLine("  \"levelStars\": {$starsBody},")
            appendLine("  \"levelBestScores\": {$scoresBody},")
            appendLine("  \"endlessBestScore\": ${progress.endlessBestScore},")
            appendLine("  \"endlessBestWave\": ${progress.endlessBestWave},")
            appendLine("  \"soundEnabled\": ${progress.soundEnabled},")
            appendLine("  \"hapticsEnabled\": ${progress.hapticsEnabled},")
            appendLine("  \"checksum\": \"$checksum\"")
            append("}")
        }
    }

    fun decodeAny(rawInput: String, totalCampaignLevels: Int = 15): BackupDecodeResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return BackupDecodeResult.Failure("存档内容为空")
        }
        if (trimmed.startsWith("{")) {
            return decodeJson(trimmed, totalCampaignLevels)
        }
        val compact = trimmed.filterNot { it.isWhitespace() }
        if (compact.startsWith(CODE_PREFIX)) {
            return decodeCode(compact, totalCampaignLevels)
        }
        return BackupDecodeResult.Failure("无法识别的存档格式，请粘贴完整存档码或选择 .json 存档文件")
    }

    private fun decodeCode(compact: String, totalCampaignLevels: Int): BackupDecodeResult {
        val body = compact.removePrefix(CODE_PREFIX)
        val lastDash = body.lastIndexOf('-')
        if (lastDash <= 0 || lastDash >= body.length - 1) {
            return BackupDecodeResult.Failure("存档码格式不完整")
        }
        val payloadB64 = body.substring(0, lastDash)
        val providedChecksum = body.substring(lastDash + 1).lowercase()

        val bytes = base64UrlDecode(payloadB64)
            ?: return BackupDecodeResult.Failure("存档码包含无效字符")
        val canonical = bytes.toString(Charsets.UTF_8)

        if (providedChecksum != crc32Hex(canonical)) {
            return BackupDecodeResult.Failure("存档校验失败，内容可能被截断或损坏")
        }

        val parts = canonical.split('|')
        if (parts.size != 8 || parts[0] != "v$FORMAT_VERSION") {
            return BackupDecodeResult.Failure("不支持的存档版本或数据结构")
        }

        val highest = parts[1].toIntOrNull()
            ?: return BackupDecodeResult.Failure("存档关卡字段无效")
        val endlessScore = parts[2].toIntOrNull()
            ?: return BackupDecodeResult.Failure("存档无尽分数字段无效")
        val endlessWave = parts[3].toIntOrNull()
            ?: return BackupDecodeResult.Failure("存档波次字段无效")
        val sound = when (parts[4]) {
            "1" -> true
            "0" -> false
            else -> return BackupDecodeResult.Failure("存档音效字段无效")
        }
        val haptics = when (parts[5]) {
            "1" -> true
            "0" -> false
            else -> return BackupDecodeResult.Failure("存档震动字段无效")
        }
        val rawStars = parseIntPairCsv(parts[6])
            ?: return BackupDecodeResult.Failure("存档星数映射无效")
        val rawScores = parseIntPairCsv(parts[7])
            ?: return BackupDecodeResult.Failure("存档分数字段无效")

        return BackupDecodeResult.Success(
            sanitizeProgress(
                highestUnlockedLevel = highest,
                levelStars = rawStars,
                levelBestScores = rawScores,
                endlessBestScore = endlessScore,
                endlessBestWave = endlessWave,
                soundEnabled = sound,
                hapticsEnabled = haptics,
                totalCampaignLevels = totalCampaignLevels
            )
        )
    }

    private fun decodeJson(jsonText: String, totalCampaignLevels: Int): BackupDecodeResult {
        val obj = parseSimpleJsonObject(jsonText)
            ?: return BackupDecodeResult.Failure("JSON 存档格式解析失败")

        val version = (obj["version"] as? Number)?.toInt()
            ?: return BackupDecodeResult.Failure("存档缺少版本号")
        if (version != FORMAT_VERSION) {
            return BackupDecodeResult.Failure("不支持的存档版本：$version")
        }

        val highest = (obj["highestUnlockedLevel"] as? Number)?.toInt()
            ?: return BackupDecodeResult.Failure("存档缺少已解锁关卡字段")
        val endlessScore = (obj["endlessBestScore"] as? Number)?.toInt()
            ?: return BackupDecodeResult.Failure("存档缺少无尽最高分字段")
        val endlessWave = (obj["endlessBestWave"] as? Number)?.toInt()
            ?: return BackupDecodeResult.Failure("存档缺少无尽波次字段")
        val sound = (obj["soundEnabled"] as? Boolean)
            ?: return BackupDecodeResult.Failure("存档缺少音效设置字段")
        val haptics = (obj["hapticsEnabled"] as? Boolean)
            ?: return BackupDecodeResult.Failure("存档缺少震动设置字段")

        val rawStarsObj = obj["levelStars"] as? Map<*, *>
            ?: return BackupDecodeResult.Failure("存档缺少关卡星数")
        val rawScoresObj = obj["levelBestScores"] as? Map<*, *>
            ?: return BackupDecodeResult.Failure("存档缺少关卡得分")

        val rawStars = mutableMapOf<Int, Int>()
        for ((k, v) in rawStarsObj) {
            val id = (k as? String)?.toIntOrNull() ?: return BackupDecodeResult.Failure("关卡星数键无效")
            val stars = (v as? Number)?.toInt() ?: return BackupDecodeResult.Failure("关卡星数值无效")
            rawStars[id] = stars
        }

        val rawScores = mutableMapOf<Int, Int>()
        for ((k, v) in rawScoresObj) {
            val id = (k as? String)?.toIntOrNull() ?: return BackupDecodeResult.Failure("关卡得分键无效")
            val score = (v as? Number)?.toInt() ?: return BackupDecodeResult.Failure("关卡得分子值无效")
            rawScores[id] = score
        }

        val rawProgress = PlayerProgress(
            highestUnlockedLevel = highest,
            levelStars = rawStars,
            levelBestScores = rawScores,
            endlessBestScore = endlessScore,
            endlessBestWave = endlessWave,
            soundEnabled = sound,
            hapticsEnabled = haptics
        )
        val providedChecksum = (obj["checksum"] as? String)?.lowercase()
            ?: return BackupDecodeResult.Failure("存档缺少校验码")
        if (providedChecksum != crc32Hex(canonicalPayload(rawProgress))) {
            return BackupDecodeResult.Failure("存档校验失败，内容可能被截断或损坏")
        }

        return BackupDecodeResult.Success(
            sanitizeProgress(
                highestUnlockedLevel = highest,
                levelStars = rawStars,
                levelBestScores = rawScores,
                endlessBestScore = endlessScore,
                endlessBestWave = endlessWave,
                soundEnabled = sound,
                hapticsEnabled = haptics,
                totalCampaignLevels = totalCampaignLevels
            )
        )
    }

    internal fun sanitizeProgress(
        highestUnlockedLevel: Int,
        levelStars: Map<Int, Int>,
        levelBestScores: Map<Int, Int>,
        endlessBestScore: Int,
        endlessBestWave: Int,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        totalCampaignLevels: Int
    ): PlayerProgress {
        val cleanStars = levelStars
            .filter { (id, stars) -> id in 1..totalCampaignLevels && stars > 0 }
            .mapValues { (_, stars) -> stars.coerceIn(1, 3) }
        val cleanScores = levelBestScores
            .filter { (id, score) -> id in 1..totalCampaignLevels && score > 0 }
            .mapValues { (_, score) -> score.coerceAtLeast(0) }

        return PlayerProgress(
            highestUnlockedLevel = highestUnlockedLevel.coerceIn(1, totalCampaignLevels),
            levelStars = cleanStars,
            levelBestScores = cleanScores,
            endlessBestScore = endlessBestScore.coerceAtLeast(0),
            endlessBestWave = endlessBestWave.coerceAtLeast(1),
            soundEnabled = soundEnabled,
            hapticsEnabled = hapticsEnabled
        )
    }

    private fun parseIntPairCsv(csv: String): Map<Int, Int>? {
        if (csv.isEmpty()) return emptyMap()
        val result = mutableMapOf<Int, Int>()
        for (entry in csv.split(',')) {
            val idx = entry.indexOf(':')
            if (idx <= 0 || idx >= entry.length - 1) return null
            val k = entry.substring(0, idx).toIntOrNull() ?: return null
            val v = entry.substring(idx + 1).toIntOrNull() ?: return null
            result[k] = v
        }
        return result
    }

    internal fun base64UrlEncode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val sb = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val hasB1 = i + 1 < data.size
            val hasB2 = i + 2 < data.size
            val b1 = if (hasB1) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) data[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(URL_ALPHABET[(triple ushr 18) and 0x3F])
            sb.append(URL_ALPHABET[(triple ushr 12) and 0x3F])
            if (hasB1) sb.append(URL_ALPHABET[(triple ushr 6) and 0x3F])
            if (hasB2) sb.append(URL_ALPHABET[triple and 0x3F])
            i += 3
        }
        return sb.toString()
    }

    internal fun base64UrlDecode(text: String): ByteArray? {
        val clean = text.trimEnd('=')
        if (clean.isEmpty()) return ByteArray(0)
        if (clean.length % 4 == 1) return null

        val out = ByteArray((clean.length * 3) / 4)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = decodeChar(clean[i]) ?: return null
            val c1 = if (i + 1 < clean.length) decodeChar(clean[i + 1]) ?: return null else return null
            val c2 = if (i + 2 < clean.length) decodeChar(clean[i + 2]) ?: return null else -1
            val c3 = if (i + 3 < clean.length) decodeChar(clean[i + 3]) ?: return null else -1

            val b0 = (c0 shl 2) or (c1 ushr 4)
            out[outIdx++] = b0.toByte()

            if (c2 >= 0) {
                val b1 = ((c1 and 0x0F) shl 4) or (c2 ushr 2)
                out[outIdx++] = b1.toByte()
                if (c3 >= 0) {
                    val b2 = ((c2 and 0x03) shl 6) or c3
                    out[outIdx++] = b2.toByte()
                }
            }
            i += 4
        }
        return out
    }

    private fun decodeChar(ch: Char): Int? {
        val code = ch.code
        if (code !in 0 until 128) return null
        val v = reverseAlphabet[code]
        return if (v >= 0) v else null
    }

    // Minimal recursive-descent JSON object parser safe for JVM unit tests and Android API 24+
    private fun parseSimpleJsonObject(text: String): Map<String, Any?>? {
        var pos = 0

        fun skipWs() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }

        fun parseString(): String? {
            if (pos >= text.length || text[pos] != '"') return null
            pos++
            val sb = StringBuilder()
            while (pos < text.length) {
                val ch = text[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) return null
                        when (val esc = text[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) return null
                                val code = text.substring(pos, pos + 4).toIntOrNull(16) ?: return null
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> return null
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return null
        }

        fun parseNumber(): Number? {
            val start = pos
            if (pos < text.length && text[pos] == '-') pos++
            if (pos >= text.length || !text[pos].isDigit()) return null
            while (pos < text.length && text[pos].isDigit()) pos++
            return text.substring(start, pos).toLongOrNull()
        }

        fun parseValue(): Any? {
            skipWs()
            if (pos >= text.length) return INVALID_PARSE
            return when (text[pos]) {
                '"' -> parseString() ?: INVALID_PARSE
                '{' -> {
                    pos++
                    val map = linkedMapOf<String, Any?>()
                    skipWs()
                    if (pos < text.length && text[pos] == '}') {
                        pos++
                        return map
                    }
                    while (true) {
                        skipWs()
                        val key = parseString() ?: return INVALID_PARSE
                        skipWs()
                        if (pos >= text.length || text[pos] != ':') return INVALID_PARSE
                        pos++
                        val value = parseValue()
                        if (value === INVALID_PARSE) return INVALID_PARSE
                        map[key] = value
                        skipWs()
                        if (pos >= text.length) return INVALID_PARSE
                        when (text[pos]) {
                            ',' -> pos++
                            '}' -> {
                                pos++
                                return map
                            }
                            else -> return INVALID_PARSE
                        }
                    }
                }
                't' -> if (text.startsWith("true", pos)) {
                    pos += 4
                    true
                } else {
                    INVALID_PARSE
                }
                'f' -> if (text.startsWith("false", pos)) {
                    pos += 5
                    false
                } else {
                    INVALID_PARSE
                }
                'n' -> if (text.startsWith("null", pos)) {
                    pos += 4
                    null
                } else {
                    INVALID_PARSE
                }
                '-', in '0'..'9' -> parseNumber() ?: INVALID_PARSE
                else -> INVALID_PARSE
            }
        }

        val parsed = parseValue()
        skipWs()
        if (parsed === INVALID_PARSE || pos != text.length) return null
        @Suppress("UNCHECKED_CAST")
        return parsed as? Map<String, Any?>
    }

    private val INVALID_PARSE = Any()
}
