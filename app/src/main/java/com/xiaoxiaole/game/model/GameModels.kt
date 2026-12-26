package com.xiaoxiaole.game.model

import kotlin.math.abs

enum class TileType(val displayName: String) {
    RED_HEART("草莓心"),
    GOLD_STAR("柠檬星"),
    GREEN_LEAF("青苹果"),
    BLUE_DIAMOND("蓝宝石"),
    PURPLE_HEX("葡萄晶"),
    COCOA_BEAR("焦糖熊")
}

enum class SpecialType {
    NONE,
    STRIPED_H,
    STRIPED_V,
    WRAPPED,
    RAINBOW
}

data class Tile(
    val id: Long,
    val type: TileType,
    val special: SpecialType = SpecialType.NONE
)

data class Pos(val row: Int, val col: Int) {
    fun isAdjacentTo(other: Pos): Boolean {
        val dr = abs(row - other.row)
        val dc = abs(col - other.col)
        return dr + dc == 1
    }
}

data class Cell(
    val pos: Pos,
    val playable: Boolean = true,
    val iceLevel: Int = 0,
    val tile: Tile? = null
)

data class Board(
    val rows: Int,
    val cols: Int,
    val cells: List<List<Cell>>
) {
    fun inBounds(pos: Pos): Boolean =
        pos.row in 0 until rows && pos.col in 0 until cols

    fun cellAt(pos: Pos): Cell = cells[pos.row][pos.col]

    fun cellOrNull(pos: Pos): Cell? =
        if (inBounds(pos)) cells[pos.row][pos.col] else null

    fun playablePositions(): List<Pos> = buildList {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (cells[r][c].playable) add(Pos(r, c))
            }
        }
    }

    fun iceRemaining(): Int {
        var total = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val cell = cells[r][c]
                if (cell.playable && cell.iceLevel > 0) {
                    total += cell.iceLevel
                }
            }
        }
        return total
    }

    fun iceCellCount(): Int {
        var count = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val cell = cells[r][c]
                if (cell.playable && cell.iceLevel > 0) {
                    count++
                }
            }
        }
        return count
    }

    fun withReplacedCell(pos: Pos, transform: (Cell) -> Cell): Board {
        val updatedRows = cells.mapIndexed { r, rowList ->
            if (r != pos.row) {
                rowList
            } else {
                rowList.mapIndexed { c, cell ->
                    if (c == pos.col) transform(cell) else cell
                }
            }
        }
        return copy(cells = updatedRows)
    }

    fun withUpdatedCells(updates: Map<Pos, Cell>): Board {
        if (updates.isEmpty()) return this
        val updatedRows = cells.mapIndexed { r, rowList ->
            rowList.mapIndexed { c, cell ->
                updates[Pos(r, c)] ?: cell
            }
        }
        return copy(cells = updatedRows)
    }
}

sealed class LevelObjective {
    data class ScoreTarget(val targetScore: Int) : LevelObjective()
    data class ClearIce(val initialIceLayers: Int) : LevelObjective()
    data class CollectTiles(val targets: Map<TileType, Int>) : LevelObjective()
}

data class LevelConfig(
    val id: Int,
    val title: String,
    val subtitle: String,
    val rows: Int,
    val cols: Int,
    val colorCount: Int,
    val maxMoves: Int,
    val playableMask: List<String>,
    val iceMask: List<String>,
    val objectives: List<LevelObjective>,
    val starScores: Triple<Int, Int, Int>
)

enum class GameMode {
    CAMPAIGN,
    ENDLESS
}

enum class GameStatus {
    PLAYING,
    WON,
    LOST
}

sealed class BlastCue {
    data class RowBeam(val row: Int) : BlastCue()
    data class ColBeam(val col: Int) : BlastCue()
    data class Explosion(val center: Pos, val radius: Int) : BlastCue()
    data class RainbowZap(val from: Pos, val targets: List<Pos>, val color: TileType) : BlastCue()
}

data class PopStep(
    val clearedPositions: Set<Pos>,
    val spawnedSpecials: Map<Pos, Tile>,
    val blastCues: List<BlastCue>,
    val scoreDelta: Int,
    val combo: Int,
    val iceBrokenPositions: Set<Pos>,
    val collectedDelta: Map<TileType, Int>
)

data class FallMove(
    val tileId: Long,
    val fromRow: Int,
    val toRow: Int,
    val col: Int
)

data class GravityResult(
    val board: Board,
    val moves: List<FallMove>
)
