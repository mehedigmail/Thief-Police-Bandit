package com.example.game

import com.example.data.GameRole
import com.example.data.MansionItem
import com.example.data.StealableCategory
import kotlin.random.Random

data class RoundScoreOutcome(
    val policeWon: Boolean,
    val scoresByUid: Map<String, Int>
)

data class MatchEndOutcome(
    val winnerUids: List<String>,
    val isTie: Boolean,
    val highestScore: Int
)

object GameRulesEngine {

    /**
     * Randomly assigns the 4 exact roles (Police, Thief, Bandit, Safe) across 4 players.
     */
    fun assignRolesRandomly(
        playerUids: List<String>,
        random: Random = Random.Default
    ): Map<String, GameRole> {
        require(playerUids.size == 4) { "Match must have exactly 4 players" }
        val roles = listOf(
            GameRole.POLICE,
            GameRole.THIEF,
            GameRole.BANDIT,
            GameRole.SAFE
        ).shuffled(random)
        return playerUids.zip(roles).toMap()
    }

    /**
     * Validates whether a player with [role] can steal [item].
     * - Thief can ONLY steal household & electronic items.
     * - Bandit can ONLY steal money, gold, diamonds & precious jewelry.
     * - Police and Safe cannot steal anything.
     */
    fun canRoleStealItem(role: GameRole, item: MansionItem): Boolean {
        return when (role) {
            GameRole.THIEF -> item.category == StealableCategory.ELECTRONICS_THIEF
            GameRole.BANDIT -> item.category == StealableCategory.VALUABLES_BANDIT
            GameRole.POLICE, GameRole.SAFE -> false
        }
    }

    fun ineligibleReasonBengali(role: GameRole, item: MansionItem): String {
        return when (role) {
            GameRole.THIEF -> if (item.category == StealableCategory.VALUABLES_BANDIT) {
                "চোর টাকা, সোনা বা হীরা নিতে পারবে না! শুধু ইলেকট্রনিক্স নিন।"
            } else ""
            GameRole.BANDIT -> if (item.category == StealableCategory.ELECTRONICS_THIEF) {
                "ডাকাত টিভি, ল্যাপটপ বা ইলেকট্রনিক্স নিতে পারবে না! শুধু টাকা ও স্বর্ণ-রত্ন নিন।"
            } else ""
            GameRole.POLICE -> "পুলিশ চেয়ারে বসে থাকবেন, বাড়িতে ঢুকতে পারবেন না।"
            GameRole.SAFE -> "সেফ চেয়ারে বসে থাকবেন, বাড়িতে ঢুকতে পারবেন না।"
        }
    }

    /**
     * Calculates exact round scores:
     * - Police: 80 if BOTH Thief & Bandit are guessed correctly, else 0.
     * - Thief: 40 if Police guessed wrong, else 0.
     * - Bandit: 60 if Police guessed wrong, else 0.
     * - Safe: Always 90.
     */
    fun evaluateRound(
        policeUid: String,
        thiefUid: String,
        banditUid: String,
        safeUid: String,
        guessedThiefUid: String,
        guessedBanditUid: String
    ): RoundScoreOutcome {
        val policeWon = guessedThiefUid == thiefUid && guessedBanditUid == banditUid
        val scores = mapOf(
            policeUid to if (policeWon) GameRole.POLICE.winPoints else GameRole.POLICE.losePoints,
            thiefUid to if (!policeWon) GameRole.THIEF.winPoints else GameRole.THIEF.losePoints,
            banditUid to if (!policeWon) GameRole.BANDIT.winPoints else GameRole.BANDIT.losePoints,
            safeUid to GameRole.SAFE.winPoints
        )
        return RoundScoreOutcome(
            policeWon = policeWon,
            scoresByUid = scores
        )
    }

    /**
     * Resolves 5-round winner(s). If two or more players tie at the highest score,
     * marks [isTie] = true and returns all tied winners instead of inventing a tie-breaker.
     * Note: Only a solo overall winner receives +1 level.
     */
    fun evaluateMatchWinner(totalScoresByUid: Map<String, Int>): MatchEndOutcome {
        if (totalScoresByUid.isEmpty()) {
            return MatchEndOutcome(emptyList(), isTie = false, highestScore = 0)
        }
        val highest = totalScoresByUid.values.maxOrNull() ?: 0
        val winners = totalScoresByUid.filterValues { it == highest }.keys.toList()
        return MatchEndOutcome(
            winnerUids = winners,
            isTie = winners.size > 1,
            highestScore = highest
        )
    }
}
