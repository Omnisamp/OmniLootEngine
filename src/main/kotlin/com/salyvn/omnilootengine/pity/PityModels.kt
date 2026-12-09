package com.salyvn.omnilootengine.pity

data class ItemReward(
    val material: String,
    val amount: Int
)

data class PityPool(
    val id: String,
    val displayName: String,
    val iconMaterial: String,
    val rarityId: String,
    val baseChance: Double,
    val increment: Double,
    val hardPity: Int,
    val rewardCommands: List<String>,
    val rewardMoney: Double,
    val rewardItem: ItemReward?
) {
    fun chanceAt(counter: Int): Double =
        (baseChance + increment * counter.coerceAtLeast(0)).coerceIn(0.0, 1.0)

    fun isHardPityHit(counter: Int): Boolean =
        hardPity > 0 && counter + 1 >= hardPity

    fun chancePercentAt(counter: Int): Double = chanceAt(counter) * 100.0
}

data class RollResult(
    val pool: PityPool,
    val won: Boolean,
    val counterBefore: Int,
    val counterAfter: Int,
    val chanceUsed: Double,
    val hardPity: Boolean
)

data class PoolStatus(
    val pool: PityPool,
    val counter: Int,
    val nextChance: Double,
    val nextIsHardPity: Boolean
)
