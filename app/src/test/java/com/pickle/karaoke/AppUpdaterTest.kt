package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun versionParseHandlesPrefixAndPartialForms() {
        assertEquals(AppUpdater.Version(1, 0, 0), AppUpdater.Version.parse("v1.0.0"))
        assertEquals(AppUpdater.Version(1, 4, 10), AppUpdater.Version.parse("1.4.10"))
        assertEquals(AppUpdater.Version(1, 0, 0), AppUpdater.Version.parse("v1.0.0-rc1"))
        assertEquals(AppUpdater.Version(2, 3, 0), AppUpdater.Version.parse("2.3"))
        assertNull(AppUpdater.Version.parse(null))
        assertNull(AppUpdater.Version.parse("release"))
        assertNull(AppUpdater.Version.parse(""))
    }

    @Test
    fun versionCompareIsNumericNotLexicographic() {
        assertTrue(AppUpdater.Version(1, 0, 10) > AppUpdater.Version(1, 0, 9))
        assertTrue(AppUpdater.Version(2, 0, 0) > AppUpdater.Version(1, 9, 9))
        assertTrue(AppUpdater.Version(1, 1, 0) > AppUpdater.Version(1, 0, 99))
        assertEquals(0, AppUpdater.Version(1, 0, 0).compareTo(AppUpdater.Version(1, 0, 0)))
    }

    @Test
    fun isNewerDetectsNewerRemoteVersion() {
        assertTrue(AppUpdater.isNewer("v1.0.1", "1.0.0"))
        assertTrue(AppUpdater.isNewer("v1.1.0", "1.0.0"))
        assertTrue(AppUpdater.isNewer("v2.0.0", "v1.9.9"))
    }

    @Test
    fun isNewerFalseForSameOlderOrInvalid() {
        assertFalse(AppUpdater.isNewer("v1.0.0", "1.0.0"))
        assertFalse(AppUpdater.isNewer("v0.9.0", "1.0.0"))
        assertFalse(AppUpdater.isNewer("not-a-version", "1.0.0"))
        assertFalse(AppUpdater.isNewer("v1.0.1", null))
        assertFalse(AppUpdater.isNewer(null, "1.0.0"))
    }

    @Test
    fun sha256OfBytesMatchesKnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            AppUpdater.Sha256.ofBytes("abc".toByteArray())
        )
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            AppUpdater.Sha256.ofBytes(ByteArray(0))
        )
    }

    @Test
    fun extractSha256FromReleaseBodyVariants() {
        val hash = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        assertEquals(hash, AppUpdater.Sha256.extractFromReleaseBody("PickleKaraoke-v1.0.0-dark.apk\n\nSHA-256: $hash"))
        assertEquals(hash, AppUpdater.Sha256.extractFromReleaseBody("**SHA-256**: `$hash`"))
        assertEquals(hash, AppUpdater.Sha256.extractFromReleaseBody("sha256 = $hash"))
        assertEquals(hash, AppUpdater.Sha256.extractFromReleaseBody("SHA-256：$hash"))
        assertEquals(hash, AppUpdater.Sha256.extractFromReleaseBody("SHA256: ${hash.uppercase()}"))
    }

    @Test
    fun extractSha256RequiresSeparatorAnd64Hex() {
        assertNull(AppUpdater.Sha256.extractFromReleaseBody("SHA-256 `039c78a4` (서명 지문)"))
        assertNull(AppUpdater.Sha256.extractFromReleaseBody("SHA-256: 1234abcd"))
        assertNull(AppUpdater.Sha256.extractFromReleaseBody(""))
        assertNull(AppUpdater.Sha256.extractFromReleaseBody(null))
    }

    @Test
    fun extractSha256IgnoresSignatureFingerprintBeforeApkHash() {
        val apkHash = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        val sigNote = "서명 인증서 지문(SHA-256) 039c78a4"
        val body = "$sigNote\n\nSHA-256: $apkHash"
        assertEquals(apkHash, AppUpdater.Sha256.extractFromReleaseBody(body))
    }

    @Test
    fun verifyReturnsVerifiedForMatchingHashCaseInsensitive() {
        val h = "ABCDEF0123456789abcdef0123456789abcdef0123456789abcdef0123456789"
        val result = AppUpdater.verify(h, h.lowercase())
        assertTrue(result is AppUpdater.VerifyResult.Verified)
        assertEquals(h.lowercase(), (result as AppUpdater.VerifyResult.Verified).sha256)
    }

    @Test
    fun verifyReturnsMismatchForDifferentHash() {
        val result = AppUpdater.verify("a".repeat(64), "b".repeat(64))
        assertTrue(result is AppUpdater.VerifyResult.Mismatch)
        assertEquals("a".repeat(64), (result as AppUpdater.VerifyResult.Mismatch).expected)
    }

    @Test
    fun verifyReturnsMissingHashWhenExpectedAbsent() {
        assertTrue(AppUpdater.verify(null, "a".repeat(64)) is AppUpdater.VerifyResult.MissingHash)
        assertTrue(AppUpdater.verify("  ", "a".repeat(64)) is AppUpdater.VerifyResult.MissingHash)
    }

    @Test
    fun pickApkAssetPrefersPickleKaraokeName() {
        val assets = listOf(
            AppUpdater.Asset("notes.txt", "api1", "browser1", 10),
            AppUpdater.Asset("other.apk", "api2", "browser2", 20),
            AppUpdater.Asset("PickleKaraoke-v1.0.0-dark.apk", "api3", "browser3", 30),
        )
        assertEquals("PickleKaraoke-v1.0.0-dark.apk", AppUpdater.pickApkAsset(assets)?.name)
    }

    @Test
    fun pickApkAssetFallsBackToFirstApkOrNull() {
        val assets = listOf(
            AppUpdater.Asset("notes.txt", "api1", "browser1", 10),
            AppUpdater.Asset("something.apk", "api2", "browser2", 20),
        )
        assertEquals("something.apk", AppUpdater.pickApkAsset(assets)?.name)
        assertNull(AppUpdater.pickApkAsset(listOf(AppUpdater.Asset("notes.txt", "", "", 1))))
        assertNull(AppUpdater.pickApkAsset(emptyList()))
    }

    @Test
    fun downloadUrlUsesBrowserUrlForPublicRepo() {
        val asset = AppUpdater.Asset("PickleKaraoke-v1.0.0-dark.apk", "api", "https://github.com/.../download", 1)
        assertEquals("https://github.com/.../download", AppUpdater.downloadUrlFor(asset))
    }

    @Test
    fun releaseInfoExposesShaFromBody() {
        val hash = "b".repeat(64)
        val release = AppUpdater.ReleaseInfo(
            tagName = "v1.0.1",
            title = "v1.0.1",
            body = "SHA-256: $hash",
            asset = AppUpdater.Asset("PickleKaraoke-v1.0.1-dark.apk", "", "", 100)
        )
        assertEquals(hash, release.sha256)
    }

    @Test
    fun httpErrorMessages() {
        assertNull(AppUpdater.userMessageForHttp(200))
        assertNotNull(AppUpdater.userMessageForHttp(404))
        assertNotNull(AppUpdater.userMessageForHttp(403))
        assertNotNull(AppUpdater.userMessageForHttp(500))
        assertTrue(AppUpdater.userMessageForHttp(403)!!.contains("403"))
    }

    @Test
    fun repoConstantsPointToPickleKaraoke() {
        assertEquals("Jonghoon88", AppUpdater.OWNER)
        assertEquals("Pickle-karaoke", AppUpdater.REPO)
        assertEquals("https://api.github.com/repos/Jonghoon88/Pickle-karaoke/releases/latest", AppUpdater.LATEST_RELEASE_API)
        assertEquals(".fileprovider", AppUpdater.FILE_PROVIDER_SUFFIX)
        assertEquals("application/vnd.android.package-archive", AppUpdater.APK_MIME)
    }
}
