package com.xiaoxiaole.game.engine

import com.xiaoxiaole.game.model.LevelConfig
import com.xiaoxiaole.game.model.LevelObjective
import com.xiaoxiaole.game.model.TileType

object LevelRepository {

    private fun fullPlayable(rows: Int, cols: Int): List<String> =
        List(rows) { ".".repeat(cols) }

    private fun emptyIce(rows: Int, cols: Int): List<String> =
        List(rows) { "0".repeat(cols) }

    private fun countIceLayers(playableMask: List<String>, iceMask: List<String>): Int {
        var total = 0
        for (r in playableMask.indices) {
            for (c in playableMask[r].indices) {
                if (playableMask[r][c] == '.') {
                    total += iceMask[r][c].digitToIntOrNull() ?: 0
                }
            }
        }
        return total
    }

    private fun makeIceLevel(
        id: Int,
        title: String,
        subtitle: String,
        colorCount: Int,
        maxMoves: Int,
        playableMask: List<String>,
        iceMask: List<String>,
        extraObjectives: List<LevelObjective> = emptyList(),
        starScores: Triple<Int, Int, Int>
    ): LevelConfig {
        val iceLayers = countIceLayers(playableMask, iceMask)
        val objectives = buildList {
            add(LevelObjective.ClearIce(iceLayers))
            addAll(extraObjectives)
        }
        return LevelConfig(
            id = id,
            title = title,
            subtitle = subtitle,
            rows = playableMask.size,
            cols = playableMask.first().length,
            colorCount = colorCount,
            maxMoves = maxMoves,
            playableMask = playableMask,
            iceMask = iceMask,
            objectives = objectives,
            starScores = starScores
        )
    }

    val campaignLevels: List<LevelConfig> = listOf(
        // Lv 1: 7x7 full, 5 colors, Score 1,200
        LevelConfig(
            id = 1,
            title = "初遇星糖",
            subtitle = "滑动任意相邻糖果，三连即可消除",
            rows = 7,
            cols = 7,
            colorCount = 5,
            maxMoves = 18,
            playableMask = fullPlayable(7, 7),
            iceMask = emptyIce(7, 7),
            objectives = listOf(LevelObjective.ScoreTarget(1200)),
            starScores = Triple(1200, 2200, 3400)
        ),
        // Lv 2: 7x7 full, 5 colors, center 3x3 thin ice
        makeIceLevel(
            id = 2,
            title = "薄冰融化",
            subtitle = "消除冰格上的糖果，融化中央冰层",
            colorCount = 5,
            maxMoves = 20,
            playableMask = fullPlayable(7, 7),
            iceMask = listOf(
                "0000000",
                "0000000",
                "0011100",
                "0011100",
                "0011100",
                "0000000",
                "0000000"
            ),
            starScores = Triple(1400, 2600, 4000)
        ),
        // Lv 3: 8x8 full, 5 colors, Collect 16 RED_HEART + 16 GOLD_STAR
        LevelConfig(
            id = 3,
            title = "果园采摘",
            subtitle = "收集足够的草莓心与柠檬星",
            rows = 8,
            cols = 8,
            colorCount = 5,
            maxMoves = 22,
            playableMask = fullPlayable(8, 8),
            iceMask = emptyIce(8, 8),
            objectives = listOf(
                LevelObjective.CollectTiles(
                    mapOf(
                        TileType.RED_HEART to 16,
                        TileType.GOLD_STAR to 16
                    )
                )
            ),
            starScores = Triple(1800, 3200, 4800)
        ),
        // Lv 4: 8x8 with 4 corner cutouts, 5 colors, 16 thin ice
        makeIceLevel(
            id = 4,
            title = "切角花园",
            subtitle = "四连可生成条纹糖，整行整列清冰",
            colorCount = 5,
            maxMoves = 22,
            playableMask = listOf(
                "#......#",
                "........",
                "........",
                "........",
                "........",
                "........",
                "........",
                "#......#"
            ),
            iceMask = listOf(
                "00000000",
                "01100110",
                "01100110",
                "00000000",
                "00000000",
                "01100110",
                "01100110",
                "00000000"
            ),
            starScores = Triple(2000, 3400, 5200)
        ),
        // Lv 5: 8x8 full, 6 colors, Score 3,500 + Collect 15 COCOA_BEAR
        LevelConfig(
            id = 5,
            title = "可可登场",
            subtitle = "第 6 种糖果焦糖熊加入战局",
            rows = 8,
            cols = 8,
            colorCount = 6,
            maxMoves = 24,
            playableMask = fullPlayable(8, 8),
            iceMask = emptyIce(8, 8),
            objectives = listOf(
                LevelObjective.ScoreTarget(3500),
                LevelObjective.CollectTiles(mapOf(TileType.COCOA_BEAR to 15))
            ),
            starScores = Triple(3500, 5000, 6800)
        ),
        // Lv 6: 8x8 full, 5 colors, 8 thick-2 + 8 thin-1 ice
        makeIceLevel(
            id = 6,
            title = "双层冰晶",
            subtitle = "双层厚冰需要连续消除两次才能破除",
            colorCount = 5,
            maxMoves = 25,
            playableMask = fullPlayable(8, 8),
            iceMask = listOf(
                "00000000",
                "00111100",
                "00222200",
                "00000000",
                "00000000",
                "00222200",
                "00111100",
                "00000000"
            ),
            starScores = Triple(2400, 4000, 6000)
        ),
        // Lv 7: 8x8 notched sides, 6 colors, Collect 20 BLUE_DIAMOND + 20 PURPLE_HEX
        LevelConfig(
            id = 7,
            title = "双色狂欢",
            subtitle = "尝试合成 L / T 型爆炸糖果加快收集",
            rows = 8,
            cols = 8,
            colorCount = 6,
            maxMoves = 24,
            playableMask = listOf(
                "........",
                "........",
                "#......#",
                "#......#",
                "#......#",
                "#......#",
                "........",
                "........"
            ),
            iceMask = emptyIce(8, 8),
            objectives = listOf(
                LevelObjective.CollectTiles(
                    mapOf(
                        TileType.BLUE_DIAMOND to 20,
                        TileType.PURPLE_HEX to 20
                    )
                )
            ),
            starScores = Triple(2800, 4400, 6400)
        ),
        // Lv 8: 8x8 diamond corners cut, 6 colors, cross of 16 ice (8x2 + 8x1)
        makeIceLevel(
            id = 8,
            title = "冰霜十字",
            subtitle = "利用特效互换引爆十字冰带",
            colorCount = 6,
            maxMoves = 25,
            playableMask = listOf(
                "##....##",
                "#......#",
                "........",
                "........",
                "........",
                "........",
                "#......#",
                "##....##"
            ),
            iceMask = listOf(
                "00011000",
                "00011000",
                "00022000",
                "11222211",
                "00022000",
                "00011000",
                "00011000",
                "00000000"
            ),
            starScores = Triple(2800, 4600, 6800)
        ),
        // Lv 9: 8x8 with 2x2 center cutout, 5 colors, Collect 22 GREEN_LEAF + 22 GOLD_STAR
        LevelConfig(
            id = 9,
            title = "星河秘境",
            subtitle = "糖果会沿竖直通道滑落绕过中心镂空",
            rows = 8,
            cols = 8,
            colorCount = 5,
            maxMoves = 25,
            playableMask = listOf(
                "........",
                "........",
                "........",
                "...##...",
                "...##...",
                "........",
                "........",
                "........"
            ),
            iceMask = emptyIce(8, 8),
            objectives = listOf(
                LevelObjective.CollectTiles(
                    mapOf(
                        TileType.GREEN_LEAF to 22,
                        TileType.GOLD_STAR to 22
                    )
                )
            ),
            starScores = Triple(3200, 5000, 7200)
        ),
        // Lv 10: 8x8 full, 6 colors, 12 thick-2 + 12 thin-1 ice
        makeIceLevel(
            id = 10,
            title = "极地城堡",
            subtitle = "五连合成彩虹星，清除同色糖果",
            colorCount = 6,
            maxMoves = 26,
            playableMask = fullPlayable(8, 8),
            iceMask = listOf(
                "00000000",
                "01122110",
                "01222210",
                "00111100",
                "00111100",
                "01222210",
                "01122110",
                "00000000"
            ),
            starScores = Triple(3400, 5400, 7800)
        ),
        // Lv 11: 8x8 cut corners, 6 colors, Score 5,500 + Collect 18 RED_HEART + 18 BLUE_DIAMOND
        LevelConfig(
            id = 11,
            title = "彩虹盛宴",
            subtitle = "连消得分暴涨，彩虹星助你一臂之力",
            rows = 8,
            cols = 8,
            colorCount = 6,
            maxMoves = 26,
            playableMask = listOf(
                "#......#",
                "........",
                "........",
                "........",
                "........",
                "........",
                "........",
                "#......#"
            ),
            iceMask = emptyIce(8, 8),
            objectives = listOf(
                LevelObjective.ScoreTarget(5500),
                LevelObjective.CollectTiles(
                    mapOf(
                        TileType.RED_HEART to 18,
                        TileType.BLUE_DIAMOND to 18
                    )
                )
            ),
            starScores = Triple(5500, 7400, 9600)
        ),
        // Lv 12: 8x8 symmetric cutouts, 6 colors, 28 ice layers + Score 4,500
        makeIceLevel(
            id = 12,
            title = "冰封回廊",
            subtitle = "绕过两侧柱阵，清除回廊中的坚冰",
            colorCount = 6,
            maxMoves = 28,
            playableMask = listOf(
                "........",
                "..#..#..",
                "........",
                "........",
                "........",
                "........",
                "..#..#..",
                "........"
            ),
            iceMask = listOf(
                "00000000",
                "01011010",
                "01211210",
                "00222200",
                "00222200",
                "01211210",
                "01011010",
                "00000000"
            ),
            extraObjectives = listOf(LevelObjective.ScoreTarget(4500)),
            starScores = Triple(4500, 6600, 9000)
        ),
        // Lv 13: 8x8 full, 6 colors, Collect 18 each of 3 colors
        LevelConfig(
            id = 13,
            title = "甜蜜大丰收",
            subtitle = "三色同步收集，合理规划每一步",
            rows = 8,
            cols = 8,
            colorCount = 6,
            maxMoves = 28,
            playableMask = fullPlayable(8, 8),
            iceMask = emptyIce(8, 8),
            objectives = listOf(
                LevelObjective.CollectTiles(
                    mapOf(
                        TileType.RED_HEART to 18,
                        TileType.GREEN_LEAF to 18,
                        TileType.PURPLE_HEX to 18
                    )
                )
            ),
            starScores = Triple(4200, 6200, 8600)
        ),
        // Lv 14: 8x8 diamond-cutout frame, 6 colors, heavy double ice (32 layers)
        makeIceLevel(
            id = 14,
            title = "霜雪迷阵",
            subtitle = "双层冰阵密集，特效组合效果翻倍",
            colorCount = 6,
            maxMoves = 28,
            playableMask = listOf(
                "##....##",
                "#......#",
                "........",
                "...##...",
                "...##...",
                "........",
                "#......#",
                "##....##"
            ),
            iceMask = listOf(
                "00000000",
                "00122100",
                "01222210",
                "01200210",
                "01200210",
                "01222210",
                "00122100",
                "00000000"
            ),
            starScores = Triple(4200, 6400, 8800)
        ),
        // Lv 15: 8x8 full, 6 colors, 20 thick-2 ice cells (40 layers) + Collect 20 GOLD_STAR + Score 7,000
        makeIceLevel(
            id = 15,
            title = "星糖大师赛",
            subtitle = "终极挑战：破除厚冰、收集星糖并夺得高分",
            colorCount = 6,
            maxMoves = 30,
            playableMask = fullPlayable(8, 8),
            iceMask = listOf(
                "00000000",
                "00222200",
                "02211220",
                "02122120",
                "02122120",
                "02211220",
                "00222200",
                "00000000"
            ),
            extraObjectives = listOf(
                LevelObjective.CollectTiles(mapOf(TileType.GOLD_STAR to 20)),
                LevelObjective.ScoreTarget(7000)
            ),
            starScores = Triple(7000, 9500, 12500)
        )
    )

    fun getLevel(id: Int): LevelConfig =
        campaignLevels.firstOrNull { it.id == id } ?: campaignLevels.first()

    fun endlessWaveTarget(wave: Int): Int {
        var total = 0
        for (w in 1..wave) {
            total += 1800 + (w - 1) * 400
        }
        return total
    }

    fun endlessConfig(wave: Int = 1): LevelConfig {
        val target = endlessWaveTarget(wave)
        return LevelConfig(
            id = 0,
            title = "无尽模式",
            subtitle = "达成每波目标得分即可获得 +10 步奖励",
            rows = 8,
            cols = 8,
            colorCount = 6,
            maxMoves = 30,
            playableMask = fullPlayable(8, 8),
            iceMask = emptyIce(8, 8),
            objectives = listOf(LevelObjective.ScoreTarget(target)),
            starScores = Triple(target, target + 2500, target + 6000)
        )
    }
}
