package com.xiaoxiaole.game

import com.xiaoxiaole.game.data.SavedGameCodec
import com.xiaoxiaole.game.data.SavedSessionsState
import com.xiaoxiaole.game.engine.LevelRepository
import com.xiaoxiaole.game.engine.Match3Engine
import com.xiaoxiaole.game.model.GameMode
import com.xiaoxiaole.game.model.Pos
import com.xiaoxiaole.game.model.SpecialType
import com.xiaoxiaole.game.model.Tile
import com.xiaoxiaole.game.model.TileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SavedGameCodecTest {

    private val engine = Match3Engine()

    @Test
    fun campaignRoundTripPreservesVoidHolesSpecialsIceAndProgress() {
        val level9 = LevelRepository.getLevel(9) // 8x8 with 2x2 center VOID cutout
        var board = engine.createInitialBoard(level9, Random(123))

        // Place every SpecialType and iceLevel 1 & 2 on playable cells
        board = board
            .withReplacedCell(Pos(0, 0)) {
                it.copy(iceLevel = 2, tile = Tile(engine.nextTileId(), TileType.RED_HEART, SpecialType.STRIPED_H))
            }
            .withReplacedCell(Pos(0, 1)) {
                it.copy(iceLevel = 1, tile = Tile(engine.nextTileId(), TileType.BLUE_DIAMOND, SpecialType.STRIPED_V))
            }
            .withReplacedCell(Pos(1, 0)) {
                it.copy(iceLevel = 0, tile = Tile(engine.nextTileId(), TileType.GOLD_STAR, SpecialType.WRAPPED))
            }
            .withReplacedCell(Pos(1, 1)) {
                it.copy(iceLevel = 2, tile = Tile(engine.nextTileId(), TileType.PURPLE_HEX, SpecialType.RAINBOW))
            }

        val collected = mapOf(TileType.GREEN_LEAF to 11, TileType.GOLD_STAR to 7)
        val session = SavedGameCodec.fromActiveBoard(
            mode = GameMode.CAMPAIGN,
            levelId = 9,
            endlessWave = 1,
            board = board,
            score = 2680,
            movesLeft = 14,
            hammersLeft = 1,
            shufflesLeft = 0,
            collectedCounts = collected,
            savedAtMillis = 1735521100000L
        )
        assertNotNull(session)
        val encoded = SavedGameCodec.encode(session!!)
        val decoded = SavedGameCodec.decode(encoded)
        assertNotNull("Valid encoded campaign session must decode cleanly", decoded)
        assertEquals(session, decoded)
        assertEquals(5, decoded!!.iceRemaining)

        val restoredBoard = SavedGameCodec.toBoard(decoded) { engine.nextTileId() }
        assertEquals(board.rows, restoredBoard.rows)
        assertEquals(board.cols, restoredBoard.cols)

        for (r in 0 until board.rows) {
            for (c in 0 until board.cols) {
                val orig = board.cellAt(Pos(r, c))
                val rest = restoredBoard.cellAt(Pos(r, c))
                assertEquals(orig.playable, rest.playable)
                assertEquals(orig.iceLevel, rest.iceLevel)
                assertEquals(orig.tile?.type, rest.tile?.type)
                assertEquals(orig.tile?.special, rest.tile?.special)
            }
        }
    }

    @Test
    fun endlessRoundTripAndLatestSelectionWork() {
        val endlessCfg = LevelRepository.endlessConfig(wave = 4)
        val board = engine.createInitialBoard(endlessCfg, Random(77))
        val endlessSession = SavedGameCodec.fromActiveBoard(
            mode = GameMode.ENDLESS,
            levelId = 0,
            endlessWave = 4,
            board = board,
            score = 9200,
            movesLeft = 22,
            hammersLeft = 2,
            shufflesLeft = 1,
            collectedCounts = mapOf(TileType.COCOA_BEAR to 19),
            savedAtMillis = 2000L
        )!!
        val decoded = SavedGameCodec.decode(SavedGameCodec.encode(endlessSession))
        assertEquals(endlessSession, decoded)

        val olderCampaign = SavedGameCodec.fromActiveBoard(
            mode = GameMode.CAMPAIGN,
            levelId = 1,
            endlessWave = 1,
            board = engine.createInitialBoard(LevelRepository.getLevel(1), Random(1)),
            score = 120,
            movesLeft = 17,
            hammersLeft = 1,
            shufflesLeft = 2,
            collectedCounts = emptyMap(),
            savedAtMillis = 1000L
        )!!
        val state = SavedSessionsState(campaign = olderCampaign, endless = decoded)
        assertEquals(GameMode.ENDLESS, state.latest?.mode)
    }

    @Test
    fun fromActiveBoardRejectsNullPlayableTilesAndZeroMoves() {
        val cfg = LevelRepository.getLevel(1)
        val board = engine.createInitialBoard(cfg, Random(5))
        val midPopBoard = board.withReplacedCell(Pos(2, 2)) { it.copy(tile = null) }

        assertNull(
            "Mid-pop board with null playable tile must not be saved",
            SavedGameCodec.fromActiveBoard(
                mode = GameMode.CAMPAIGN,
                levelId = 1,
                endlessWave = 1,
                board = midPopBoard,
                score = 300,
                movesLeft = 10,
                hammersLeft = 2,
                shufflesLeft = 2,
                collectedCounts = emptyMap()
            )
        )

        assertNull(
            "Finished board with 0 moves must not be saved",
            SavedGameCodec.fromActiveBoard(
                mode = GameMode.CAMPAIGN,
                levelId = 1,
                endlessWave = 1,
                board = board,
                score = 300,
                movesLeft = 0,
                hammersLeft = 2,
                shufflesLeft = 2,
                collectedCounts = emptyMap()
            )
        )
    }

    @Test
    fun corruptOrTamperedSavedSessionReturnsNull() {
        val cfg = LevelRepository.getLevel(2)
        val board = engine.createInitialBoard(cfg, Random(9))
        val session = SavedGameCodec.fromActiveBoard(
            mode = GameMode.CAMPAIGN,
            levelId = 2,
            endlessWave = 1,
            board = board,
            score = 450,
            movesLeft = 15,
            hammersLeft = 2,
            shufflesLeft = 2,
            collectedCounts = emptyMap(),
            savedAtMillis = 12345L
        )!!
        val valid = SavedGameCodec.encode(session)
        assertTrue(valid.startsWith("SG1|"))

        // Tamper score without updating checksum
        val tamperedScore = valid.replace("|450|", "|9999|")
        assertNull(SavedGameCodec.decode(tamperedScore))

        // Tamper checksum directly
        val badChecksum = valid.dropLast(1) + if (valid.last() == '0') '1' else '0'
        assertNull(SavedGameCodec.decode(badChecksum))

        // Truncated & junk inputs
        assertNull(SavedGameCodec.decode(""))
        assertNull(SavedGameCodec.decode("SG1|invalid"))
        assertNull(SavedGameCodec.decode(valid.substring(0, valid.length / 2)))
    }
}
