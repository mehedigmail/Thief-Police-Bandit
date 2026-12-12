package com.example

import com.example.data.GameRole
import com.example.data.MansionLayout
import com.example.data.MansionRoomId
import com.example.data.StealableCategory
import com.example.game.GameRulesEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRulesAndLayoutTest {

    @Test
    fun `random role assignment produces exact four distinct roles`() {
        val uids = listOf("u1", "u2", "u3", "u4")
        val assigned = GameRulesEngine.assignRolesRandomly(uids)
        assertEquals(4, assigned.size)
        assertEquals(
            setOf(GameRole.POLICE, GameRole.THIEF, GameRole.BANDIT, GameRole.SAFE),
            assigned.values.toSet()
        )
    }

    @Test
    fun `thief steals only electronics and bandit steals only money gold diamonds`() {
        val tv = MansionLayout.allStealableItems.first { it.category == StealableCategory.ELECTRONICS_THIEF }
        val gold = MansionLayout.allStealableItems.first { it.category == StealableCategory.VALUABLES_BANDIT }

        assertTrue(GameRulesEngine.canRoleStealItem(GameRole.THIEF, tv))
        assertFalse(GameRulesEngine.canRoleStealItem(GameRole.THIEF, gold))

        assertTrue(GameRulesEngine.canRoleStealItem(GameRole.BANDIT, gold))
        assertFalse(GameRulesEngine.canRoleStealItem(GameRole.BANDIT, tv))

        assertFalse(GameRulesEngine.canRoleStealItem(GameRole.POLICE, tv))
        assertFalse(GameRulesEngine.canRoleStealItem(GameRole.SAFE, gold))
    }

    @Test
    fun `exact scoring rules for police win and police loss`() {
        val win = GameRulesEngine.evaluateRound(
            policeUid = "p",
            thiefUid = "t",
            banditUid = "b",
            safeUid = "s",
            guessedThiefUid = "t",
            guessedBanditUid = "b"
        )
        assertTrue(win.policeWon)
        assertEquals(80, win.scoresByUid["p"])
        assertEquals(0, win.scoresByUid["t"])
        assertEquals(0, win.scoresByUid["b"])
        assertEquals(90, win.scoresByUid["s"])

        // Swapped guess -> Police loses
        val lose = GameRulesEngine.evaluateRound(
            policeUid = "p",
            thiefUid = "t",
            banditUid = "b",
            safeUid = "s",
            guessedThiefUid = "b",
            guessedBanditUid = "t"
        )
        assertFalse(lose.policeWon)
        assertEquals(0, lose.scoresByUid["p"])
        assertEquals(40, lose.scoresByUid["t"])
        assertEquals(60, lose.scoresByUid["b"])
        assertEquals(90, lose.scoresByUid["s"])
    }

    @Test
    fun `match winner detects solo winner vs tie`() {
        val solo = GameRulesEngine.evaluateMatchWinner(mapOf("u1" to 320, "u2" to 250, "u3" to 190, "u4" to 180))
        assertFalse(solo.isTie)
        assertEquals(listOf("u1"), solo.winnerUids)

        val tie = GameRulesEngine.evaluateMatchWinner(mapOf("u1" to 300, "u2" to 300, "u3" to 210, "u4" to 140))
        assertTrue(tie.isTie)
        assertEquals(setOf("u1", "u2"), tie.winnerUids.toSet())
    }

    @Test
    fun `mansion layout has 4 chairs and all 5 rooms plus courtyard`() {
        assertEquals(4, MansionLayout.chairs.size)
        val roomsCovered = MansionLayout.allStealableItems.map { it.roomId }.toSet()
        assertTrue(roomsCovered.contains(MansionRoomId.DRAWING_ROOM))
        assertTrue(roomsCovered.contains(MansionRoomId.KITCHEN))
        assertTrue(roomsCovered.contains(MansionRoomId.BEDROOM))
        assertTrue(roomsCovered.contains(MansionRoomId.OFFICE_ROOM))
        assertTrue(roomsCovered.contains(MansionRoomId.SAFE_ROOM))
        assertEquals(MansionRoomId.COURTYARD, MansionLayout.roomAt(0f, 10.2f))
    }
}
