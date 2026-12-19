package com.tunisianprayertimes.mosqueadmin

import android.app.Application
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tunisianprayertimes.tv.remote.CompanionProtocol
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

internal enum class Page {
    SCREENS, PREPARE_APK, SETUP_NETWORK, JOIN_HOTSPOT, CONNECT, AUTHORIZE, INSTALL_TV, APPLY, PLAY,
    DISABLE_DEBUG, SCAN, APPROVAL, SCREEN, UPDATE, LOCATION, DASHBOARD, RESTART, FINISH_SETUP,
}

internal class AdminViewModel(private val app: Application) : AndroidViewModel(app) {
    private val saved = SavedScreens(app)
    private val apks = TvApks(app)
    private var adb: AdbSetup? = null
    private var setupScreen: SavedScreen? = null
    private var operation: Job? = null
    private var preparedApk: PreparedTvApk? = null
    private var hotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var hotspotRequest: Any? = null
    private var newInstallation: Television? = null
    internal var pairingAfterSetup = false
        private set
    private var autoLocationStarted = false
    private var locationPermissionRequested = false
    private val mosqueLocation by lazy {
        fun asset(name: String) = app.assets.open(name).bufferedReader().use { it.readText() }
        MosqueLocation(asset("tunisia-coverage.json"), asset("nearby-mosques.json"), asset("prayer-location-centres.json"))
    }

    var page by mutableStateOf(Page.SCREENS)
        private set
    var screens by mutableStateOf(emptyList<SavedScreen>())
        private set
    var current by mutableStateOf<SavedScreen?>(null)
        private set
    var status by mutableStateOf<ScreenStatus?>(null)
        private set
    var television by mutableStateOf<Television?>(null)
        private set
    var setupApk by mutableStateOf<Uri?>(null)
        private set
    var guidedSetup by mutableStateOf(false)
        private set
    var cachedApkFallback by mutableStateOf(false)
        private set
    var hotspot by mutableStateOf<HotspotCredentials?>(null)
        private set
    var usedSetupHotspot by mutableStateOf(false)
        private set
    var provisionNotice by mutableStateOf<String?>(null)
        private set
    var updateInfo by mutableStateOf<ScreenUpdateInfo?>(null)
        private set
    var fingerprint by mutableStateOf("")
        private set
    var approvalCode by mutableStateOf("")
        private set
    var working by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var backup by mutableStateOf<String?>(null)
        private set
    var restore by mutableStateOf<RestoreDraft?>(null)
        private set
    var dashboard by mutableStateOf<DashboardProxy?>(null)
        private set
    var dashboardSection by mutableStateOf("overview")
        private set
    var restartResult by mutableStateOf(false)
        private set
    var findingLocation by mutableStateOf(false)
        private set
    var locationSuggestion by mutableStateOf<LocationSuggestion?>(null)
        private set
    var locationName by mutableStateOf("")
        private set

    init {
        run("جارٍ تحميل التلفازات…", "تعذّرت قراءة التلفازات المحفوظة.") { screens = io { saved.load() } }
    }

    fun beginSetup(screen: SavedScreen? = null) {
        stopHotspot()
        guidedSetup = screen == null
        preparedApk = null
        cachedApkFallback = false
        usedSetupHotspot = false
        newInstallation = null
        if (guidedSetup) {
            current = null
            status = null
        }
        setupScreen = screen
        television = null
        setupApk = null
        provisionNotice = null
        change(if (guidedSetup) Page.PREPARE_APK else Page.CONNECT)
        if (guidedSetup) prepareApk()
    }

    fun prepareApk() {
        if (page != Page.PREPARE_APK) return
        val noApk = "تعذّر تنزيل تطبيق التلفاز ولا توجد نسخة محفوظة. اختر ملف APK."
        run("جارٍ البحث عن أحدث إصدار…", noApk) {
            val apk = io { apks.prepareForInstall { working = "جارٍ تنزيل تطبيق التلفاز…" } }
                ?: throw SetupFailure(noApk)
            usePreparedApk(apk)
        }
    }

    private fun usePreparedApk(apk: PreparedTvApk) {
        preparedApk = apk
        cachedApkFallback = apk.cachedFallback
        change(Page.SETUP_NETWORK)
    }

    fun startHotspot() {
        if (page != Page.SETUP_NETWORK || working != null) return
        val request = Any()
        hotspotRequest = request
        val failed = "تعذّر إنشاء نقطة الاتصال. حاول مجددًا أو استخدم شبكة مشتركة."
        run("جارٍ إنشاء نقطة الاتصال…", failed) {
            val started = withTimeoutOrNull(20_000) {
                hotspotReservation = startSetupHotspot(app) {
                    if (hotspotRequest === request) {
                        stopHotspot()
                        error = "توقّفت نقطة الاتصال. أعِد إنشاءها أو صِل الجهازين بشبكة مشتركة."
                    }
                }
                hotspotReservation?.credentials()
            }
            if (started == null) {
                stopHotspot()
                throw SetupFailure(failed)
            }
            hotspot = started
            usedSetupHotspot = true
            change(Page.JOIN_HOTSPOT)
        }
    }

    fun hotspotPermissionDenied() {
        if (page == Page.SETUP_NETWORK) error = "اسمح بإنشاء نقطة اتصال أو استخدم شبكة مشتركة."
    }

    fun continueToConnection() {
        if (working != null) return
        if (page == Page.SETUP_NETWORK || page == Page.JOIN_HOTSPOT && hotspot != null) change(Page.CONNECT)
    }

    private fun stopHotspot() {
        hotspotRequest = null
        hotspotReservation?.close()
        hotspotReservation = null
        hotspot = null
    }

    val setupHost: String get() = setupScreen?.endpoint?.host.orEmpty()

    fun connect(mode: DebugMode, address: String, pairCode: String, connectionPort: String) {
        if (working != null) return
        val pairing = if (mode == DebugMode.WIRELESS) Endpoint.parse(address.latinDigits()) else null
        val host = pairing?.host ?: address.trim().latinDigits()
        val code = pairCode.trim().latinDigits()
        val port = connectionPort.trim().latinDigits().takeIf { it.isNotEmpty() }?.toIntOrNull()
        if (!CompanionProtocol.isPrivateIpv4(host) || mode == DebugMode.WIRELESS &&
            (pairing == null || !code.matches(Regex("[0-9]{6}")) ||
                connectionPort.isNotBlank() && (port == null || port !in 1024..65535 || port == pairing.port))
        ) {
            error = if (mode == DebugMode.WIRELESS) "تحقّق من عنوان IP والرمز. يجب أن يختلف منفذ الاتصال عن منفذ الربط."
                else "أدخل عنوان IP للتلفاز من إعدادات الشبكة."
            return
        }
        change(Page.AUTHORIZE)
        run("جارٍ الاتصال بالتلفاز…", "تعذّر الاتصال. تحقّق من الشبكة وعنوان IP، واسمح بالاتصال من التلفاز.") {
            val access = io { AdbSetup() }
            adb = access
            try {
                if (pairing != null) {
                    fingerprint = ""
                    io { access.pair(pairing, code) }
                } else fingerprint = access.fingerprint
                val endpoint = when (mode) {
                    DebugMode.FIRE_OR_NETWORK -> Endpoint(host, 5555)
                    DebugMode.WIRELESS -> if (port != null) Endpoint(host, port) else {
                        findService(app, "_adb-tls-connect._tcp.", host = host)
                            ?: throw SetupFailure("أُنجز الربط. أدخل منفذ الاتصال من صفحة «Wireless debugging» ثم حاول ثانية برمز جديد.")
                    }
                }
                television = withTimeoutOrNull(75_000) { io { access.connect(endpoint) } }
                    ?: throw SetupFailure("انتهت مهلة الاتصال. وافق على الهاتف في التلفاز ثم أعد المحاولة.")
                if (guidedSetup) {
                    television?.takeIf { it.installed == null }?.let { newInstallation = it }
                    change(Page.INSTALL_TV)
                    installPrepared(access, checkNotNull(television))
                } else {
                    change(Page.APPLY)
                }
            } finally {
                if (page !in listOf(Page.APPLY, Page.INSTALL_TV)) releaseAdb()
            }
        }
    }

    fun selectApk(uri: Uri) {
        if (working != null) return
        if (page == Page.PREPARE_APK) {
            run("جارٍ فحص ملف التطبيق…", "تعذّر قراءة ملف التطبيق.") {
                usePreparedApk(io { apks.importForInstall(uri) })
            }
            return
        }
        if (page == Page.UPDATE) {
            uploadUpdateFile(uri)
            return
        }
        if (page !in listOf(Page.APPLY, Page.PLAY)) return
        setupApk = uri
        error = null
        if (page == Page.PLAY && television?.installed == null) change(Page.APPLY)
        if (page == Page.APPLY) deliver()
    }

    fun retryGuidedInstall() {
        val access = adb ?: return
        val tv = television ?: return
        if (page != Page.INSTALL_TV) return
        run("جارٍ التحقّق من تطبيق التلفاز…", "تعذّر تجهيز التطبيق. تحقّق من الاتصال ثم حاول مجددًا.") {
            installPrepared(access, tv)
        }
    }

    fun launchAfterSetupWarning() {
        val access = adb ?: return
        val tv = television?.takeIf { it.installed != null } ?: return
        if (page != Page.INSTALL_TV) return
        run("جارٍ فتح تطبيق التلفاز…", "تعذّر فتح تطبيق التلفاز. حاول مجددًا.") {
            provisionNotice = "التطبيق جاهز. لم تُستكمل إعدادات التشغيل التلقائي."
            finishDeployment(access, io { access.currentInstallation(tv) { working = it } }, configure = false, keepNotice = true)
        }
    }

    private suspend fun installPrepared(access: AdbSetup, initial: Television) {
        try {
            val current = io { access.currentInstallation(initial) { working = it } }
            val apk = checkNotNull(preparedApk).apk
            val needsApk = current.installed == null ||
                (current.installed == apk.app && (current.versionCode ?: 0L) < apk.versionCode)
            val installed = if (needsApk) {
                if (!apk.file.isFile) throw SetupFailure("ملف التثبيت لم يعُد متاحًا. ارجع إلى إعداد التلفاز واختر الملف من جديد.")
                withTimeoutOrNull(5 * 60_000L) { io { access.installApk(current, apk) { working = it } } }
                    ?: throw SetupFailure("انتهت مهلة التثبيت. حاول مجددًا للتحقّق من الإصدار.")
            } else current
            television = installed
            val initialSetup = newInstallation?.let { it.serial == installed.serial && it.model == installed.model } == true
            finishDeployment(access, installed, configure = initialSetup)
        } catch (e: IOException) {
            throw SetupFailure((e as? SetupFailure)?.visible ?: "تعذّر تجهيز التطبيق. تحقّق من الاتصال ثم حاول مجددًا.", e)
        }
    }

    fun finishGuidedSetup() {
        if (!guidedSetup) return
        stopHotspot()
        preparedApk = null
        guidedSetup = false
        pairingAfterSetup = false
        if (usedSetupHotspot) status = null
        change(Page.FINISH_SETUP)
    }

    fun leaveFinishedSetup() {
        if (page != Page.FINISH_SETUP) return
        val screen = current
        if (screen == null) change(Page.SCREENS) else open(screen)
    }

    fun provision() {
        val access = adb ?: return
        val tv = television ?: return
        run("جارٍ تجهيز التلفاز…", "تعذّر التجهيز. أعد الاتصال وحاول مرّة أخرى.") {
            finishDeployment(access, tv, configure = true)
        }
    }

    fun deliver() {
        val access = adb ?: return
        val tv = television ?: return
        val install = tv.installed == null
        val uri = setupApk
        run("جارٍ التحقّق من تطبيق التلفاز…", "تعذّر الحصول على التطبيق. جرّب ملف التطبيق الموقّع.") {
            if (tv.installed == TelevisionApp.PLAY ||
                (install && uri == null && tv.allowsPlay && io { apks.playListingAvailable() })
            ) {
                showPlay(access, tv)
                return@run
            }
            if (tv.installed == TelevisionApp.PLAY_DEBUG) {
                throw SetupFailure("إصدار التلفاز التجريبي من Play يحتاج ملف تحديث من نفس بيئة الاختبار.")
            }
            val apk = if (uri != null) {
                io { apks.open(uri) }
            } else {
                if (tv.installed == TelevisionApp.GITHUB_DEBUG) throw SetupFailure("اختر ملف تحديث للنسخة التجريبية المثبّتة.")
                val latest = io { apks.latest() }
                    ?: throw SetupFailure("لا يوجد إصدار منشور. اختر ملف تطبيق التلفاز الموقّع.")
                if (tv.versionCode?.let { it >= latest.versionCode } == true) {
                    provisionNotice = "أحدث إصدار منشور مثبّت على التلفاز."
                    finishDeployment(access, tv, configure = false, keepNotice = true)
                    return@run
                }
                working = "جارٍ تنزيل تطبيق التلفاز…"
                io { apks.download(latest) }
            }
            val installed = try {
                withTimeoutOrNull(5 * 60_000L) { io { access.installApk(tv, apk) { working = it } } }
                    ?: throw SetupFailure("انتهت مهلة التثبيت. أعد الاتصال للتحقّق من الإصدار.")
            } finally {
                apk.file.delete()
            }
            television = installed
            setupApk = null
            if (install) setupScreen = null
            finishDeployment(access, installed, configure = install)
        }
    }

    private suspend fun showPlay(access: AdbSetup, tv: Television) {
        io { access.openPlay(tv) { working = it } }
        change(Page.PLAY)
    }

    fun confirmPlay() {
        val access = adb ?: return
        val tv = television ?: return
        run("جارٍ التحقّق من الإصدار…", "تعذّر التحقّق من التطبيق على التلفاز.") {
            val found = io { access.currentInstallation(tv) { working = it } }
            if (found.installed != TelevisionApp.PLAY) {
                throw SetupFailure("اختر «تثبيت» على التلفاز ثم أعد التحقّق.")
            }
            if (tv.versionCode?.let { (found.versionCode ?: 0) <= it } == true) {
                throw SetupFailure("لم يتغيّر الإصدار. تحقّق من زر «تحديث» على التلفاز.")
            }
            television = found
            val install = tv.installed == null
            if (install) setupScreen = null
            finishDeployment(access, found, configure = install)
        }
    }

    fun endPlay() {
        val access = adb ?: return
        val tv = television ?: return
        if (tv.installed != TelevisionApp.PLAY) return
        run("جارٍ العودة إلى التطبيق…", "تعذّرت العودة إلى عرض المواقيت.") {
            val found = io { access.currentInstallation(tv) { working = it } }
            if (found.installed != TelevisionApp.PLAY) throw SetupFailure("تعذّر العثور على نسخة Google Play على التلفاز.")
            television = found
            finishDeployment(access, found, configure = false)
        }
    }

    private suspend fun finishDeployment(access: AdbSetup, tv: Television, configure: Boolean, keepNotice: Boolean = false) {
        if (configure) {
            provisionNotice = io { access.provision(tv) { working = it } }
        } else {
            io { access.launch(checkNotNull(tv.installed)) }
            if (!keepNotice) provisionNotice = "الإصدار المثبّت: ${tv.versionCode}"
        }
        releaseAdb()
        setupApk = null
        change(Page.DISABLE_DEBUG)
    }

    fun debugDisabled() {
        val existing = setupScreen
        if (existing != null) open(existing) else beginScan(afterSetup = true)
    }

    fun showUpdate(start: Boolean = false) {
        if (current == null || working != null) return
        if (page != Page.UPDATE) {
            updateInfo = null
            change(Page.UPDATE)
        }
        screenOperation("جارٍ التحقّق من تحديث التطبيق…", "تعذّر التحقّق من تحديث التطبيق على التلفاز.") { link, key ->
            val state = io { readUpdateInfo(link, key) }
            updateInfo = state
            if (start && state.canRequest) {
                val response = io { link.request(key, "POST", "/api/update") }
                if (response.status != 200) throw IOException("update request")
                updateInfo = state.copy(message = JSONObject(response.text).getString("message"))
            }
        }
    }

    private fun uploadUpdateFile(uri: Uri) {
        if (updateInfo?.acceptsUpdateFile != true) return
        screenOperation("جارٍ نقل ملف التحديث…", "تعذّر تحديث التطبيق من الملف. تحقّق من الاتصال والإصدار على التلفاز.") { link, key ->
            val before = io { readUpdateInfo(link, key) }
            val apk = io { apks.open(uri) }
            try {
                if (!before.acceptsUpdateFile || before.edition != apk.app) {
                    throw SetupFailure("اختر ملف تحديث للنسخة المثبّتة على التلفاز.")
                }
                if (apk.versionCode <= before.versionCode) throw SetupFailure("ملف التحديث يجب أن يكون أحدث من الإصدار المثبّت.")
                val response = try {
                    io { link.request(key, "POST", CompanionProtocol.UPDATE_APK, type = CompanionProtocol.APK_TYPE, file = apk.file) }
                } catch (e: IOException) {
                    // The installer can restart the TV app before the reply reaches the phone.
                    val upgraded = withTimeoutOrNull(12_000L) {
                        var latest: ScreenUpdateInfo? = null
                        while (latest == null) {
                            latest = try {
                                io { readUpdateInfo(link, key) }.takeIf { it.edition == before.edition && it.versionCode >= apk.versionCode }
                            } catch (_: IOException) {
                                null
                            }
                            if (latest == null) delay(900)
                        }
                        latest
                    } ?: throw e
                    updateInfo = upgraded.copy(message = "تم تحديث تطبيق التلفاز.")
                    return@screenOperation
                }
                val result = JSONObject(response.text)
                if (response.status != 200) throw SetupFailure(result.optString("error", "تعذّر استلام ملف تحديث التلفاز."))
                updateInfo = before.copy(message = result.getString("message"))
            } finally {
                apk.file.delete()
            }
        }
    }

    private fun readUpdateInfo(link: ScreenConnection, key: String): ScreenUpdateInfo {
        val response = link.request(key, "GET", "/api/state")
        if (response.status != 200) throw IOException("update state")
        val data = JSONObject(response.text)
        val app = data.getJSONObject("app")
        val edition = TelevisionApp.forPackage(app.getString("packageName")) ?: throw IOException("TV edition")
        val update = data.getJSONObject("update")
        return ScreenUpdateInfo(
            edition,
            app.optString("versionName"),
            app.getLong("versionCode"),
            update.optBoolean("canOpenPlay"),
            update.optBoolean("acceptsUpdateFile"),
            update.optString("status"),
        )
    }

    fun beginScan(afterSetup: Boolean = false) {
        pairingAfterSetup = afterSetup
        change(Page.SCAN)
    }

    fun scan(text: String) {
        if (working != null || page != Page.SCAN) return
        val invite = CompanionProtocol.Invitation.parse(text.trim())
        if (invite == null) {
            error = "امسح رمز «ربط هاتف» من تطبيق أوقات الصلاة على التلفاز."
            return
        }
        val endpoint = Endpoint(invite.host, invite.port)
        val existing = screens.firstOrNull { it.pin == invite.pin }
        val key = CompanionProtocol.newSecret()
        val phone = listOf(Build.MANUFACTURER, Build.MODEL).distinct().joinToString(" ").take(45)
        approvalCode = CompanionProtocol.confirmationCode(CompanionProtocol.tokenHash(key))
        change(Page.APPROVAL)
        run("بانتظار الموافقة من التلفاز…", "تعذّر ربط الهاتف. تأكّد من الشبكة واعرض رمزًا جديدًا على التلفاز.") {
            val link = ScreenConnection(endpoint, invite.pin)
            if (existing != null) {
                val alreadyLinked = io { statusOrNull(allowUnapproved = true) { link.status(existing.key) } }
                if (alreadyLinked != null) {
                    rememberScreen(existing.copy(endpoint = endpoint, name = alreadyLinked.name), alreadyLinked)
                    if (guidedSetup && alreadyLinked.configured) finishGuidedSetup()
                    else if (guidedSetup) beginLocation()
                    return@run
                }
            }
            val body = JSONObject().put("key", key).put("name", phone).toString().encodeToByteArray()
            val response = io { link.request(invite.secret, "POST", CompanionProtocol.PAIR, body = body, type = "application/json") }
            if (response.status != 200) {
                throw SetupFailure("تعذّر طلب الربط. اعرض رمزًا جديدًا على التلفاز.")
            }
            val approved = withTimeoutOrNull(3 * 60_000L) {
                var accepted: ScreenStatus? = null
                while (accepted == null) {
                    accepted = io { statusOrNull(allowUnapproved = true) { link.status(key) } }
                    if (accepted == null) delay(900)
                }
                accepted
            } ?: throw SetupFailure("لم تتم الموافقة على الهاتف. اعرض رمزًا جديدًا وحاول ثانية.")
            rememberScreen(SavedScreen(invite.pin, key, endpoint, approved.name), approved)
            if (!approved.configured) beginLocation() else if (guidedSetup) finishGuidedSetup()
        }
    }

    fun open(screen: SavedScreen) {
        current = screen
        status = null
        change(Page.SCREEN)
        refresh()
    }

    fun refresh() {
        val screen = current ?: return
        run("جارٍ الاتصال بالتلفاز…", "تعذّر الاتصال. صِل الهاتف بالشبكة نفسها وتحقّق أن التطبيق مفتوح على التلفاز.") {
            val (found, info) = locate(screen)
            rememberScreen(found, info)
            if (guidedSetup && info.configured) finishGuidedSetup()
        }
    }

    private suspend fun locate(screen: SavedScreen): Pair<SavedScreen, ScreenStatus> {
        val direct = io { statusOrNull { ScreenConnection(screen.endpoint, screen.pin).status(screen.key) } }
        if (direct != null) return screen.copy(name = direct.name) to direct
        val discovered = findService(app, CompanionProtocol.SERVICE_TYPE, name = CompanionProtocol.serviceName(screen.pin))
            ?: throw IOException("screen unavailable")
        val info = io { ScreenConnection(discovered, screen.pin).status(screen.key) }
        return screen.copy(endpoint = discovered, name = info.name) to info
    }

    private fun statusOrNull(allowUnapproved: Boolean = false, block: () -> ScreenStatus): ScreenStatus? = try {
        block()
    } catch (e: AccessRevoked) {
        if (allowUnapproved) null else throw e
    } catch (_: IOException) {
        null
    }

    private suspend fun rememberScreen(screen: SavedScreen, info: ScreenStatus) {
        updateSaved(screens.filterNot { it.pin == screen.pin } + screen)
        current = screen
        status = info
        restartResult = false
        change(if (screen.bootBeforeTest == null) Page.SCREEN else Page.RESTART)
    }

    fun manage() {
        if (status?.configured == false) {
            beginLocation()
        } else {
            openDashboard()
        }
    }

    private fun beginLocation() {
        autoLocationStarted = false
        locationSuggestion = null
        locationName = ""
        change(Page.LOCATION)
    }

    fun claimAutomaticLocation(): Boolean {
        if (page != Page.LOCATION || autoLocationStarted) return false
        autoLocationStarted = true
        return true
    }

    fun claimLocationPermissionRequest(): Boolean {
        if (locationPermissionRequested) return false
        locationPermissionRequested = true
        return true
    }

    fun detectLocation() {
        val screen = current ?: return
        if (page != Page.LOCATION) return
        run("جارٍ تحديد موقع المسجد…", "تعذّر تحديد المعتمدية من موقع الهاتف.") {
            findingLocation = true
            try {
                val fix = readPhoneLocation(app) ?: throw SetupFailure("تعذّر تحديد موقع الهاتف.")
                val (found, info) = locate(screen)
                if (info.configured) {
                    rememberScreen(found, info)
                    return@run
                }
                current = found
                status = info
                val suggestion = io {
                    val link = ScreenConnection(found.endpoint, found.pin)
                    val response = link.request(found.key, "GET", "/api/places")
                    if (response.status != 200) throw IOException("places")
                    mosqueLocation.suggest(fix, prayerPlaces(response.text))
                } ?: throw SetupFailure("تعذّر تحديد المعتمدية من موقع الهاتف.")
                locationSuggestion = suggestion
                locationName = suggestion.proposedName
            } finally {
                findingLocation = false
            }
        }
    }

    fun editLocationName(name: String) {
        if (name.length <= MOSQUE_NAME_MAX) locationName = name
    }

    fun saveLocation(shareLocation: Boolean) {
        val suggestion = locationSuggestion ?: return
        val screen = current ?: return
        val name = locationName.trim()
        val report = if (shareLocation) suggestion.report(name) else null
        val text = JSONObject().put("mosque", JSONObject()
            .put("delegation", suggestion.place.id)
            .put("name", name))
            .toString().encodeToByteArray()
        run("جارٍ حفظ موقع المسجد…", "تعذّر حفظ موقع المسجد. حاول مرة أخرى.") {
            val (found, info) = locate(screen)
            if (info.configured) {
                rememberScreen(found, info)
                if (guidedSetup) finishGuidedSetup()
                return@run
            }
            val savedInfo = io {
                val link = ScreenConnection(found.endpoint, found.pin)
                for (path in listOf("/api/preview", "/api/apply")) {
                    val response = link.request(found.key, "POST", path, body = text)
                    if (response.status != 200 || !JSONObject(response.text).getBoolean("ok")) throw IOException("location save")
                }
                link.status(found.key)
            }
            if (savedInfo.configured && report != null) {
                runCatching { enqueueMosqueLocationReport(app, report) }
            }
            rememberScreen(found.copy(name = savedInfo.name), savedInfo)
            if (savedInfo.configured && guidedSetup) finishGuidedSetup()
        }
    }

    fun manualLocation() {
        if (page != Page.LOCATION) return
        val lookup = operation.takeIf { findingLocation }
        lookup?.cancel()
        viewModelScope.launch {
            lookup?.join()
            if (page == Page.LOCATION) openDashboard()
        }
    }

    private fun openDashboard() {
        val screen = current ?: return
        run("جارٍ فتح الإدارة…", "تعذّر فتح الإدارة. أعد الاتصال بالتلفاز.") {
            val (found, info) = locate(screen)
            current = found
            status = info
            dashboardSection = if (info.configured) "overview" else "mosque"
            dashboard = io {
                DashboardProxy(ScreenConnection(found.endpoint, found.pin), found.key, app.assets)
            }
            change(Page.DASHBOARD)
        }
    }

    fun beginRestartTest() {
        val screen = current ?: return
        val before = status?.boot
        if (before == null) {
            error = "تعذّرت قراءة حالة التشغيل. أعد الاتصال بالتلفاز."
            return
        }
        run("جارٍ حفظ حالة التلفاز…", "تعذّر بدء اختبار التشغيل.") {
            restartResult = false
            val pending = screen.copy(bootBeforeTest = before)
            updateSaved(screens.map { if (it.pin == pending.pin) pending else it })
            current = pending
            change(Page.RESTART)
        }
    }

    fun checkRestart() {
        val pending = current ?: return
        run("جارٍ انتظار ظهور المواقيت تلقائيًا…", "لم يتأكد التشغيل التلقائي. أعِد تشغيل الجهاز وانتظر ظهور التطبيق وحده.") {
            val result = withTimeoutOrNull(180_000L) {
                var ready: Pair<SavedScreen, ScreenStatus>? = null
                while (ready == null) {
                    val candidate = try {
                        locate(pending)
                    } catch (e: AccessRevoked) {
                        throw e
                    } catch (_: IOException) {
                        null
                    }
                    if (candidate?.second?.passedRestart(pending.bootBeforeTest) == true) ready = candidate
                    if (candidate?.second?.let { it.boot != null && pending.bootBeforeTest != it.boot && !it.canStart } == true) {
                        throw SetupFailure("لم يعد التشغيل التلقائي مفعّلًا على التلفاز. جهّز التلفاز ثم أعد الاختبار.")
                    }
                    if (ready == null) delay(1_200)
                }
                ready
            } ?: throw SetupFailure("لم يتأكد التشغيل التلقائي. أعد تشغيل الجهاز وانتظر ظهور التطبيق وحده.")
            val screen = result.first.copy(bootBeforeTest = null)
            updateSaved(screens.map { if (it.pin == screen.pin) screen else it })
            current = screen
            status = result.second
            restartResult = true
        }
    }

    fun forget() {
        val screen = current ?: return
        run("جارٍ إلغاء ربط الهاتف…", "تعذّر إلغاء الربط. افتح التطبيق على التلفاز ثم حاول ثانية.") {
            try {
                val (found, _) = locate(screen)
                val response = io { ScreenConnection(found.endpoint, found.pin).request(found.key, "POST", CompanionProtocol.FORGET) }
                if (response.status !in listOf(200, 403)) throw IOException("forget")
            } catch (_: AccessRevoked) {
                // The TV operator already removed this phone.
            }
            updateSaved(screens.filterNot { it.pin == screen.pin })
            change(Page.SCREENS)
        }
    }

    fun readBackup() = screenOperation("جارٍ إعداد النسخة…", "تعذّر قراءة الإعدادات.") { link, key ->
        val result = io { link.request(key, "GET", "/api/state") }
        if (result.status != 200) throw IOException("backup")
        backup = JSONObject(result.text).getString("settingsFile")
    }

    fun saveBackup(uri: Uri?) {
        val text = backup
        backup = null
        if (uri != null && text != null) {
            run("جارٍ حفظ النسخة…", "تعذّر حفظ النسخة.") {
                io {
                    app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.encodeToByteArray()) }
                        ?: throw IOException("write")
                }
            }
        }
    }

    fun previewRestore(uri: Uri) = screenOperation("جارٍ فحص النسخة…", "تعذّرت قراءة النسخة.") { link, key ->
        val text = io {
            app.contentResolver.openInputStream(uri)?.use { it.readBoundedBytes(2 * 1024 * 1024).decodeToString() }
                ?: throw IOException("read")
        }
        val response = io { link.request(key, "POST", "/api/preview", body = text.encodeToByteArray()) }
        if (response.status != 200) throw IOException("preview")
        val result = JSONObject(response.text)
        val lines = result.getJSONArray("lines")
        restore = RestoreDraft(text, result.getBoolean("ok"), List(lines.length()) { lines.getString(it) })
    }

    fun dismissRestore() { restore = null }

    fun applyRestore() {
        val draft = restore?.takeIf { it.accepted } ?: return
        restore = null
        screenOperation("جارٍ استعادة الإعدادات…", "تعذّرت استعادة الإعدادات.") { link, key ->
            val response = io { link.request(key, "POST", "/api/apply", body = draft.text.encodeToByteArray()) }
            if (response.status != 200 || !JSONObject(response.text).getBoolean("ok")) throw IOException("apply")
            val info = io { link.status(key) }
            current?.let { rememberScreen(it.copy(name = info.name), info) }
        }
    }

    private fun screenOperation(label: String, failed: String, action: suspend (ScreenConnection, String) -> Unit) {
        val screen = current ?: return
        run(label, failed) {
            val (found, info) = locate(screen)
            current = found
            status = info
            action(ScreenConnection(found.endpoint, found.pin), found.key)
        }
    }

    fun back() {
        if (working != null) {
            if (page !in listOf(Page.PREPARE_APK, Page.SETUP_NETWORK, Page.AUTHORIZE, Page.APPROVAL, Page.RESTART) &&
                !(page == Page.LOCATION && findingLocation)
            ) return
            operation?.cancel()
            // The operation clears its progress and closes its socket once cancellation reaches it.
        }
        when (page) {
            Page.DASHBOARD -> {
                dashboard?.close()
                dashboard = null
                change(Page.SCREEN)
                refresh()
            }
            Page.AUTHORIZE -> change(Page.CONNECT)
            Page.APPROVAL -> change(Page.SCAN)
            Page.LOCATION -> change(Page.SCREEN)
            Page.UPDATE -> change(Page.SCREEN)
            Page.PLAY -> change(Page.APPLY)
            Page.APPLY, Page.INSTALL_TV -> {
                change(Page.CONNECT)
                viewModelScope.launch { releaseAdb() }
            }
            Page.JOIN_HOTSPOT -> {
                stopHotspot()
                change(Page.SETUP_NETWORK)
            }
            Page.SCAN -> change(if (pairingAfterSetup) Page.DISABLE_DEBUG else Page.SCREENS)
            Page.RESTART -> leaveRestartTest()
            Page.CONNECT -> change(when {
                hotspot != null -> Page.JOIN_HOTSPOT
                guidedSetup -> Page.SETUP_NETWORK
                setupScreen != null -> Page.SCREEN
                else -> Page.SCREENS
            })
            Page.FINISH_SETUP -> change(Page.SCREENS)
            else -> {
                stopHotspot()
                guidedSetup = false
                preparedApk = null
                change(Page.SCREENS)
            }
        }
    }

    private fun leaveRestartTest() {
        val checking = operation
        viewModelScope.launch {
            checking?.join()
            val screen = current
            if (screen?.bootBeforeTest == null) {
                change(if (screen == null) Page.SCREENS else Page.SCREEN)
                return@launch
            }
            run("جارٍ حفظ حالة التلفاز…", "تعذّر إلغاء اختبار التشغيل.") {
                val cleared = screen.copy(bootBeforeTest = null)
                updateSaved(screens.map { if (it.pin == cleared.pin) cleared else it })
                current = cleared
                restartResult = false
                change(Page.SCREEN)
            }
        }
    }

    private fun change(target: Page) {
        error = null
        page = target
    }

    private suspend fun updateSaved(items: List<SavedScreen>) {
        val ordered = items.sortedBy { it.name }
        if (screens != ordered) io { saved.save(ordered) }
        screens = ordered
    }

    private fun run(label: String, failed: String, action: suspend () -> Unit) {
        if (working != null) return
        error = null
        working = label
        operation = viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SetupFailure) {
                if (BuildConfig.DEBUG && e.cause != null) android.util.Log.w("MosqueAdmin", label, e.cause)
                error = e.visible
            } catch (_: AccessRevoked) {
                error = "أُلغي ربط هذا الهاتف. اربطه مجددًا من إعدادات التلفاز."
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) android.util.Log.w("MosqueAdmin", label, e)
                error = failed
            } finally {
                working = null
            }
        }
    }

    private suspend fun releaseAdb() {
        val access = adb
        adb = null
        if (access != null) kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { access.close() }
    }

    override fun onCleared() {
        stopHotspot()
        dashboard?.close()
        adb?.let { access -> Thread(access::close, "close-mosque-setup").start() }
    }

    private suspend fun <T> io(action: () -> T): T = runInterruptible(Dispatchers.IO, action)
}

internal data class RestoreDraft(val text: String, val accepted: Boolean, val lines: List<String>)
internal data class ScreenUpdateInfo(
    val edition: TelevisionApp,
    val versionName: String,
    val versionCode: Long,
    val canOpenPlay: Boolean,
    val acceptsUpdateFile: Boolean,
    val message: String,
) {
    val canRequest: Boolean get() = edition.github || canOpenPlay
}
internal enum class DebugMode { FIRE_OR_NETWORK, WIRELESS }

private fun String.latinDigits(): String = map { char -> char.digitToIntOrNull()?.digitToChar() ?: char }.joinToString("")
