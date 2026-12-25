package com.example

import com.example.game.LevelGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelGeneratorTest {

    @Test
    fun all100LevelsGenerateDeterministicallyAndValidly() {
        for (lv in 1..LevelGenerator.TOTAL_LEVELS) {
            val a = LevelGenerator.generate(lv)
            val b = LevelGenerator.generate(lv)

            assertEquals("Level $lv seed must be deterministic", a.seed, b.seed)
            assertEquals("Level $lv target count must match", a.targets.size, b.targets.size)
            assertTrue("Level $lv must be densely packed with targets (got ${a.targets.size})", a.targets.size >= 90)
            assertTrue("Level $lv arena radius valid", a.arenaRadius in 380f..460f)
            assertTrue("Level $lv mound circles valid", a.moundCircles.isNotEmpty())
            assertTrue("Level $lv ball cap valid", a.maxBallsCap in 120..360)
            assertEquals("Level $lv act index valid", ((lv - 1) / 10) + 1, a.actNumber)

            for (t in a.targets) {
                assertTrue("Target X finite on level $lv", t.x.isFinite())
                assertTrue("Target Y finite on level $lv", t.y.isFinite())
                assertTrue("Target HP in 1..3 on level $lv", t.hp in 1..3)
                assertTrue("Target radius positive on level $lv", t.radius > 0f)
            }
        }
    }

    @Test
    fun act10LevelsHaveBossWeakPoints() {
        for (lv in 91..100) {
            val cfg = LevelGenerator.generate(lv)
            assertTrue("Level $lv must be boss level", cfg.isBossLevel)
            assertTrue("Level $lv must have boss weak points", cfg.bossWeakPoints > 0)
        }
    }
}
