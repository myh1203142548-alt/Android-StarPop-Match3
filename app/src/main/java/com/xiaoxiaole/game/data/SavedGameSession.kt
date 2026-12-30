package com.xiaoxiaole.game.data

import com.xiaoxiaole.game.engine.LevelRepository
import com.xiaoxiaole.game.model.Board
import com.xiaoxiaole.game.model.Cell
import com.xiaoxiaole.game.model.GameMode
import com.xiaoxiaole.game.model.Pos
import com.xiaoxiaole.game.model.SpecialType
import com.xiaoxiaole.game.model.Tile
import com.xiaoxiaole.game.model.TileType
import java.util.zip.CRC32

data class SavedCellData(
    val playable: Boolean,
    val iceLevel: Int,
    val tileType: TileType?,
    val special: SpecialType
)

data class SavedGameSession(
    val mode: GameMode,
    val levelId: Int,
    val endlessWave: Int,
    val score: Int,
    val movesLeft: Int,
    val hammersLeft: Int,
    val shufflesLeft: Int,
    val collectedCounts: Map<TileType, Int>,
    val rows: Int,
    val cols: Int,
    val cells: List<SavedCellData>,
    val savedAtMillis: Long
) {
    val iceRemaining: Int
        get() = cells.sumOf { if (it.playable && it.iceLevel > 0) it.iceLevel else 0 }
}

data class SavedSessionsState(
    val campaign: SavedGameSession? = null,
    val endless: SavedGameSession? = null
) {
    val latest: SavedGameSession?
        get() = when {
            campaign == null -> endless
            endless == null -> campaign
            campaign.savedAtMillis >= endless.savedAtMillis -> campaign
            else -> endless
        }
}

object SavedGameCodec {
    private const val VERSION_TAG = "SG1"

    private fun specialToCode(special: SpecialType): Char = when (special) {
        SpecialType.NONE -> 'N'
        SpecialType.STRIPED_H -> 'H'
        SpecialType.STRIPED_V -> 'V'
        SpecialType.WRAPPED -> 'W'
        SpecialType.RAINBOW -> 'R'
    }

    private fun codeToSpecial(code: Char): SpecialType? = when (code) {
        'N' -> SpecialType.NONE
        'H' -> SpecialType.STRIPED_H
        'V' -> SpecialType.STRIPED_V
        'W' -> SpecialType.WRAPPED
        'R' -> SpecialType.RAINBOW
        else -> null
    }

    private fun crc32Hex(canonical: String): String {
        val crc = CRC32()
        crc.update(canonical.toByteArray(Charsets.UTF_8))
        return crc.value.toString(16).padStart(8, '0')
    }

    fun fromActiveBoard(
        mode: GameMode,
        levelId: Int,
        endlessWave: Int,
        board: Board,
        score: Int,
        movesLeft: Int,
        hammersLeft: Int,
        shufflesLeft: Int,
        collectedCounts: Map<TileType, Int>,
        savedAtMillis: Long = System.currentTimeMillis()
    ): SavedGameSession? {
        if (movesLeft <= 0) return null
        val flattened = ArrayList<SavedCellData>(board.rows * board.cols)
        for (r in 0 until board.rows) {
            for (c in 0 until board.cols) {
                val cell = board.cells[r][c]
                if (!cell.playable) {
                    flattened.add(
                        SavedCellData(
                            playable = false,
                            iceLevel = 0,
                            tileType = null,
                            special = SpecialType.NONE
                        )
                    )
                } else {
                    val tile = cell.tile ?: return null
                    flattened.add(
                        SavedCellData(
                            playable = true,
                            iceLevel = cell.iceLevel.coerceIn(0, 2),
                            tileType = tile.type,
                            special = tile.special
                        )
                    )
                }
            }
        }

        return SavedGameSession(
            mode = mode,
            levelId = if (mode == GameMode.ENDLESS) 0 else levelId,
            endlessWave = endlessWave.coerceAtLeast(1),
            score = score.coerceAtLeast(0),
            movesLeft = movesLeft,
            hammersLeft = hammersLeft.coerceAtLeast(0),
            shufflesLeft = shufflesLeft.coerceAtLeast(0),
            collectedCounts = collectedCounts.filterValues { it > 0 },
            rows = board.rows,
            cols = board.cols,
            cells = flattened,
            savedAtMillis = savedAtMillis
        )
    }

    fun toBoard(session: SavedGameSession, nextTileId: () -> Long): Board {
        val grid = MutableList(session.rows) { r ->
            List(session.cols) { c ->
                val data = session.cells[r * session.cols + c]
                if (!data.playable) {
                    Cell(pos = Pos(r, c), playable = false, iceLevel = 0, tile = null)
                } else {
                    val type = data.tileType
                        ?: error("Playable cell ($r, $c) missing tileType in SavedGameSession")
                    Cell(
                        pos = Pos(r, c),
                        playable = true,
                        iceLevel = data.iceLevel.coerceIn(0, 2),
                        tile = Tile(
                            id = nextTileId(),
                            type = type,
                            special = data.special
                        )
                    )
                }
            }
        }
        return Board(rows = session.rows, cols = session.cols, cells = grid)
    }

    fun encode(session: SavedGameSession): String {
        val collectedCsv = session.collectedCounts.entries
            .filter { it.value > 0 }
            .sortedBy { it.key.ordinal }
            .joinToString(",") { "${it.key.ordinal}:${it.value}" }

        val cellsJoined = session.cells.joinToString(",") { cell ->
            if (!cell.playable) {
                "#"
            } else {
                val typeOrd = cell.tileType?.ordinal ?: return@joinToString "#"
                "$typeOrd${specialToCode(cell.special)}${cell.iceLevel.coerceIn(0, 2)}"
            }
        }

        val canonical = buildString {
            append(VERSION_TAG)
            append('|').append(session.mode.name)
            append('|').append(session.levelId)
            append('|').append(session.endlessWave)
            append('|').append(session.score)
            append('|').append(session.movesLeft)
            append('|').append(session.hammersLeft)
            append('|').append(session.shufflesLeft)
            append('|').append(session.savedAtMillis)
            append('|').append(session.rows)
            append('|').append(session.cols)
            append('|').append(collectedCsv)
            append('|').append(cellsJoined)
        }
        return "$canonical|${crc32Hex(canonical)}"
    }

    fun decode(raw: String, totalCampaignLevels: Int = LevelRepository.campaignLevels.size): SavedGameSession? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split('|')
        if (parts.size != 14 || parts[0] != VERSION_TAG) return null

        val lastPipe = trimmed.lastIndexOf('|')
        if (lastPipe <= 0 || lastPipe >= trimmed.length - 1) return null
        val canonical = trimmed.substring(0, lastPipe)
        val providedChecksum = parts[13].lowercase()
        if (providedChecksum != crc32Hex(canonical)) return null

        val mode = runCatching { GameMode.valueOf(parts[1]) }.getOrNull() ?: return null
        val levelId = parts[2].toIntOrNull() ?: return null
        val endlessWave = parts[3].toIntOrNull() ?: return null
        val score = parts[4].toIntOrNull() ?: return null
        val movesLeft = parts[5].toIntOrNull() ?: return null
        val hammersLeft = parts[6].toIntOrNull() ?: return null
        val shufflesLeft = parts[7].toIntOrNull() ?: return null
        val savedAtMillis = parts[8].toLongOrNull() ?: return null
        val rows = parts[9].toIntOrNull() ?: return null
        val cols = parts[10].toIntOrNull() ?: return null

        if (movesLeft <= 0 || score < 0 || endlessWave < 1 || hammersLeft < 0 || shufflesLeft < 0) {
            return null
        }

        val expectedConfig = when (mode) {
            GameMode.CAMPAIGN -> {
                if (levelId !in 1..totalCampaignLevels) return null
                LevelRepository.campaignLevels.firstOrNull { it.id == levelId } ?: return null
            }
            GameMode.ENDLESS -> {
                if (levelId != 0) return null
                LevelRepository.endlessConfig(endlessWave)
            }
        }

        if (rows != expectedConfig.rows || cols != expectedConfig.cols) return null

        val collectedCounts = mutableMapOf<TileType, Int>()
        val collectedCsv = parts[11]
        if (collectedCsv.isNotEmpty()) {
            for (entry in collectedCsv.split(',')) {
                val colon = entry.indexOf(':')
                if (colon <= 0 || colon >= entry.length - 1) return null
                val ord = entry.substring(0, colon).toIntOrNull() ?: return null
                val count = entry.substring(colon + 1).toIntOrNull() ?: return null
                val type = TileType.entries.getOrNull(ord) ?: return null
                if (count < 0) return null
                if (count > 0) collectedCounts[type] = count
            }
        }

        val tokens = parts[12].split(',')
        if (tokens.size != rows * cols) return null

        val cells = ArrayList<SavedCellData>(tokens.size)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val token = tokens[r * cols + c]
                val expectedPlayable = expectedConfig.playableMask[r][c] == '.'
                if (!expectedPlayable) {
                    if (token != "#") return null
                    cells.add(SavedCellData(false, 0, null, SpecialType.NONE))
                } else {
                    if (token.length != 3) return null
                    val typeOrd = token[0].digitToIntOrNull() ?: return null
                    val tileType = TileType.entries.getOrNull(typeOrd) ?: return null
                    val special = codeToSpecial(token[1]) ?: return null
                    val ice = token[2].digitToIntOrNull() ?: return null
                    if (ice !in 0..2) return null
                    cells.add(SavedCellData(true, ice, tileType, special))
                }
            }
        }

        return SavedGameSession(
            mode = mode,
            levelId = levelId,
            endlessWave = endlessWave,
            score = score,
            movesLeft = movesLeft,
            hammersLeft = hammersLeft,
            shufflesLeft = shufflesLeft,
            collectedCounts = collectedCounts,
            rows = rows,
            cols = cols,
            cells = cells,
            savedAtMillis = savedAtMillis
        )
    }
}
