package aos.vimo.data.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Instant

class GitHubReleaseTest {
    private fun asset(
        name: String,
        size: Long = 1,
        digest: String? = null,
    ) = GitHubAsset(name, "https://example.test/$name", size, digest)

    private val splits = listOf(asset("vimo-armeabi-v7a.apk"), asset("vimo-foss-arm64-v8a.apk"), asset("vimo-arm64-v8a.apk"))

    @Test
    fun `an arm64 device gets the arm64 github build`() {
        assertThat(selectApk(splits, listOf("arm64-v8a", "armeabi-v7a"))?.name).isEqualTo("vimo-arm64-v8a.apk")
    }

    @Test
    fun `an arm32 device gets the armv7 build`() {
        assertThat(selectApk(splits, listOf("armeabi-v7a", "armeabi"))?.name).isEqualTo("vimo-armeabi-v7a.apk")
    }

    @Test
    fun `an unpublished abi gets nothing when there is no universal build`() {
        assertThat(selectApk(splits, listOf("x86_64", "x86"))).isNull()
    }

    @Test
    fun `an unpublished abi falls back to the universal build`() {
        assertThat(selectApk(splits + asset("vimo.apk"), listOf("x86_64"))?.name).isEqualTo("vimo.apk")
    }

    @Test
    fun `a foss build is never picked`() {
        assertThat(selectApk(listOf(asset("vimo-foss.apk"), asset("vimo.apk")), listOf("arm64-v8a"))?.name).isEqualTo("vimo.apk")
    }

    @Test
    fun `an auth build is never picked for github`() {
        val assets = listOf(asset("vimo-auth.apk"), asset("vimo-auth-arm64-v8a.apk"), asset("vimo.apk"))

        assertThat(selectApk(assets, listOf("arm64-v8a"))?.name).isEqualTo("vimo.apk")
        assertThat(selectApk(listOf(asset("vimo-auth.apk")), listOf("arm64-v8a"))).isNull()
    }

    @Test
    fun `the auth build picks only auth apks`() {
        val assets = splits + listOf(asset("vimo.apk"), asset("vimo-auth-armeabi-v7a.apk"), asset("vimo-auth-arm64-v8a.apk"))

        assertThat(selectApk(assets, listOf("arm64-v8a"), "vimo-auth")?.name).isEqualTo("vimo-auth-arm64-v8a.apk")
        assertThat(selectApk(assets, listOf("x86_64"), "vimo-auth")).isNull()
        assertThat(selectApk(splits + asset("vimo.apk"), listOf("arm64-v8a"), "vimo-auth")).isNull()
    }

    @Test
    fun `the auth nightly picks only the auth nightly apk`() {
        val nightly =
            GitHubRelease(tagName = "nightly", assets = listOf(asset("vimo-nightly-1430.apk"), asset("vimo-auth-nightly-1431.apk")))

        assertThat(
            nightly.toNightlyReleaseIfNewer(currentRun = 1428, apkPrefix = "vimo-auth")?.apk?.name,
        ).isEqualTo("vimo-auth-nightly-1431.apk")
        assertThat(nightly.toNightlyReleaseIfNewer(currentRun = 1428)?.apk?.name).isEqualTo("vimo-nightly-1430.apk")
    }

    @Test
    fun `versions compare numerically and ignore the prefix and suffix`() {
        assertThat(AppVersions.isNewer("v2.10.0", "2.9.9")).isTrue()
        assertThat(AppVersions.isNewer("v2.2.5", "2.2.5-debug")).isFalse()
        assertThat(AppVersions.isNewer("2.2", "2.2.0")).isFalse()
        assertThat(AppVersions.isNewer("v2.2.1", "2.3.0")).isFalse()
    }

    @Test
    fun `a newer release carries its apk size, digest and date`() {
        val json =
            """
            {"tag_name":"v2.3.0","body":"## New features","html_url":"https://github.com/mdtt63729-ui/Vimo/releases/tag/v2.3.0",
             "published_at":"2026-09-28T10:00:00Z","draft":false,
             "assets":[{"name":"vimo-arm64-v8a.apk","browser_download_url":"https://example.test/a","size":17613193,
                        "digest":"sha256:F900AB"}]}
            """.trimIndent()

        val release = parseGitHubRelease(json).toAppReleaseIfNewer("2.2.5", listOf("arm64-v8a"))

        assertThat(release?.version).isEqualTo("2.3.0")
        assertThat(release?.publishedAt).isEqualTo(Instant.parse("2026-09-28T10:00:00Z"))
        assertThat(release?.apk).isEqualTo(ReleaseApk("vimo-arm64-v8a.apk", "https://example.test/a", 17613193, "f900ab"))
    }

    @Test
    fun `the running version is not an update`() {
        val release = GitHubRelease(tagName = "v2.2.5").toAppReleaseIfNewer("2.2.5", listOf("arm64-v8a"))

        assertThat(release).isNull()
    }

    @Test
    fun `a newer nightly run is offered with its own apk`() {
        val nightly = GitHubRelease(tagName = "nightly", assets = listOf(asset("vimo-nightly-1430.apk"), asset("checksums.txt")))

        val release = nightly.toNightlyReleaseIfNewer(currentRun = 1428)

        assertThat(release?.version).isEqualTo("nightly.1430")
        assertThat(release?.apk?.name).isEqualTo("vimo-nightly-1430.apk")
    }

    @Test
    fun `nightly release notes are filtered to runs newer than the installed one`() {
        val body = "Built from abc by run 1430.\n\n# Run 1430\n\n## Fixed\n- New fix (#2)\n\n# Run 1427\n\n## New\n- Old feature (#1)"
        val nightly = GitHubRelease(tagName = "nightly", body = body, assets = listOf(asset("vimo-nightly-1430.apk")))

        val notes = nightly.toNightlyReleaseIfNewer(currentRun = 1428)?.notes

        assertThat(notes).isEqualTo("Built from abc by run 1430.\n\n## Fixed\n- New fix (#2)")
    }

    @Test
    fun `a nightly is dated by its apk because the rolling release keeps its first date`() {
        val apk = GitHubAsset("vimo-nightly-1430.apk", "https://example.test/a", 1, null, updatedAt = "2026-11-04T13:32:28Z")
        val nightly = GitHubRelease(tagName = "nightly", publishedAt = "2026-09-29T11:39:22Z", assets = listOf(apk))

        assertThat(nightly.toNightlyReleaseIfNewer(currentRun = 1428)?.publishedAt).isEqualTo(Instant.parse("2026-11-04T13:32:28Z"))
    }

    @Test
    fun `a nightly apk without a date falls back to the release date`() {
        val nightly =
            GitHubRelease(tagName = "nightly", publishedAt = "2026-09-29T11:39:22Z", assets = listOf(asset("vimo-nightly-1430.apk")))

        assertThat(nightly.toNightlyReleaseIfNewer(currentRun = 1428)?.publishedAt).isEqualTo(Instant.parse("2026-09-29T11:39:22Z"))
    }

    @Test
    fun `the update page names a nightly by its run and a stable build by its version`() {
        assertThat(AppVersions.installedLabel("3.0.0-nightly.1914+52d4b63", nightlyRun = 1914)).isEqualTo("nightly.1914")
        assertThat(AppVersions.installedLabel("3.0.0-nightly", nightlyRun = 0)).isEqualTo("3.0.0")
        assertThat(AppVersions.installedLabel("3.0.0", nightlyRun = 0)).isEqualTo("3.0.0")
    }

    @Test
    fun `the running nightly or an older one is not an update`() {
        val nightly = GitHubRelease(tagName = "nightly", assets = listOf(asset("vimo-nightly-1428.apk")))

        assertThat(nightly.toNightlyReleaseIfNewer(currentRun = 1428)).isNull()
        assertThat(nightly.toNightlyReleaseIfNewer(currentRun = 1500)).isNull()
    }

    @Test
    fun `a local nightly build never offers an update`() {
        val nightly = GitHubRelease(tagName = "nightly", assets = listOf(asset("vimo-nightly-1430.apk")))

        assertThat(nightly.toNightlyReleaseIfNewer(currentRun = 0)).isNull()
    }

    @Test
    fun `a nightly release without a nightly apk offers nothing`() {
        val nightly = GitHubRelease(tagName = "nightly", assets = listOf(asset("vimo.apk"), asset("vimo-arm64-v8a.apk")))

        assertThat(nightly.toNightlyReleaseIfNewer(currentRun = 1)).isNull()
    }

    @Test
    fun `the stable updater never picks a nightly apk`() {
        assertThat(selectApk(listOf(asset("vimo-nightly-1430.apk")), listOf("arm64-v8a"))).isNull()
    }
}
