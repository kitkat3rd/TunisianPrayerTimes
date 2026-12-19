package com.tunisianprayertimes.mosqueadmin

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.tunisianprayertimes.tv.remote.CompanionProtocol
import com.tunisianprayertimes.tv.update.GithubReleases
import com.tunisianprayertimes.tv.update.ReleaseAsset
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale

internal class VerifiedTvApk(val file: File, val app: TelevisionApp, val versionCode: Long, val minSdk: Int)
internal data class PreparedTvApk(val apk: VerifiedTvApk, val cachedFallback: Boolean = false)

/** Provisioning only accepts the project's TV APK and its pinned release certificate. */
internal class TvApks(private val context: Context) {
    private val installerCache = File(context.cacheDir, "installer-tv.apk")

    fun prepareForInstall(onDownload: () -> Unit): PreparedTvApk? {
        // Debug builds only, for a rehearsal with an unpublished TV build: a TV debug APK placed in the app's files
        // folder as tv-test.apk (with adb and run-as) is installed instead of the GitHub release. It must still match
        // the certificate given with -PtvTestCertificate.
        if (BuildConfig.DEBUG) {
            val test = File(context.filesDir, "tv-test.apk")
            if (test.isFile) return PreparedTvApk(storeForInstall(test.inputStream().use { saveAndCheck(it) }))
        }
        val cached = if (installerCache.isFile && installerCache.length() in 1..CompanionProtocol.MAX_APK_BYTES) {
            available { checkArchive(installerCache) }
        } else null
        val release = available { latest() } ?: return cached?.let { PreparedTvApk(it, cachedFallback = true) }
        if (cached?.app == TelevisionApp.GITHUB && cached.versionCode == release.versionCode.toLong() &&
            installerCache.length() == release.size &&
            (release.sha256 == null || available { fileDigest(installerCache) } == release.sha256)
        ) {
            return PreparedTvApk(cached)
        }
        onDownload()
        val downloaded = available { storeForInstall(download(release)) }
        return downloaded?.let { PreparedTvApk(it) } ?: cached?.let { PreparedTvApk(it, cachedFallback = true) }
    }

    fun importForInstall(uri: Uri): PreparedTvApk = PreparedTvApk(storeForInstall(open(uri)))

    private fun storeForInstall(apk: VerifiedTvApk): VerifiedTvApk {
        try {
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            Files.move(apk.file.toPath(), installerCache.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            return VerifiedTvApk(installerCache, apk.app, apk.versionCode, apk.minSdk)
        } finally {
            apk.file.delete()
        }
    }

    private fun <T> available(action: () -> T): T? = try {
        action()
    } catch (e: IOException) {
        if (Thread.currentThread().isInterrupted) throw e
        if (BuildConfig.DEBUG) android.util.Log.w("MosqueAdmin", "TV APK unavailable", e)
        null
    }

    private fun fileDigest(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val data = ByteArray(64 * 1024)
            while (true) {
                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                val count = input.read(data)
                if (count < 0) break
                digest.update(data, 0, count)
            }
        }
        return digest.digest().hex()
    }

    fun latest(): ReleaseAsset? {
        val first = releasePage(GithubReleases.FIRST_PAGE_URL)
        var newest = GithubReleases.newest(first.tvReleases, 0)
        if (newest == null && first.size == GithubReleases.FIRST_PAGE_SIZE) {
            for (page in 1..GithubReleases.MAX_PAGES) {
                val releases = releasePage(GithubReleases.pageUrl(page))
                val candidate = GithubReleases.newest(releases.tvReleases, 0)
                if (candidate != null && candidate.versionCode > (newest?.versionCode ?: 0)) newest = candidate
                if (releases.size < GithubReleases.PAGE_SIZE) break
            }
        }
        return newest
    }

    fun download(asset: ReleaseAsset): VerifiedTvApk =
        withDownload(asset.url) { source -> saveAndCheck(source, asset) }

    fun playListingAvailable(): Boolean = runCatching {
        val connection = internet(URL(CompanionProtocol.PLAY_LISTING))
            as HttpURLConnection
        try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = false
            connection.responseCode == HttpURLConnection.HTTP_OK
        } finally {
            connection.disconnect()
        }
    }.getOrDefault(false)

    fun open(uri: Uri): VerifiedTvApk = context.contentResolver.openInputStream(uri)?.use { saveAndCheck(it) }
        ?: throw SetupFailure("تعذّرت قراءة ملف التطبيق.")

    private fun releasePage(url: String): GithubReleases.Page =
        withDownload(url) { input -> GithubReleases.page(input.readBoundedBytes(12 * 1024 * 1024).decodeToString()) }
            ?: throw SetupFailure("تعذّرت قراءة قائمة الإصدارات.")

    private fun saveAndCheck(input: InputStream, expected: ReleaseAsset? = null): VerifiedTvApk {
        val file = File.createTempFile("mosque-tv-", ".apk", context.cacheDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var size = 0L
            file.outputStream().use { output ->
                val data = ByteArray(64 * 1024)
                while (true) {
                    if (Thread.currentThread().isInterrupted) throw InterruptedException()
                    val count = input.read(data)
                    if (count < 0) break
                    size += count
                    if (size > CompanionProtocol.MAX_APK_BYTES || (expected != null && size > expected.size)) throw IOException("APK size")
                    digest.update(data, 0, count)
                    output.write(data, 0, count)
                }
            }
            if (expected != null && (file.length() != expected.size || expected.sha256?.let { digest.digest().hex() != it } == true)) {
                throw SetupFailure("ملف تطبيق التلفاز غير مكتمل أو تغيّر أثناء التنزيل.")
            }
            return checkArchive(file, expected)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun checkArchive(file: File, expected: ReleaseAsset? = null): VerifiedTvApk {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: throw SetupFailure("لم يُقرأ الملف كتطبيق أندرويد صالح.")
        val app = TelevisionApp.forPackage(archive.packageName)?.takeIf { it.github }
            ?: throw SetupFailure("اختر ملف إصدار GitHub المخصّص للتلفاز.")
        val wantPin = if (app == TelevisionApp.GITHUB_DEBUG) BuildConfig.TV_TEST_CERTIFICATE else BuildConfig.TV_CERTIFICATE
        val signers = if (Build.VERSION.SDK_INT >= 28) archive.signingInfo?.apkContentsSigners else archive.signatures
        if (wantPin.isBlank() || signers?.size != 1 ||
            MessageDigest.getInstance("SHA-256").digest(signers.single().toByteArray()).hex() != wantPin
        ) {
            throw SetupFailure("توقيع الملف لا يطابق تطبيق التلفاز. اختر النسخة الرسمية.")
        }
        val versionCode = PackageInfoCompat.getLongVersionCode(archive)
        if (versionCode <= 0L) throw SetupFailure("تعذّر قراءة إصدار التطبيق من الملف.")
        if (expected != null && (app != TelevisionApp.GITHUB || versionCode != expected.versionCode.toLong() ||
                    archive.versionName != expected.versionName)) {
            throw SetupFailure("الإصدار داخل الملف لا يطابق الإصدار المطلوب.")
        }
        return VerifiedTvApk(file, app, versionCode, archive.applicationInfo?.minSdkVersion ?: 26)
    }

    private fun <T> withDownload(address: String, read: (InputStream) -> T): T {
        var url = URL(address)
        repeat(5) {
            if (url.protocol != "https" || url.host !in GITHUB_HOSTS || url.userInfo != null) throw IOException("Download address")
            val connection = (internet(url) as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 15_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Mosque Screen")
            }
            try {
                when (connection.responseCode) {
                    200 -> return connection.inputStream.use(read)
                    in 300..399 -> url = URL(url, connection.getHeaderField("Location") ?: throw IOException("Redirect"))
                    else -> throw IOException("Download failed")
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    /**
     * The phone's default network (mobile data or a Wi‑Fi with internet), even while the setup binds the app to a
     * mosque Wi‑Fi that has no internet.
     */
    private fun internet(url: URL) =
        context.getSystemService(android.net.ConnectivityManager::class.java)?.activeNetwork?.openConnection(url)
            ?: url.openConnection()

    private fun ByteArray.hex() = joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 255) }

    private companion object {
        val GITHUB_HOSTS = setOf("api.github.com", "github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")
    }
}
