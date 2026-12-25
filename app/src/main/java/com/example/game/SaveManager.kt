package com.example.game

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class GameProgress(
    val unlockedLevel: Int = 1,
    val lastPlayedLevel: Int = 1,
    val stars: IntArray = IntArray(LevelGenerator.TOTAL_LEVELS + 1),
    val bestAttempts: IntArray = IntArray(LevelGenerator.TOTAL_LEVELS + 1),
    val bestScore: Int = 0,
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val relativeDrag: Boolean = false,
) {
    val totalStars: Int
        get() {
            var s = 0
            for (i in 1..LevelGenerator.TOTAL_LEVELS) s += stars[i]
            return s
        }

    val totalCleared: Int
        get() {
            var c = 0
            for (i in 1..LevelGenerator.TOTAL_LEVELS) if (stars[i] > 0) c++
            return c
        }
}

class SaveManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): GameProgress {
        val raw = prefs.getString(KEY_JSON, null) ?: return GameProgress()
        return try {
            val json = JSONObject(raw)
            val stars = IntArray(LevelGenerator.TOTAL_LEVELS + 1)
            val attempts = IntArray(LevelGenerator.TOTAL_LEVELS + 1)
            val starsObj = json.optJSONObject("stars")
            val attObj = json.optJSONObject("bestAttempts")
            for (i in 1..LevelGenerator.TOTAL_LEVELS) {
                val key = i.toString()
                if (starsObj != null) stars[i] = starsObj.optInt(key, 0).coerceIn(0, 3)
                if (attObj != null) attempts[i] = attObj.optInt(key, 0).coerceAtLeast(0)
            }
            val lbArray = json.optJSONArray("leaderboard")
            val entries = ArrayList<LeaderboardEntry>()
            if (lbArray != null) {
                for (i in 0 until lbArray.length()) {
                    val obj = lbArray.optJSONObject(i) ?: continue
                    entries.add(
                        LeaderboardEntry(
                            id = obj.optLong("id", i.toLong()),
                            score = obj.optInt("score", 0),
                            levelIndex = obj.optInt("levelIndex", 1).coerceIn(1, LevelGenerator.TOTAL_LEVELS),
                            actTitleFa = obj.optString("actTitleFa", "آبشار نخست"),
                            maxBalls = obj.optInt("maxBalls", 1).coerceAtLeast(1),
                            stars = obj.optInt("stars", 0).coerceIn(0, 3),
                            isVictory = obj.optBoolean("isVictory", false),
                            timestampMs = obj.optLong("timestampMs", 0L),
                        )
                    )
                }
            }
            entries.sortByDescending { it.score }

            GameProgress(
                unlockedLevel = json.optInt("unlockedLevel", 1).coerceIn(1, LevelGenerator.TOTAL_LEVELS),
                lastPlayedLevel = json.optInt("lastPlayedLevel", 1).coerceIn(1, LevelGenerator.TOTAL_LEVELS),
                stars = stars,
                bestAttempts = attempts,
                bestScore = json.optInt("bestScore", entries.firstOrNull()?.score ?: 0).coerceAtLeast(0),
                leaderboard = entries.take(MAX_LEADERBOARD_ENTRIES),
                soundEnabled = json.optBoolean("soundEnabled", true),
                hapticsEnabled = json.optBoolean("hapticsEnabled", true),
                relativeDrag = json.optBoolean("relativeDrag", false),
            )
        } catch (_: Exception) {
            GameProgress()
        }
    }

    fun save(progress: GameProgress) {
        val json = JSONObject()
        json.put("unlockedLevel", progress.unlockedLevel)
        json.put("lastPlayedLevel", progress.lastPlayedLevel)
        json.put("bestScore", progress.bestScore)
        json.put("soundEnabled", progress.soundEnabled)
        json.put("hapticsEnabled", progress.hapticsEnabled)
        json.put("relativeDrag", progress.relativeDrag)
        val starsObj = JSONObject()
        val attObj = JSONObject()
        for (i in 1..LevelGenerator.TOTAL_LEVELS) {
            if (progress.stars[i] > 0) starsObj.put(i.toString(), progress.stars[i])
            if (progress.bestAttempts[i] > 0) attObj.put(i.toString(), progress.bestAttempts[i])
        }
        json.put("stars", starsObj)
        json.put("bestAttempts", attObj)

        val lbArray = JSONArray()
        val sorted = progress.leaderboard.sortedByDescending { it.score }.take(MAX_LEADERBOARD_ENTRIES)
        for (entry in sorted) {
            val obj = JSONObject()
            obj.put("id", entry.id)
            obj.put("score", entry.score)
            obj.put("levelIndex", entry.levelIndex)
            obj.put("actTitleFa", entry.actTitleFa)
            obj.put("maxBalls", entry.maxBalls)
            obj.put("stars", entry.stars)
            obj.put("isVictory", entry.isVictory)
            obj.put("timestampMs", entry.timestampMs)
            lbArray.put(obj)
        }
        json.put("leaderboard", lbArray)
        prefs.edit().putString(KEY_JSON, json.toString()).apply()
    }

    fun reset(): GameProgress {
        val fresh = GameProgress()
        save(fresh)
        return fresh
    }

    companion object {
        private const val PREFS_NAME = "goyshakan_save_v1"
        private const val KEY_JSON = "progress_json"
        const val MAX_LEADERBOARD_ENTRIES = 15
    }
}
