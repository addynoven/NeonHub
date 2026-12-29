package tachiyomi.domain.release.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService

class GetApplicationReleaseTest {

    private lateinit var getApplicationRelease: GetApplicationRelease
    private lateinit var releaseService: ReleaseService

    @BeforeEach
    fun beforeEach() {
        releaseService = mockk()

        getApplicationRelease = GetApplicationRelease(releaseService)
    }

    @Test
    fun `When has update but is nightly expect new update`() = runTest {
        val release = Release(
            "r2000",
            "info",
            "http://example.com/release_link",
            "http://example.com/release_link.apk",
        )

        coEvery { releaseService.latest(any()) } returns release

        val result = getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isFoss = false,
                isNightly = true,
                commitCount = 1000,
                versionName = "",
                repository = "test",
            ),
        )

        (result as GetApplicationRelease.Result.NewUpdate).release shouldBe GetApplicationRelease.Result.NewUpdate(
            release,
        ).release
    }

    @Test
    fun `When has update expect new update`() = runTest {
        val release = Release(
            "v2.0.0",
            "info",
            "http://example.com/release_link",
            "http://example.com/release_link.apk",
        )

        coEvery { releaseService.latest(any()) } returns release

        val result = getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isFoss = false,
                isNightly = false,
                commitCount = 0,
                versionName = "v1.0.0",
                repository = "test",
            ),
        )

        (result as GetApplicationRelease.Result.NewUpdate).release shouldBe GetApplicationRelease.Result.NewUpdate(
            release,
        ).release
    }

    @Test
    fun `When has no update expect no new update`() = runTest {
        val release = Release(
            "v1.0.0",
            "info",
            "http://example.com/release_link",
            "http://example.com/release_link.apk",
        )

        coEvery { releaseService.latest(any()) } returns release

        val result = getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isFoss = false,
                isNightly = false,
                commitCount = 0,
                versionName = "v2.0.0",
                repository = "test",
            ),
        )

        result shouldBe GetApplicationRelease.Result.NoNewUpdate
    }

    private suspend fun check(installed: String, latest: String): GetApplicationRelease.Result {
        coEvery { releaseService.latest(any()) } returns
            Release(latest, "info", "http://example.com/release_link", "http://example.com/release_link.apk")
        return getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isFoss = false,
                isNightly = false,
                commitCount = 0,
                versionName = installed,
                repository = "test",
            ),
        )
    }

    @Test
    fun `0_23_1_1 sees 1_0_0 as newer`() = runTest {
        (check("0.23.1.1", "v1.0.0-custom") is GetApplicationRelease.Result.NewUpdate) shouldBe true
    }

    @Test
    fun `1_0_0 does not see itself as newer`() = runTest {
        check("1.0.0", "v1.0.0-custom") shouldBe GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `1_0_0 does not see 0_23_1_1 as newer`() = runTest {
        check("1.0.0", "v0.23.1.1-custom") shouldBe GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `1_0_0 sees 1_0_1 as newer`() = runTest {
        (check("1.0.0", "v1.0.1-custom") is GetApplicationRelease.Result.NewUpdate) shouldBe true
    }

    @Test
    fun `a missing part counts as zero`() = runTest {
        check("1.0.0", "v1.0-custom") shouldBe GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `1_0 sees 1_0_1 as newer`() = runTest {
        (check("1.0", "v1.0.1-custom") is GetApplicationRelease.Result.NewUpdate) shouldBe true
    }

    @Test
    fun `0_23_1_1 sees 0_23_2 as newer`() = runTest {
        (check("0.23.1.1", "v0.23.2-custom") is GetApplicationRelease.Result.NewUpdate) shouldBe true
    }
}
