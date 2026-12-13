package eu.kanade.tachiyomi.data.updater

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.release.interactor.GetApplicationRelease
import tachiyomi.domain.release.model.Release

class AppUpdateNotifyDecisionTest {

    private fun newUpdate(version: String) = GetApplicationRelease.Result.NewUpdate(
        Release(version, "info", "https://example.com/release", "https://example.com/app.apk"),
    )

    private fun decide(
        result: GetApplicationRelease.Result,
        last: String = "",
        updaterEnabled: Boolean = true,
        backgroundCheck: Boolean = true,
    ) = shouldNotifyAppUpdate(updaterEnabled, backgroundCheck, result, last)

    @Test
    fun `notifies for a new version that was not notified yet`() {
        decide(newUpdate("v0.22.11.0")) shouldBe true
        decide(newUpdate("v0.22.11.0"), last = "v0.22.10.0") shouldBe true
    }

    @Test
    fun `does not notify twice for the same version`() {
        decide(newUpdate("v0.22.11.0"), last = "v0.22.11.0") shouldBe false
    }

    @Test
    fun `notifies again when an even newer version appears`() {
        decide(newUpdate("v0.22.12.0"), last = "v0.22.11.0") shouldBe true
    }

    @Test
    fun `does not notify when already on the latest or no usable asset`() {
        decide(GetApplicationRelease.Result.NoNewUpdate) shouldBe false
        decide(GetApplicationRelease.Result.OsTooOld) shouldBe false
    }

    @Test
    fun `does not notify when the updater or the toggle is off`() {
        decide(newUpdate("v0.22.11.0"), updaterEnabled = false) shouldBe false
        decide(newUpdate("v0.22.11.0"), backgroundCheck = false) shouldBe false
    }

    @Test
    fun `does not notify for a blank version`() {
        decide(newUpdate(" ")) shouldBe false
    }
}
