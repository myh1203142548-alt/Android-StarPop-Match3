package com.xiaoxiaole.game

import com.xiaoxiaole.game.engine.LevelRepository
import com.xiaoxiaole.game.engine.Match3Engine
import com.xiaoxiaole.game.engine.SwapOutcome
import com.xiaoxiaole.game.model.Board
import com.xiaoxiaole.game.model.Cell
import com.xiaoxiaole.game.model.Pos
import com.xiaoxiaole.game.model.SpecialType
import com.xiaoxiaole.game.model.Tile
import com.xiaoxiaole.game.model.TileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class Match3EngineTest {

    private val engine = Match3Engine()

    private fun boardFromPattern(
        rows: List<String>,
        iceRows: List<String>? = null,
        specials: Map<Pos, SpecialType> = emptyMap()
    ): Board {
        val charToType = mapOf(
            'R' to TileType.RED_HEART,
            'G' to TileType.GOLD_STAR,
            'L' to TileType.GREEN_LEAF,
            'B' to TileType.BLUE_DIAMOND,
            'P' to TileType.PURPLE_HEX,
            'C' to TileType.COCOA_BEAR
        )
        val cells = rows.mapIndexed { r, line ->
            line.mapIndexed { c, ch ->
                val pos = Pos(r, c)
                if (ch == '#') {
                    Cell(pos = pos, playable = false, iceLevel = 0, tile = null)
                } else {
                    val ice = iceRows?.get(r)?.get(c)?.digitToIntOrNull() ?: 0
                    val sp = specials[pos] ?: SpecialType.NONE
                    val type = charToType[ch] ?: TileType.RED_HEART
                    Cell(
                        pos = pos,
                        playable = true,
                        iceLevel = ice,
                        tile = Tile(engine.nextTileId(), type, sp)
                    )
                }
            }
        }
        return Board(rows = rows.size, cols = rows.first().length, cells = cells)
    }

    @Test
    fun allCampaignAndEndlessLevelsInitializeCleanly() {
        val rng = Random(42)
        for (level in LevelRepository.campaignLevels) {
            val board = engine.createInitialBoard(level, rng)
            assertEquals(level.rows, board.rows)
            assertEquals(level.cols, board.cols)
            assertTrue("Level ${level.id} must have objectives", level.objectives.isNotEmpty())
            assertTrue(
                "Level ${level.id} must start with 0 pre-existing matches",
                engine.findMatchGroups(board).isEmpty()
            )
            assertNotNull(
                "Level ${level.id} must have at least 1 valid move",
                engine.findHint(board)
            )
            for (p in board.playablePositions()) {
                assertNotNull("Playable cell $p must have a tile", board.cellAt(p).tile)
            }
        }

        val endlessBoard = engine.createInitialBoard(LevelRepository.endlessConfig(1), rng)
        assertTrue(engine.findMatchGroups(endlessBoard).isEmpty())
        assertNotNull(engine.findHint(endlessBoard))
    }

    @Test
    fun horizontalAndVerticalThreeMatchWorks() {
        // Swapping (1,1) <-> (2,1) creates horizontal RRR at row 2: (2,0)(2,1)(2,2)
        val board = boardFromPattern(
            listOf(
                "BLPB",
                "PRLP",
                "RBRG",
                "LPBG"
            )
        )
        val outcome = engine.evaluateSwap(board, Pos(1, 1), Pos(2, 1))
        assertTrue(outcome is SwapOutcome.Valid)
        val valid = outcome as SwapOutcome.Valid
        assertTrue(Pos(2, 0) in valid.popStep.clearedPositions)
        assertTrue(Pos(2, 1) in valid.popStep.clearedPositions)
        assertTrue(Pos(2, 2) in valid.popStep.clearedPositions)
        assertNull(valid.boardAfterPop.cellAt(Pos(2, 0)).tile)
        assertEquals(3, valid.popStep.collectedDelta[TileType.RED_HEART])
    }

    @Test
    fun invalidSwapIsRejected() {
        val board = boardFromPattern(
            listOf(
                "RGBP",
                "BPRG",
                "GBPR",
                "PRGB"
            )
        )
        val outcome = engine.evaluateSwap(board, Pos(0, 0), Pos(0, 1))
        assertTrue(outcome is SwapOutcome.Invalid)
    }

    @Test
    fun fourMatchCreatesStripedSpecialAtSwappedPos() {
        // Row 1: R, R, B, R -> swapping (1,2) B with (0,2) R gives R R R R on row 1
        val board = boardFromPattern(
            listOf(
                "BPRG",
                "RRBR",
                "GLPB",
                "PBGL"
            )
        )
        val outcome = engine.evaluateSwap(board, Pos(0, 2), Pos(1, 2))
        assertTrue(outcome is SwapOutcome.Valid)
        val valid = outcome as SwapOutcome.Valid
        val spawned = valid.popStep.spawnedSpecials[Pos(1, 2)]
        assertNotNull("Expected striped special at (1,2)", spawned)
        assertEquals(SpecialType.STRIPED_V, spawned!!.special)
        assertEquals(spawned, valid.boardAfterPop.cellAt(Pos(1, 2)).tile)
    }

    @Test
    fun fiveInARowCreatesRainbowOrb() {
        // Row 1: R, R, B, R, R -> swap (0,2) R with (1,2) B -> 5 R in row 1
        val board = boardFromPattern(
            listOf(
                "BPRGB",
                "RRBRR",
                "GLPBG",
                "PBGLP",
                "GLPBG"
            )
        )
        val outcome = engine.evaluateSwap(board, Pos(0, 2), Pos(1, 2))
        assertTrue(outcome is SwapOutcome.Valid)
        val valid = outcome as SwapOutcome.Valid
        val spawned = valid.popStep.spawnedSpecials[Pos(1, 2)]
        assertNotNull(spawned)
        assertEquals(SpecialType.RAINBOW, spawned!!.special)
    }

    @Test
    fun tShapeFiveMatchCreatesWrappedSpecial() {
        // Swap (0,1) R down to (1,1) to form horizontal (1,0)(1,1)(1,2) AND vertical (1,1)(2,1)(3,1)
        val board = boardFromPattern(
            listOf(
                "BRGP",
                "RBRG",
                "PRLB",
                "GRPB"
            )
        )
        val outcome = engine.evaluateSwap(board, Pos(0, 1), Pos(1, 1))
        assertTrue(outcome is SwapOutcome.Valid)
        val valid = outcome as SwapOutcome.Valid
        val spawned = valid.popStep.spawnedSpecials[Pos(1, 1)]
        assertNotNull("T-shape match must spawn WRAPPED special", spawned)
        assertEquals(SpecialType.WRAPPED, spawned!!.special)
    }

    @Test
    fun rainbowDoesNotMatchRegularColorRuns() {
        val board = boardFromPattern(
            rows = listOf(
                "RRRG",
                "BLPB",
                "GPBL",
                "PBLG"
            ),
            specials = mapOf(Pos(0, 1) to SpecialType.RAINBOW)
        )
        val groups = engine.findMatchGroups(board)
        assertTrue("RAINBOW tile must not form a regular 3-match", groups.isEmpty())
    }

    @Test
    fun rainbowPlusRegularClearsAllMatchingColor() {
        val board = boardFromPattern(
            rows = listOf(
                "RGBR",
                "BRGB",
                "PBLP",
                "RGLB"
            ),
            specials = mapOf(Pos(0, 0) to SpecialType.RAINBOW)
        )
        // Swap RAINBOW at (0,0) with BLUE_DIAMOND at (1,0)
        val outcome = engine.evaluateSwap(board, Pos(0, 0), Pos(1, 0))
        assertTrue(outcome is SwapOutcome.Valid)
        val valid = outcome as SwapOutcome.Valid
        // All BLUE_DIAMOND tiles should be cleared: (0,2), (1,0), (1,3), (2,1), (3,3)
        assertTrue(Pos(0, 2) in valid.popStep.clearedPositions)
        assertTrue(Pos(1, 3) in valid.popStep.clearedPositions)
        assertTrue(Pos(2, 1) in valid.popStep.clearedPositions)
        assertTrue(Pos(3, 3) in valid.popStep.clearedPositions)
        assertTrue(Pos(0, 0) in valid.popStep.clearedPositions)
        assertEquals(5, valid.popStep.collectedDelta[TileType.BLUE_DIAMOND])
    }

    @Test
    fun specialCombosAndChainReactionsWork() {
        // Striped + Wrapped at (1,1) <-> (1,2) -> 3 rows (0..2) + 3 cols (1..3)
        val board = boardFromPattern(
            rows = listOf(
                "RGBPL",
                "BLPGR",
                "PGRBL",
                "LRBPG",
                "GBLRP"
            ),
            specials = mapOf(
                Pos(1, 1) to SpecialType.STRIPED_H,
                Pos(1, 2) to SpecialType.WRAPPED
            )
        )
        val outcome = engine.evaluateSwap(board, Pos(1, 1), Pos(1, 2))
        assertTrue(outcome is SwapOutcome.Valid)
        val valid = outcome as SwapOutcome.Valid
        assertTrue(Pos(0, 0) in valid.popStep.clearedPositions)
        assertTrue(Pos(4, 2) in valid.popStep.clearedPositions)

        // Chain reaction: striped H at (2,0) hits wrapped at (2,3) which hits row/col around (2,3)
        val chainBoard = boardFromPattern(
            rows = listOf(
                "BPLG",
                "RRBR",
                "RBLP",
                "PGBL"
            ),
            specials = mapOf(
                Pos(2, 0) to SpecialType.STRIPED_H,
                Pos(2, 3) to SpecialType.WRAPPED
            )
        )
        // Hammer (2,0) triggers horizontal row 2 -> hits wrapped (2,3) -> explodes 3x3 around (2,3) including (3,2)
        val hammer = engine.resolveHammer(chainBoard, Pos(2, 0))
        assertTrue(hammer.valid)
        assertTrue(Pos(2, 1) in hammer.popStep!!.clearedPositions)
        assertTrue(Pos(3, 2) in hammer.popStep!!.clearedPositions)
        assertTrue(Pos(1, 3) in hammer.popStep!!.clearedPositions)
    }

    @Test
    fun iceDecrementsLayerByLayer() {
        val board = boardFromPattern(
            rows = listOf(
                "BPRG",
                "RRBR",
                "GLPB",
                "PBGL"
            ),
            iceRows = listOf(
                "0000",
                "2101",
                "0000",
                "0000"
            )
        )
        val outcome = engine.evaluateSwap(board, Pos(0, 2), Pos(1, 2)) as SwapOutcome.Valid
        // Row 1 had ice "2101" at cols 0,1,3 -> all 3 positions in 4-match decremented by 1
        assertEquals(1, outcome.boardAfterPop.cellAt(Pos(1, 0)).iceLevel)
        assertEquals(0, outcome.boardAfterPop.cellAt(Pos(1, 1)).iceLevel)
        assertEquals(0, outcome.boardAfterPop.cellAt(Pos(1, 3)).iceLevel)
    }

    @Test
    fun gravityFillsAcrossVoidHolesCleanly() {
        // Column 1 has a VOID hole at row 2 (`#`), row 3 was cleared (null tile)
        val board = boardFromPattern(
            rows = listOf(
                "RGB",
                "BLP",
                "P#G",
                "LBR"
            )
        )
        // Clear cell (3,1) and (1,1)
        val withHoles = board
            .withReplacedCell(Pos(3, 1)) { it.copy(tile = null) }
            .withReplacedCell(Pos(1, 1)) { it.copy(tile = null) }

        val result = engine.applyGravityAndRefill(withHoles, colorCount = 5, random = Random(7))
        assertNull("VOID cell must remain null", result.board.cellAt(Pos(2, 1)).tile)
        assertFalse(result.board.cellAt(Pos(2, 1)).playable)
        for (p in result.board.playablePositions()) {
            assertNotNull("Playable $p must be refilled after gravity", result.board.cellAt(p).tile)
        }
        // Tile originally at (0,1) should drop to (3,1) skipping the VOID at (2,1)
        assertEquals(board.cellAt(Pos(0, 1)).tile!!.id, result.board.cellAt(Pos(3, 1)).tile!!.id)
    }

    @Test
    fun deadlockDetectedAndShuffleRestoresPlayableMove() {
        // Alternating 4-color pattern with zero valid moves
        val deadBoard = boardFromPattern(
            listOf(
                "RGBP",
                "BPRG",
                "RGBP",
                "BPRG"
            )
        )
        assertNull("Crafted board should have no valid moves", engine.findHint(deadBoard))
        val shuffled = engine.shuffleBoard(deadBoard, Random(99))
        assertTrue("Shuffled board must have no immediate matches", engine.findMatchGroups(shuffled).isEmpty())
        assertNotNull("Shuffled board must have a valid hint", engine.findHint(shuffled))
    }
}
