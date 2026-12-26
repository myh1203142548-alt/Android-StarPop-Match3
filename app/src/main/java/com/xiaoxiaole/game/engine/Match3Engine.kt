package com.xiaoxiaole.game.engine

import com.xiaoxiaole.game.model.BlastCue
import com.xiaoxiaole.game.model.Board
import com.xiaoxiaole.game.model.Cell
import com.xiaoxiaole.game.model.FallMove
import com.xiaoxiaole.game.model.GravityResult
import com.xiaoxiaole.game.model.LevelConfig
import com.xiaoxiaole.game.model.PopStep
import com.xiaoxiaole.game.model.Pos
import com.xiaoxiaole.game.model.SpecialType
import com.xiaoxiaole.game.model.Tile
import com.xiaoxiaole.game.model.TileType
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

data class MatchGroup(
    val type: TileType,
    val positions: Set<Pos>,
    val spawnSpecial: SpecialType,
    val intersectionPositions: Set<Pos>
)

sealed class SwapOutcome {
    data object Invalid : SwapOutcome()
    data class Valid(
        val boardAfterPop: Board,
        val popStep: PopStep
    ) : SwapOutcome()
}

data class HammerOutcome(
    val valid: Boolean,
    val boardAfterPop: Board,
    val popStep: PopStep?
)

class Match3Engine(
    initialNextId: Long = 1L
) {
    private val nextIdCounter = AtomicLong(initialNextId)

    fun nextTileId(): Long = nextIdCounter.getAndIncrement()

    fun createInitialBoard(
        config: LevelConfig,
        random: Random = Random.Default
    ): Board {
        val availableTypes = TileType.entries.take(config.colorCount.coerceIn(3, TileType.entries.size))
        val rows = config.rows
        val cols = config.cols
        val grid = MutableList(rows) { r ->
            MutableList(cols) { c ->
                val playable = config.playableMask[r][c] == '.'
                val ice = if (playable) config.iceMask[r][c].digitToIntOrNull() ?: 0 else 0
                Cell(pos = Pos(r, c), playable = playable, iceLevel = ice, tile = null)
            }
        }

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (!grid[r][c].playable) continue
                val forbidden = mutableSetOf<TileType>()
                if (c >= 2 && grid[r][c - 1].playable && grid[r][c - 2].playable) {
                    val t1 = grid[r][c - 1].tile?.type
                    val t2 = grid[r][c - 2].tile?.type
                    if (t1 != null && t1 == t2) forbidden.add(t1)
                }
                if (r >= 2 && grid[r - 1][c].playable && grid[r - 2][c].playable) {
                    val t1 = grid[r - 1][c].tile?.type
                    val t2 = grid[r - 2][c].tile?.type
                    if (t1 != null && t1 == t2) forbidden.add(t1)
                }
                val candidates = availableTypes.filterNot { it in forbidden }
                val chosen = if (candidates.isNotEmpty()) {
                    candidates[random.nextInt(candidates.size)]
                } else {
                    availableTypes[random.nextInt(availableTypes.size)]
                }
                grid[r][c] = grid[r][c].copy(
                    tile = Tile(id = nextTileId(), type = chosen, special = SpecialType.NONE)
                )
            }
        }

        val initialBoard = Board(rows, cols, grid.map { it.toList() })
        return if (findHint(initialBoard) != null) {
            initialBoard
        } else {
            shuffleBoard(initialBoard, random)
        }
    }

    fun findMatchGroups(board: Board): List<MatchGroup> {
        data class Run(
            val type: TileType,
            val positions: List<Pos>,
            val isHorizontal: Boolean
        )

        val runs = mutableListOf<Run>()

        // Horizontal maximal runs
        for (r in 0 until board.rows) {
            var c = 0
            while (c < board.cols) {
                val cell = board.cells[r][c]
                val tile = cell.tile
                if (!cell.playable || tile == null || tile.special == SpecialType.RAINBOW) {
                    c++
                    continue
                }
                val type = tile.type
                val runPos = mutableListOf(Pos(r, c))
                var nc = c + 1
                while (nc < board.cols) {
                    val nextCell = board.cells[r][nc]
                    val nextTile = nextCell.tile
                    if (nextCell.playable && nextTile != null &&
                        nextTile.special != SpecialType.RAINBOW && nextTile.type == type
                    ) {
                        runPos.add(Pos(r, nc))
                        nc++
                    } else {
                        break
                    }
                }
                if (runPos.size >= 3) {
                    runs.add(Run(type, runPos, isHorizontal = true))
                }
                c = nc
            }
        }

        // Vertical maximal runs
        for (c in 0 until board.cols) {
            var r = 0
            while (r < board.rows) {
                val cell = board.cells[r][c]
                val tile = cell.tile
                if (!cell.playable || tile == null || tile.special == SpecialType.RAINBOW) {
                    r++
                    continue
                }
                val type = tile.type
                val runPos = mutableListOf(Pos(r, c))
                var nr = r + 1
                while (nr < board.rows) {
                    val nextCell = board.cells[nr][c]
                    val nextTile = nextCell.tile
                    if (nextCell.playable && nextTile != null &&
                        nextTile.special != SpecialType.RAINBOW && nextTile.type == type
                    ) {
                        runPos.add(Pos(nr, c))
                        nr++
                    } else {
                        break
                    }
                }
                if (runPos.size >= 3) {
                    runs.add(Run(type, runPos, isHorizontal = false))
                }
                r = nr
            }
        }

        if (runs.isEmpty()) return emptyList()

        // Merge intersecting runs of the same TileType using BFS
        val visited = BooleanArray(runs.size)
        val runPosSets = runs.map { it.positions.toSet() }
        val groups = mutableListOf<MatchGroup>()

        for (i in runs.indices) {
            if (visited[i]) continue
            visited[i] = true
            val queue = ArrayDeque<Int>()
            queue.add(i)
            val componentRuns = mutableListOf<Run>()

            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                componentRuns.add(runs[curr])
                for (j in runs.indices) {
                    if (!visited[j] && runs[j].type == runs[curr].type) {
                        if (runPosSets[curr].any { it in runPosSets[j] }) {
                            visited[j] = true
                            queue.add(j)
                        }
                    }
                }
            }

            val allPositions = mutableSetOf<Pos>()
            val horizPositions = mutableSetOf<Pos>()
            val vertPositions = mutableSetOf<Pos>()
            var maxH = 0
            var maxV = 0

            for (run in componentRuns) {
                allPositions.addAll(run.positions)
                if (run.isHorizontal) {
                    horizPositions.addAll(run.positions)
                    if (run.positions.size > maxH) maxH = run.positions.size
                } else {
                    vertPositions.addAll(run.positions)
                    if (run.positions.size > maxV) maxV = run.positions.size
                }
            }

            val intersections = horizPositions.intersect(vertPositions)
            val maxStraight = maxOf(maxH, maxV)

            val spawnSpecial = when {
                maxStraight >= 5 -> SpecialType.RAINBOW
                maxH >= 3 && maxV >= 3 -> SpecialType.WRAPPED
                maxH == 4 -> SpecialType.STRIPED_V // 4 horizontal clears vertical or vice versa; classic style: horizontal 4 -> vertical stripe or horizontal stripe, pick clear predictable direction
                maxV == 4 -> SpecialType.STRIPED_H
                else -> SpecialType.NONE
            }

            groups.add(
                MatchGroup(
                    type = runs[i].type,
                    positions = allPositions,
                    spawnSpecial = spawnSpecial,
                    intersectionPositions = intersections
                )
            )
        }

        return groups
    }

    fun evaluateSwap(
        board: Board,
        from: Pos,
        to: Pos,
        combo: Int = 1
    ): SwapOutcome {
        if (!board.inBounds(from) || !board.inBounds(to) || !from.isAdjacentTo(to)) {
            return SwapOutcome.Invalid
        }
        val cellA = board.cellAt(from)
        val cellB = board.cellAt(to)
        if (!cellA.playable || !cellB.playable) return SwapOutcome.Invalid
        val tileA = cellA.tile ?: return SwapOutcome.Invalid
        val tileB = cellB.tile ?: return SwapOutcome.Invalid

        // Perform candidate swap
        val swappedBoard = board.withUpdatedCells(
            mapOf(
                from to cellA.copy(tile = tileB),
                to to cellB.copy(tile = tileA)
            )
        )

        // Check special + special or rainbow + any direct combos first
        val directSpecialOutcome = evaluateDirectSpecialSwap(swappedBoard, from, to, tileB, tileA, combo)
        if (directSpecialOutcome != null) {
            return directSpecialOutcome
        }

        // Standard match evaluation
        val groups = findMatchGroups(swappedBoard)
        if (groups.isEmpty()) return SwapOutcome.Invalid

        val (afterPop, popStep) = resolveMatches(
            board = swappedBoard,
            groups = groups,
            preferredSpawnPositions = listOf(to, from),
            combo = combo
        )
        return SwapOutcome.Valid(afterPop, popStep)
    }

    private fun evaluateDirectSpecialSwap(
        swappedBoard: Board,
        from: Pos,
        to: Pos,
        tileNowAtFrom: Tile,
        tileNowAtTo: Tile,
        combo: Int
    ): SwapOutcome.Valid? {
        val spA = tileNowAtFrom.special
        val spB = tileNowAtTo.special
        if (spA == SpecialType.NONE && spB == SpecialType.NONE) return null

        // 1. Rainbow + Rainbow -> clears entire board
        if (spA == SpecialType.RAINBOW && spB == SpecialType.RAINBOW) {
            val allPlayable = swappedBoard.playablePositions().filter { swappedBoard.cellAt(it).tile != null }.toSet()
            val cues = listOf(
                BlastCue.RainbowZap(to, allPlayable.toList(), TileType.GOLD_STAR),
                BlastCue.Explosion(Pos(swappedBoard.rows / 2, swappedBoard.cols / 2), maxOf(swappedBoard.rows, swappedBoard.cols))
            )
            val (afterPop, popStep) = executeClearSet(
                board = swappedBoard,
                initialClear = allPlayable,
                spawnedSpecials = emptyMap(),
                initialCues = cues,
                preTriggeredSpecials = setOf(from, to),
                explicitSpecialActivations = 2,
                combo = combo
            )
            return SwapOutcome.Valid(afterPop, popStep)
        }

        // 2. Rainbow + Any other tile
        if (spA == SpecialType.RAINBOW || spB == SpecialType.RAINBOW) {
            val rainbowPos = if (spA == SpecialType.RAINBOW) from else to
            val otherPos = if (spA == SpecialType.RAINBOW) to else from
            val otherTile = if (spA == SpecialType.RAINBOW) tileNowAtTo else tileNowAtFrom
            val targetColor = otherTile.type

            val sameColorPositions = swappedBoard.playablePositions().filter { pos ->
                val t = swappedBoard.cellAt(pos).tile
                t != null && t.special != SpecialType.RAINBOW && t.type == targetColor
            }

            // Rainbow + Striped/Wrapped transforms all tiles of targetColor into specials before detonation
            var workingBoard = swappedBoard
            val extraCues = mutableListOf<BlastCue>(
                BlastCue.RainbowZap(rainbowPos, sameColorPositions, targetColor)
            )
            if (otherTile.special == SpecialType.STRIPED_H ||
                otherTile.special == SpecialType.STRIPED_V ||
                otherTile.special == SpecialType.WRAPPED
            ) {
                val updates = mutableMapOf<Pos, Cell>()
                sameColorPositions.forEachIndexed { idx, p ->
                    val cell = workingBoard.cellAt(p)
                    val existing = cell.tile ?: return@forEachIndexed
                    val convertedSpecial = when (otherTile.special) {
                        SpecialType.WRAPPED -> SpecialType.WRAPPED
                        else -> if (idx % 2 == 0) SpecialType.STRIPED_H else SpecialType.STRIPED_V
                    }
                    updates[p] = cell.copy(tile = existing.copy(special = convertedSpecial))
                }
                workingBoard = workingBoard.withUpdatedCells(updates)
            }

            val clearSet = (sameColorPositions + rainbowPos + otherPos).toSet()
            val (afterPop, popStep) = executeClearSet(
                board = workingBoard,
                initialClear = clearSet,
                spawnedSpecials = emptyMap(),
                initialCues = extraCues,
                preTriggeredSpecials = setOf(rainbowPos),
                explicitSpecialActivations = 1,
                combo = combo
            )
            return SwapOutcome.Valid(afterPop, popStep)
        }

        // 3. Special + Special (neither is NONE or RAINBOW)
        if (spA != SpecialType.NONE && spB != SpecialType.NONE) {
            val clearPositions = mutableSetOf(from, to)
            val cues = mutableListOf<BlastCue>()

            val hasWrapped = spA == SpecialType.WRAPPED || spB == SpecialType.WRAPPED
            val bothWrapped = spA == SpecialType.WRAPPED && spB == SpecialType.WRAPPED
            val bothStriped = (spA == SpecialType.STRIPED_H || spA == SpecialType.STRIPED_V) &&
                (spB == SpecialType.STRIPED_H || spB == SpecialType.STRIPED_V)

            when {
                bothWrapped -> {
                    for (dr in -2..2) {
                        for (dc in -2..2) {
                            val p = Pos(to.row + dr, to.col + dc)
                            if (swappedBoard.inBounds(p) && swappedBoard.cellAt(p).playable) {
                                clearPositions.add(p)
                            }
                        }
                    }
                    cues.add(BlastCue.Explosion(to, 2))
                }
                hasWrapped -> {
                    // Striped + Wrapped -> 3 rows + 3 cols centered at `to`
                    for (dr in -1..1) {
                        val rr = to.row + dr
                        if (rr in 0 until swappedBoard.rows) {
                            cues.add(BlastCue.RowBeam(rr))
                            for (c in 0 until swappedBoard.cols) {
                                val p = Pos(rr, c)
                                if (swappedBoard.cellAt(p).playable) clearPositions.add(p)
                            }
                        }
                    }
                    for (dc in -1..1) {
                        val cc = to.col + dc
                        if (cc in 0 until swappedBoard.cols) {
                            cues.add(BlastCue.ColBeam(cc))
                            for (r in 0 until swappedBoard.rows) {
                                val p = Pos(r, cc)
                                if (swappedBoard.cellAt(p).playable) clearPositions.add(p)
                            }
                        }
                    }
                    cues.add(BlastCue.Explosion(to, 1))
                }
                bothStriped -> {
                    // Cross blast along `to.row` and `to.col`
                    cues.add(BlastCue.RowBeam(to.row))
                    cues.add(BlastCue.ColBeam(to.col))
                    for (c in 0 until swappedBoard.cols) {
                        val p = Pos(to.row, c)
                        if (swappedBoard.cellAt(p).playable) clearPositions.add(p)
                    }
                    for (r in 0 until swappedBoard.rows) {
                        val p = Pos(r, to.col)
                        if (swappedBoard.cellAt(p).playable) clearPositions.add(p)
                    }
                }
            }

            val (afterPop, popStep) = executeClearSet(
                board = swappedBoard,
                initialClear = clearPositions,
                spawnedSpecials = emptyMap(),
                initialCues = cues,
                preTriggeredSpecials = setOf(from, to),
                explicitSpecialActivations = 2,
                combo = combo
            )
            return SwapOutcome.Valid(afterPop, popStep)
        }

        return null
    }

    fun resolveMatches(
        board: Board,
        groups: List<MatchGroup>,
        preferredSpawnPositions: List<Pos> = emptyList(),
        combo: Int = 1
    ): Pair<Board, PopStep> {
        val spawnedSpecials = mutableMapOf<Pos, Tile>()
        val allMatchPositions = mutableSetOf<Pos>()

        for (group in groups) {
            allMatchPositions.addAll(group.positions)
            if (group.spawnSpecial != SpecialType.NONE) {
                val spawnPos = chooseSpawnPosition(group, preferredSpawnPositions, spawnedSpecials.keys)
                spawnedSpecials[spawnPos] = Tile(
                    id = nextTileId(),
                    type = group.type,
                    special = group.spawnSpecial
                )
            }
        }

        // Newly spawned special replaces the old tile at spawnPos; don't clear the spawnPos's new tile
        val initialClear = allMatchPositions - spawnedSpecials.keys

        return executeClearSet(
            board = board,
            initialClear = initialClear,
            spawnedSpecials = spawnedSpecials,
            initialCues = emptyList(),
            preTriggeredSpecials = emptySet(),
            explicitSpecialActivations = 0,
            combo = combo,
            extraIceHitPositions = spawnedSpecials.keys
        )
    }

    fun resolveHammer(board: Board, target: Pos, combo: Int = 1): HammerOutcome {
        if (!board.inBounds(target)) return HammerOutcome(false, board, null)
        val cell = board.cellAt(target)
        if (!cell.playable || (cell.tile == null && cell.iceLevel <= 0)) {
            return HammerOutcome(false, board, null)
        }
        val (afterPop, popStep) = executeClearSet(
            board = board,
            initialClear = setOf(target),
            spawnedSpecials = emptyMap(),
            initialCues = listOf(BlastCue.Explosion(target, 0)),
            preTriggeredSpecials = emptySet(),
            explicitSpecialActivations = 0,
            combo = combo
        )
        return HammerOutcome(true, afterPop, popStep)
    }

    private fun chooseSpawnPosition(
        group: MatchGroup,
        preferred: List<Pos>,
        alreadyUsed: Set<Pos>
    ): Pos {
        for (p in preferred) {
            if (p in group.positions && p !in alreadyUsed) return p
        }
        val intersection = group.intersectionPositions.firstOrNull { it !in alreadyUsed }
        if (intersection != null) return intersection

        val sorted = group.positions.sortedWith(compareBy({ it.row }, { it.col }))
        return sorted.firstOrNull { it !in alreadyUsed } ?: sorted[sorted.size / 2]
    }

    private fun executeClearSet(
        board: Board,
        initialClear: Set<Pos>,
        spawnedSpecials: Map<Pos, Tile>,
        initialCues: List<BlastCue>,
        preTriggeredSpecials: Set<Pos>,
        explicitSpecialActivations: Int,
        combo: Int,
        extraIceHitPositions: Set<Pos> = emptySet()
    ): Pair<Board, PopStep> {
        val cleared = initialClear.toMutableSet()
        val triggeredSpecials = preTriggeredSpecials.toMutableSet()
        val blastCues = initialCues.toMutableList()
        val queue = ArrayDeque<Pos>()
        var specialActivations = explicitSpecialActivations

        for (p in initialClear) {
            val t = board.cellAt(p).tile
            if (t != null && t.special != SpecialType.NONE && p !in triggeredSpecials) {
                queue.add(p)
            }
        }

        // BFS chain-reaction for specials inside cleared set
        while (queue.isNotEmpty()) {
            val spPos = queue.removeFirst()
            if (spPos in triggeredSpecials) continue
            val tile = board.cellAt(spPos).tile ?: continue
            if (tile.special == SpecialType.NONE) continue

            triggeredSpecials.add(spPos)
            specialActivations++

            val newlyHit = mutableListOf<Pos>()
            when (tile.special) {
                SpecialType.STRIPED_H -> {
                    blastCues.add(BlastCue.RowBeam(spPos.row))
                    for (c in 0 until board.cols) {
                        val p = Pos(spPos.row, c)
                        if (board.cellAt(p).playable) newlyHit.add(p)
                    }
                }
                SpecialType.STRIPED_V -> {
                    blastCues.add(BlastCue.ColBeam(spPos.col))
                    for (r in 0 until board.rows) {
                        val p = Pos(r, spPos.col)
                        if (board.cellAt(p).playable) newlyHit.add(p)
                    }
                }
                SpecialType.WRAPPED -> {
                    blastCues.add(BlastCue.Explosion(spPos, 1))
                    for (dr in -1..1) {
                        for (dc in -1..1) {
                            val p = Pos(spPos.row + dr, spPos.col + dc)
                            if (board.inBounds(p) && board.cellAt(p).playable) newlyHit.add(p)
                        }
                    }
                }
                SpecialType.RAINBOW -> {
                    val dominantColor = findMostFrequentColor(board)
                    if (dominantColor != null) {
                        val targets = board.playablePositions().filter { pos ->
                            val ct = board.cellAt(pos).tile
                            ct != null && ct.special != SpecialType.RAINBOW && ct.type == dominantColor
                        }
                        blastCues.add(BlastCue.RainbowZap(spPos, targets, dominantColor))
                        newlyHit.addAll(targets)
                    }
                }
                SpecialType.NONE -> Unit
            }

            for (hitPos in newlyHit) {
                if (hitPos in spawnedSpecials) continue
                val added = cleared.add(hitPos)
                val hitTile = board.cellAt(hitPos).tile
                if (added && hitTile != null && hitTile.special != SpecialType.NONE && hitPos !in triggeredSpecials) {
                    queue.add(hitPos)
                }
            }
        }

        // Apply clears, spawned specials, ice breaks, and tally score + collected tiles
        val updates = mutableMapOf<Pos, Cell>()
        val collectedDelta = mutableMapOf<TileType, Int>()
        val iceBrokenPositions = mutableSetOf<Pos>()
        var clearedTileCount = 0

        val allAffected = cleared + spawnedSpecials.keys + extraIceHitPositions
        for (pos in allAffected) {
            val oldCell = board.cellAt(pos)
            if (!oldCell.playable) continue

            val oldTile = oldCell.tile
            if (oldTile != null) {
                // Count old tile toward collection when cleared OR replaced by a newly forged special
                if (pos in cleared || pos in spawnedSpecials) {
                    collectedDelta[oldTile.type] = (collectedDelta[oldTile.type] ?: 0) + 1
                    clearedTileCount++
                }
            }

            val newIce = if (oldCell.iceLevel > 0) {
                iceBrokenPositions.add(pos)
                oldCell.iceLevel - 1
            } else {
                0
            }

            val newTile = when {
                pos in spawnedSpecials -> spawnedSpecials[pos]
                pos in cleared -> null
                else -> oldTile
            }

            updates[pos] = oldCell.copy(tile = newTile, iceLevel = newIce)
        }

        val updatedBoard = board.withUpdatedCells(updates)
        val baseScore = clearedTileCount * 30 + specialActivations * 120 + iceBrokenPositions.size * 80
        val comboMultiplier = 1.0 + (combo - 1) * 0.5
        val scoreDelta = (baseScore * comboMultiplier).toInt()

        val popStep = PopStep(
            clearedPositions = cleared,
            spawnedSpecials = spawnedSpecials,
            blastCues = blastCues,
            scoreDelta = scoreDelta,
            combo = combo,
            iceBrokenPositions = iceBrokenPositions,
            collectedDelta = collectedDelta
        )
        return updatedBoard to popStep
    }

    private fun findMostFrequentColor(board: Board): TileType? {
        val counts = mutableMapOf<TileType, Int>()
        for (p in board.playablePositions()) {
            val t = board.cellAt(p).tile
            if (t != null && t.special != SpecialType.RAINBOW) {
                counts[t.type] = (counts[t.type] ?: 0) + 1
            }
        }
        return counts.maxByOrNull { it.value }?.key
    }

    fun applyGravityAndRefill(
        board: Board,
        colorCount: Int,
        random: Random = Random.Default
    ): GravityResult {
        val availableTypes = TileType.entries.take(colorCount.coerceIn(3, TileType.entries.size))
        val newCells = board.cells.map { it.toMutableList() }
        val fallMoves = mutableListOf<FallMove>()

        for (c in 0 until board.cols) {
            val playableRows = (0 until board.rows).filter { board.cells[it][c].playable }
            if (playableRows.isEmpty()) continue

            val existing = mutableListOf<Pair<Int, Tile>>()
            for (r in playableRows) {
                val tile = board.cells[r][c].tile
                if (tile != null) {
                    existing.add(r to tile)
                }
            }

            val missingCount = playableRows.size - existing.size
            // Place new spawned tiles at top slots, existing tiles packed at bottom slots
            for (idx in playableRows.indices) {
                val targetRow = playableRows[idx]
                if (idx < missingCount) {
                    val spawnedTile = Tile(
                        id = nextTileId(),
                        type = availableTypes[random.nextInt(availableTypes.size)],
                        special = SpecialType.NONE
                    )
                    val fromRow = -(missingCount - idx)
                    newCells[targetRow][c] = board.cells[targetRow][c].copy(tile = spawnedTile)
                    fallMoves.add(FallMove(spawnedTile.id, fromRow, targetRow, c))
                } else {
                    val (oldRow, tile) = existing[idx - missingCount]
                    newCells[targetRow][c] = board.cells[targetRow][c].copy(tile = tile)
                    if (oldRow != targetRow) {
                        fallMoves.add(FallMove(tile.id, oldRow, targetRow, c))
                    }
                }
            }
        }

        return GravityResult(
            board = board.copy(cells = newCells.map { it.toList() }),
            moves = fallMoves
        )
    }

    fun findHint(board: Board): Pair<Pos, Pos>? {
        var bestPair: Pair<Pos, Pos>? = null
        var bestScore = -1

        val directions = listOf(Pos(0, 1), Pos(1, 0))
        for (r in 0 until board.rows) {
            for (c in 0 until board.cols) {
                val posA = Pos(r, c)
                val cellA = board.cellAt(posA)
                val tileA = cellA.tile ?: continue
                if (!cellA.playable) continue

                for (dir in directions) {
                    val posB = Pos(r + dir.row, c + dir.col)
                    if (!board.inBounds(posB)) continue
                    val cellB = board.cellAt(posB)
                    val tileB = cellB.tile ?: continue
                    if (!cellB.playable) continue

                    val moveQuality = scoreCandidateMove(board, posA, posB, tileA, tileB)
                    if (moveQuality > bestScore) {
                        bestScore = moveQuality
                        bestPair = posA to posB
                    }
                }
            }
        }
        return bestPair
    }

    fun hasValidMoves(board: Board): Boolean = findHint(board) != null

    private fun scoreCandidateMove(
        board: Board,
        posA: Pos,
        posB: Pos,
        tileA: Tile,
        tileB: Tile
    ): Int {
        // Direct special swaps are always valid and prioritized high
        if (tileA.special == SpecialType.RAINBOW || tileB.special == SpecialType.RAINBOW) {
            return 100
        }
        if (tileA.special != SpecialType.NONE && tileB.special != SpecialType.NONE) {
            return 90
        }

        val swapped = board.withUpdatedCells(
            mapOf(
                posA to board.cellAt(posA).copy(tile = tileB),
                posB to board.cellAt(posB).copy(tile = tileA)
            )
        )
        val groups = findMatchGroups(swapped)
        if (groups.isEmpty()) return -1

        var score = 0
        for (g in groups) {
            score += when (g.spawnSpecial) {
                SpecialType.RAINBOW -> 80
                SpecialType.WRAPPED -> 60
                SpecialType.STRIPED_H, SpecialType.STRIPED_V -> 40
                SpecialType.NONE -> g.positions.size * 5
            }
        }
        return score
    }

    fun shuffleBoard(board: Board, random: Random = Random.Default): Board {
        val regularPositions = board.playablePositions().filter { pos ->
            val t = board.cellAt(pos).tile
            t != null && t.special == SpecialType.NONE
        }
        val targetPositions = if (regularPositions.size >= 6) {
            regularPositions
        } else {
            board.playablePositions().filter { board.cellAt(it).tile != null }
        }
        if (targetPositions.isEmpty()) return board

        val tiles = targetPositions.mapNotNull { board.cellAt(it).tile }

        repeat(45) {
            val shuffled = tiles.shuffled(random)
            val updates = targetPositions.zip(shuffled).associate { (pos, tile) ->
                pos to board.cellAt(pos).copy(tile = tile)
            }
            val candidate = board.withUpdatedCells(updates)
            if (findMatchGroups(candidate).isEmpty() && findHint(candidate) != null) {
                return candidate
            }
        }

        // Deterministic guaranteed fallback: inject a valid non-matching 2+1 pattern around an adjacent playable pair
        val fallback = forceGuaranteedPlayableBoard(board, random)
        return fallback
    }

    private fun forceGuaranteedPlayableBoard(board: Board, random: Random): Board {
        // Find a 2x3 or 3x2 playable window and craft [A, B, A] / [?, A, ?] where swapping (r, c+1) <-> (r+1, c+1) makes 3-in-a-row
        val types = TileType.entries
        var candidate = board

        // First clear any immediate matches by cycling colors
        for (attempt in 0 until 20) {
            val playable = candidate.playablePositions().filter { candidate.cellAt(it).tile?.special == SpecialType.NONE }
            val updated = playable.associate { p ->
                val chosen = types[(p.row * 2 + p.col + attempt) % 5]
                p to candidate.cellAt(p).copy(tile = Tile(nextTileId(), chosen, SpecialType.NONE))
            }
            candidate = candidate.withUpdatedCells(updated)
            if (findMatchGroups(candidate).isEmpty() && findHint(candidate) != null) {
                return candidate
            }
        }

        // Find a window of 4 cells: (r,c), (r,c+1), (r,c+2), (r+1,c+1)
        for (r in 0 until board.rows - 1) {
            for (c in 0 until board.cols - 2) {
                val p0 = Pos(r, c)
                val p1 = Pos(r, c + 1)
                val p2 = Pos(r, c + 2)
                val p3 = Pos(r + 1, c + 1)
                if (listOf(p0, p1, p2, p3).all {
                        candidate.cellAt(it).playable && candidate.cellAt(it).tile?.special != SpecialType.RAINBOW
                    }
                ) {
                    val primary = TileType.RED_HEART
                    val secondary = TileType.BLUE_DIAMOND
                    val patched = candidate.withUpdatedCells(
                        mapOf(
                            p0 to candidate.cellAt(p0).copy(tile = Tile(nextTileId(), primary, SpecialType.NONE)),
                            p1 to candidate.cellAt(p1).copy(tile = Tile(nextTileId(), secondary, SpecialType.NONE)),
                            p2 to candidate.cellAt(p2).copy(tile = Tile(nextTileId(), primary, SpecialType.NONE)),
                            p3 to candidate.cellAt(p3).copy(tile = Tile(nextTileId(), primary, SpecialType.NONE))
                        )
                    )
                    if (findMatchGroups(patched).isEmpty() && findHint(patched) != null) {
                        return patched
                    }
                }
            }
        }

        return candidate
    }
}
