package com.v2plus.app.dto

data class ImportBatchResult(
    val configCount: Int = 0,
    val subscriptionCount: Int = 0,
    val update: SubscriptionUpdateResult = SubscriptionUpdateResult(),
) {
    val loadedProfileCount: Int
        get() = configCount + update.configCount
}