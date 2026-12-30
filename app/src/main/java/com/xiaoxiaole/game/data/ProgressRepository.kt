package com.xiaoxiaole.game.data

import android.content.Context
import android.content.SharedPreferences
import com.xiaoxiaole.game.model.GameMode

data class PlayerProgress(
    val highestUnlockedLevel: Int = 1,
    val levelStars: Map<Int, Int> = emptyMap(),
    val levelBestScores: Map<Int, Int> = emptyMap(),
    val endlessBestScore: Int = 0,
    val endlessBestWave: Int = 1,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true
) {
    val totalStars: Int
        get() = levelStars.values.sum()
}

class ProgressRepository(
    context: Context,
    private val totalCampaignLevels: Int = 15
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("xiaoxiaole_progress", Context.MODE_PRIVATE)

    fun loadProgress(): PlayerProgress {
        val stars = mutableMapOf<Int, Int>()
        val bestScores = mutableMapOf<Int, Int>()
        for (id in 1..totalCampaignLevels) {
            val s = prefs.getInt("level_stars_$id", 0)
            if (s > 0) stars[id] = s
            val b = prefs.getInt("level_best_$id", 0)
            if (b > 0) bestScores[id] = b
        }
        return PlayerProgress(
            highestUnlockedLevel = prefs.getInt("highest_unlocked", 1).coerceIn(1, totalCampaignLevels),
            levelStars = stars,
            levelBestScores = bestScores,
            endlessBestScore = prefs.getInt("endless_best_score", 0),
            endlessBestWave = prefs.getInt("endless_best_wave", 1),
            soundEnabled = prefs.getBoolean("sound_enabled", true),
            hapticsEnabled = prefs.getBoolean("haptics_enabled", true)
        )
    }

    fun recordLevelWin(levelId: Int, stars: Int, score: Int): PlayerProgress {
        val currentStars = prefs.getInt("level_stars_$levelId", 0)
        val currentBest = prefs.getInt("level_best_$levelId", 0)
        val currentUnlocked = prefs.getInt("highest_unlocked", 1)
        val nextUnlocked = maxOf(currentUnlocked, (levelId + 1).coerceAtMost(totalCampaignLevels))

        prefs.edit()
            .putInt("level_stars_$levelId", maxOf(currentStars, stars.coerceIn(1, 3)))
            .putInt("level_best_$levelId", maxOf(currentBest, score))
            .putInt("highest_unlocked", nextUnlocked)
            .apply()

        return loadProgress()
    }

    fun recordEndless(score: Int, wave: Int): PlayerProgress {
        val currentBest = prefs.getInt("endless_best_score", 0)
        val currentWave = prefs.getInt("endless_best_wave", 1)
        prefs.edit()
            .putInt("endless_best_score", maxOf(currentBest, score))
            .putInt("endless_best_wave", maxOf(currentWave, wave))
            .apply()
        return loadProgress()
    }

    fun setSoundEnabled(enabled: Boolean): PlayerProgress {
        prefs.edit().putBoolean("sound_enabled", enabled).apply()
        return loadProgress()
    }

    fun setHapticsEnabled(enabled: Boolean): PlayerProgress {
        prefs.edit().putBoolean("haptics_enabled", enabled).apply()
        return loadProgress()
    }

    fun replaceProgress(progress: PlayerProgress): PlayerProgress {
        val clean = ProgressBackupCodec.sanitizeProgress(
            highestUnlockedLevel = progress.highestUnlockedLevel,
            levelStars = progress.levelStars,
            levelBestScores = progress.levelBestScores,
            endlessBestScore = progress.endlessBestScore,
            endlessBestWave = progress.endlessBestWave,
            soundEnabled = progress.soundEnabled,
            hapticsEnabled = progress.hapticsEnabled,
            totalCampaignLevels = totalCampaignLevels
        )
        val editor = prefs.edit()
            .putInt("highest_unlocked", clean.highestUnlockedLevel)
            .putInt("endless_best_score", clean.endlessBestScore)
            .putInt("endless_best_wave", clean.endlessBestWave)
            .putBoolean("sound_enabled", clean.soundEnabled)
            .putBoolean("haptics_enabled", clean.hapticsEnabled)

        for (id in 1..totalCampaignLevels) {
            val stars = clean.levelStars[id] ?: 0
            if (stars > 0) editor.putInt("level_stars_$id", stars) else editor.remove("level_stars_$id")
            val score = clean.levelBestScores[id] ?: 0
            if (score > 0) editor.putInt("level_best_$id", score) else editor.remove("level_best_$id")
        }
        editor.commit()
        return loadProgress()
    }

    private fun sessionKey(mode: GameMode): String = when (mode) {
        GameMode.CAMPAIGN -> "saved_session_campaign"
        GameMode.ENDLESS -> "saved_session_endless"
    }

    fun loadSavedSession(mode: GameMode): SavedGameSession? {
        val raw = prefs.getString(sessionKey(mode), null) ?: return null
        val decoded = SavedGameCodec.decode(raw, totalCampaignLevels)
        if (decoded == null || decoded.mode != mode) {
            prefs.edit().remove(sessionKey(mode)).apply()
            return null
        }
        return decoded
    }

    fun loadAllSavedSessions(): SavedSessionsState = SavedSessionsState(
        campaign = loadSavedSession(GameMode.CAMPAIGN),
        endless = loadSavedSession(GameMode.ENDLESS)
    )

    fun saveSession(session: SavedGameSession): SavedSessionsState {
        val encoded = SavedGameCodec.encode(session)
        prefs.edit().putString(sessionKey(session.mode), encoded).commit()
        return loadAllSavedSessions()
    }

    fun clearSession(mode: GameMode): SavedSessionsState {
        prefs.edit().remove(sessionKey(mode)).commit()
        return loadAllSavedSessions()
    }
}
