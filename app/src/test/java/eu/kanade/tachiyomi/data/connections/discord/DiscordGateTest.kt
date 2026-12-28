package eu.kanade.tachiyomi.data.connections.discord

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DiscordGateTest {

    private val account = DiscordAccount(id = "1", username = "a", avatarUrl = null, token = "t", isActive = true)

    @Test
    fun `nothing connected leaves the SDK alone`() {
        shouldLoadDiscord(featureOn = true, null, null, emptyList()) shouldBe false
        shouldLoadDiscord(featureOn = true, "", " ", listOf(account.copy(isActive = false))) shouldBe false
        shouldLoadDiscord(featureOn = true, null, null, listOf(account.copy(token = ""))) shouldBe false
    }

    @Test
    fun `a connected account with the feature off leaves the SDK alone`() {
        shouldLoadDiscord(featureOn = false, "t", "r", listOf(account)) shouldBe false
    }

    @Test
    fun `any sign of a connected account loads it when the feature is on`() {
        shouldLoadDiscord(featureOn = true, "t", null, emptyList()) shouldBe true
        shouldLoadDiscord(featureOn = true, null, "r", emptyList()) shouldBe true
        shouldLoadDiscord(featureOn = true, null, null, listOf(account)) shouldBe true
    }
}
