package com.example

import com.example.game.engine.GameEventsListener
import com.example.game.engine.GameSimulation
import com.example.game.model.Difficulty
import com.example.game.model.GameHudState
import com.example.game.model.GamePhase
import com.example.game.world.HorrorMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HorrorGameUnitTest {

    @Test
    fun `map initializes 5 fuses 4 batteries and valid path`() {
        val map = HorrorMap()
        assertEquals(5, map.initialFuses.size)
        assertEquals(4, map.initialBatteries.size)
        val (wx, wz) = map.findNextWaypoint(
            map.monsterSpawnX,
            map.monsterSpawnZ,
            map.playerSpawnX,
            map.playerSpawnZ
        )
        assertTrue(
            wx != map.monsterSpawnX || wz != map.monsterSpawnZ
        )
    }

    @Test
    fun `simulation starts run and updates survival timer`() {
        var latestHud = GameHudState()
        val sim = GameSimulation(object : GameEventsListener {
            override fun onHudUpdated(hud: GameHudState) { latestHud = hud }
            override fun onFlashlightToggled(on: Boolean) {}
            override fun onFuseCollected(count: Int, total: Int) {}
            override fun onBatteryPickedUp() {}
            override fun onExitUnlocked() {}
            override fun onPlayerEscaped(survivalSeconds: Float) {}
            override fun onMonsterRoar() {}
            override fun onMonsterStep(distance: Float) {}
            override fun onPlayerStep(sprinting: Boolean) {}
            override fun onBrutalKill() {}
        })

        sim.startNewRun(Difficulty.STALKER)
        assertEquals(GamePhase.PLAYING, latestHud.phase)

        repeat(10) { sim.step(0.05f) }
        assertTrue(latestHud.survivalSeconds > 0.4f)
        assertNotEquals(0f, latestHud.battery)
    }
}
