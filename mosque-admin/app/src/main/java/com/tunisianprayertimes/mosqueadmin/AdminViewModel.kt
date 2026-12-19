package com.tunisianprayertimes.mosqueadmin

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.provider.Settings
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tunisianprayertimes.SectorList
import com.tunisianprayertimes.tv.remote.CompanionProtocol
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

internal enum class Page {
    SCREENS,
    // Installing a TV: the network, finding the TV, its one-time unlock, then the automatic part.
    NETWORK, ROUTER, HOTSPOT, FOUND, UNLOCK, ALLOW, CODE, MANUAL, INSTALL, FINAL, DONE,
    // A TV already set up, reached over its setup connection to repair or update it.
    APPLY, PLAY, DISABLE_DEBUG,
    // Admins.
    SCAN, APPROVAL, ADMINS, INVITE,
    // A mosque and its TVs; a new TV that joins a known mosque.
    MOSQUE, JOIN_MOSQUE,
    // A linked TV.
    SCREEN, UPDATE, LOCATION, DASHBOARD, RESTART,
}

internal enum class SetupNetwork { ROUTER, HOTSPOT }

/** The network the phone makes for the TV where there is no router. */
internal enum class HostState { IDLE, STARTING, RUNNING, SETTINGS_HOTSPOT, PERMISSION, WIFI_OFF, LOCATION_OFF, FAILED }
internal enum class MenuLanguage { ARABIC, FRENCH, ENGLISH }

/** The automatic steps after the TV allows the phone, in the order the phone does them. */
internal enum class SetupItem { DOWNLOAD, INSTALL, AUTOSTART, AWAKE, LINK, CLOSE }
internal enum class ItemState { WAITING, RUNNING, DONE, FAILED }

internal data class Admin(val id: String, val name: String, val via: String, val addedBy: String?, val since: Long?, val you: Boolean)
/** [hosted]: the code also carries the network this phone made, so the new admin's phone joins it with the same scan. */
internal data class AdminInvite(val code: String, val expiresAt: Long, val network: String?, val hosted: Boolean = false)

internal class AdminViewModel(private val app: Application) : AndroidViewModel(app) {
    private val saved = SavedScreens(app)
    private val apks = TvApks(app)
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val choices = app.getSharedPreferences("setup-choices", Context.MODE_PRIVATE)
    private var adb: AdbSetup? = null
    private var setupScreen: SavedScreen? = null
    private var operation: Job? = null
    private var download: Deferred<PreparedTvApk?>? = null
    private var preparedApk: PreparedTvApk? = null
    private var finder: Job? = null
    private var linkWatch: Job? = null
    private var joined: JoinedWifi? = null
    private var boundNetwork: Network? = null
    private val ownNetwork = OwnNetwork(app)
    private var hostJob: Job? = null
    private var unlockSince = 0L
    private var autoLocationStarted = false
    private var locationPermissionRequested = false
    internal var pairingAfterSetup = false
        private set
    private val mosqueLocation by lazy {
        fun asset(name: String) = app.assets.open(name).bufferedReader().use { it.readText() }
        MosqueLocation(
            asset("tunisia-coverage.json"), asset("nearby-mosques.json"), asset("prayer-location-centres.json"),
            runCatching { SectorList.parse(asset("sectors.json")) }.getOrDefault(SectorList.EMPTY),
        )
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
    var locationApplied by mutableStateOf(false)
        private set

    // The install wizard.
    var network by mutableStateOf<SetupNetwork?>(null)
        private set
    var phoneLink by mutableStateOf(PhoneLink(null, null, null))
        private set
    var tvs by mutableStateOf(emptyList<FoundTv>())
        private set
    var target by mutableStateOf<FoundTv?>(null)
        private set
    var manualPairing by mutableStateOf<Endpoint?>(null)
        private set
    var menus by mutableStateOf(TvMenus.ANDROID_TV)
        private set
    var menuLanguage by mutableStateOf(
        MenuLanguage.entries.firstOrNull { it.name == choices.getString("menuLanguage", null) } ?: MenuLanguage.FRENCH,
    )
        private set
    var unlockSlow by mutableStateOf(false)
        private set
    var hostState by mutableStateOf(HostState.IDLE)
        private set
    /** The name and password of the network the phone made, to show for the TV. */
    var hosted by mutableStateOf<WifiCode?>(null)
        private set
    /** False when Android chose them (its local-only hotspot): they change at the next visit. */
    var hostedFixed by mutableStateOf(false)
        private set
    val items = mutableStateMapOf<SetupItem, ItemState>()
    var setupFinished by mutableStateOf(false)
        private set
    private var finalPending = false

    // Admins.
    var admins by mutableStateOf(emptyList<Admin>())
        private set
    var invite by mutableStateOf<AdminInvite?>(null)
        private set
    var joinedNetwork by mutableStateOf<String?>(null)
        private set
    var justJoined by mutableStateOf(false)
        private set

    init {
        run("جارٍ تحميل التلفازات…", "تعذّرت قراءة التلفازات المحفوظة.") { screens = io { saved.load() } }
    }

    // ---------------------------------------------------------------- Install wizard

    /** A new TV, or [screen] to repair its automatic start or update it over the setup connection. */
    fun beginSetup(screen: SavedScreen? = null, intoMosque: String? = null) {
        if (working != null) return
        guidedSetup = screen == null
        setupScreen = screen
        setupMosque = intoMosque
        preparedApk = null
        television = null
        setupApk = null
        provisionNotice = null
        target = null
        manualPairing = null
        finalPending = false
        setupFinished = false
        items.clear()
        if (guidedSetup) {
            current = null
            status = null
            startDownload()
            // A TV for a known mosque goes on the network its other TVs use: no question to ask.
            val mosqueTvs = mosques.firstOrNull { it.key == intoMosque }?.screens.orEmpty()
            mosqueNetworkCode = mosqueTvs.firstNotNullOfOrNull { it.network }
            network = if (readPhoneLink(app).wifi != null) SetupNetwork.ROUTER else null
            when {
                mosqueTvs.isEmpty() -> change(Page.NETWORK)
                mosqueNetworkCode != null -> chooseNetwork(SetupNetwork.HOTSPOT)
                else -> chooseNetwork(SetupNetwork.ROUTER)
            }
        } else {
            val known = checkNotNull(screen)
            network = null
            mosqueNetworkCode = null
            target = FoundTv(known.endpoint.host, name = known.name)
            startUnlock()
        }
        watchSetup()
    }

    private fun startDownload() {
        if (download?.isActive == true) return
        download = viewModelScope.async(Dispatchers.IO) {
            try {
                runInterruptible { apks.prepareForInstall {} }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }

    /** The phone's network and the TVs on it, while the wizard needs them. */
    private fun watchSetup() {
        if (linkWatch?.isActive != true) linkWatch = viewModelScope.launch {
            while (isActive) {
                phoneLink = io { readPhoneLink(app) }
                if (page == Page.UNLOCK && !unlockSlow && SystemClock.elapsedRealtime() - unlockSince > 45_000) unlockSlow = true
                if (page == Page.HOTSPOT) {
                    // Wi-Fi or location turned on from the phone's panel: try again without a tap.
                    if (hostState == HostState.WIFI_OFF || hostState == HostState.LOCATION_OFF || hostState == HostState.IDLE) startHosting()
                    // A TV that announces nothing: Android still says a device joined the phone's network.
                    if (hostState == HostState.RUNNING && tvs.isEmpty() && working == null && ownNetwork.joinedDevices() > 0) {
                        target = null
                        startUnlock()
                    }
                }
                delay(1_500)
            }
        }
        if (finder?.isActive != true) finder = viewModelScope.launch {
            watchTvs(app, knock = true).collect(::onTvs)
        }
    }

    private fun stopWatching() {
        finder?.cancel()
        finder = null
        linkWatch?.cancel()
        linkWatch = null
        tvs = emptyList()
    }

    private fun onTvs(everything: List<FoundTv>) {
        // Only the network the person chose: without a router, the phone's other Wi‑Fi (a home's, a neighbour's)
        // holds no mosque TV.
        val found = everything.filter { onChosenNetwork(it.host) }
        tvs = found
        target = target?.let { chosen -> found.firstOrNull { it.host == chosen.host }?.let { it.copy(name = it.name ?: chosen.name) } ?: chosen }
        if (working != null) return
        when (page) {
            Page.ROUTER -> if (phoneLink.wifi != null && found.isNotEmpty()) change(Page.FOUND)
            Page.HOTSPOT -> if ((phoneLink.hotspot != null || phoneLink.own != null || hostState == HostState.RUNNING) && found.isNotEmpty()) {
                change(Page.FOUND)
            }
            Page.UNLOCK -> {
                val chosen = target
                val ready = if (chosen != null) found.firstOrNull { it.host == chosen.host && (it.debugOpen || it.pairing != null) }
                    else found.filter { it.debugOpen || it.pairing != null }.singleOrNull()
                if (ready != null) proceedWith(ready)
                else if (chosen == null && found.count { it.debugOpen || it.pairing != null } > 1) change(Page.FOUND)
            }
            else -> Unit
        }
    }

    private fun onChosenNetwork(host: String): Boolean {
        val link = phoneLink
        return when (network) {
            SetupNetwork.ROUTER -> link.wifi?.contains(host) == true
            SetupNetwork.HOTSPOT -> link.hotspot?.contains(host) == true || link.own?.contains(host) == true
            null -> true
        }
    }

    fun chooseNetwork(choice: SetupNetwork) {
        network = choice
        change(if (choice == SetupNetwork.ROUTER) Page.ROUTER else Page.HOTSPOT)
        if (choice == SetupNetwork.HOTSPOT) startHosting()
    }

    /**
     * No router: a hotspot already on in the phone's settings is used as it is. Otherwise the phone makes the TV's
     * network by itself, with the same name and password at every visit ([OwnNetwork]).
     */
    fun startHosting() {
        if (hostJob?.isActive == true || hostState == HostState.RUNNING && ownNetwork.running != null) return
        hostJob = viewModelScope.launch {
            val link = io { readPhoneLink(app) }
            if (link.hotspot != null && ownNetwork.running == null) {
                hostState = HostState.SETTINGS_HOTSPOT
                return@launch
            }
            hostState = HostState.STARTING
            hostState = try {
                ownNetwork.start(setupScreen?.network ?: mosqueNetworkCode ?: mosqueNetwork()) {
                    viewModelScope.launch {
                        hosted = null
                        hostState = HostState.IDLE
                    }
                }
                hosted = ownNetwork.running
                hostedFixed = ownNetwork.fixed
                HostState.RUNNING
            } catch (e: OwnNetwork.Failure) {
                when (e.problem) {
                    OwnNetwork.Problem.PERMISSION -> HostState.PERMISSION
                    OwnNetwork.Problem.WIFI_OFF -> HostState.WIFI_OFF
                    OwnNetwork.Problem.LOCATION_OFF -> HostState.LOCATION_OFF
                    OwnNetwork.Problem.FAILED -> HostState.FAILED
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A phone that refuses in a way Android does not document: the page offers the settings hotspot.
                if (BuildConfig.DEBUG) android.util.Log.w("MosqueAdmin", "own network", e)
                HostState.FAILED
            }
        }
    }

    fun retryHosting() {
        if (page != Page.HOTSPOT) return
        hostState = HostState.IDLE
        startHosting()
    }

    /** This phone's own network name and password, made once and kept: every TV it sets up without a router knows them. */
    private fun mosqueNetwork(): WifiCode {
        val name = choices.getString("networkName", null)
        val password = choices.getString("networkPassword", null)
        if (name != null && password != null) return WifiCode(name, password)
        return newMosqueNetwork().also {
            choices.edit().putString("networkName", it.ssid).putString("networkPassword", it.password).apply()
        }
    }

    /** The person says the TV is on the network although nothing announced it: go to the unlock pictures. */
    fun tvIsConnected() {
        if (page in listOf(Page.ROUTER, Page.HOTSPOT, Page.FOUND)) {
            target = null
            startUnlock()
        }
    }

    fun chooseTv(tv: FoundTv) {
        if (working != null) return
        target = tv
        tv.menus?.let { menus = it }
        if (tv.debugOpen || tv.pairing != null) proceedWith(tv) else startUnlock()
    }

    private fun startUnlock() {
        target?.menus?.let { menus = it }
        unlockSince = SystemClock.elapsedRealtime()
        unlockSlow = false
        change(Page.UNLOCK)
    }

    fun chooseMenus(value: TvMenus) {
        menus = value
        if (value == TvMenus.FIRE_OS && menuLanguage == MenuLanguage.ARABIC) chooseLanguage(MenuLanguage.FRENCH)
    }

    fun chooseLanguage(value: MenuLanguage) {
        menuLanguage = value
        choices.edit().putString("menuLanguage", value.name).apply()
    }

    private fun proceedWith(tv: FoundTv) {
        target = tv
        when {
            tv.debugOpen -> connectDebug(tv)
            tv.pairing != null -> change(Page.CODE)
        }
    }

    fun showManual() {
        if (working == null) change(Page.MANUAL)
    }

    /** The last resort: the address read from the TV's network settings, with the pairing port if it shows one. */
    fun useManualAddress(text: String) {
        val cleaned = text.trim().latinDigits()
        val pairing = Endpoint.parse(cleaned)
        val host = pairing?.host ?: cleaned
        if (!CompanionProtocol.isPrivateIpv4(host)) {
            error = "اكتب العنوان كما يظهر في إعدادات الشبكة على التلفاز، مثل 192.168.1.20."
            return
        }
        manualPairing = pairing
        val tv = FoundTv(host, pairing = pairing)
        target = tv
        if (pairing != null) {
            change(Page.CODE)
            return
        }
        run("جارٍ البحث عن التلفاز…", "تعذّر الوصول إلى هذا العنوان. تحقّق منه ومن أن التلفاز على الشبكة نفسها.") {
            val subnet = readPhoneLink(app).subnets.firstOrNull { it.contains(host) }
                ?: throw SetupFailure("هذا العنوان ليس على شبكة هاتفك. صِل الهاتف بالشبكة التي يتصل بها التلفاز.")
            val open = io { portOpen(subnet, host, ADB_PORT, 1_500) }
            if (open) {
                target = tv.copy(debugOpen = true)
                fingerprint = ""
                change(Page.ALLOW)
                working = "بانتظار موافقة التلفاز…"
                connectOverDebug(tv)
            } else startUnlock()
        }
    }

    private fun connectDebug(tv: FoundTv) {
        if (working != null) return
        target = tv
        fingerprint = ""
        change(Page.ALLOW)
        run("بانتظار موافقة التلفاز…", "لم يوافق التلفاز على الاتصال. اضغط «إعادة المحاولة»، ثم اختر «سماح» على التلفاز.") {
            connectOverDebug(tv)
        }
    }

    private suspend fun connectOverDebug(tv: FoundTv) {
        val access = newAdb(tv.host)
        fingerprint = access.fingerprint
        val found = withTimeoutOrNull(90_000) { io { access.connect(Endpoint(tv.host, ADB_PORT)) } }
            ?: throw SetupFailure("انتهت مدة الانتظار. اضغط «إعادة المحاولة»، ثم اختر «سماح» على التلفاز.")
        connected(access, found)
    }

    fun retryAllow() {
        target?.let { if (it.debugOpen) connectDebug(it) else startUnlock() }
    }

    fun pairWithCode(code: String) {
        if (working != null) return
        val tv = target ?: return
        val pairing = tv.pairing ?: manualPairing ?: run {
            startUnlock()
            return
        }
        val digits = code.trim().latinDigits()
        if (!digits.matches(Regex("[0-9]{6}"))) {
            error = "اكتب الأرقام الستة كما تظهر على التلفاز."
            return
        }
        run("جارٍ الاتصال بالتلفاز…", "تعذّر الاتصال. اطلب رقمًا جديدًا من التلفاز ثم اكتبه هنا.") {
            val access = newAdb(pairing.host)
            io { access.pair(pairing, digits) }
            val endpoint = findService(app, "_adb-tls-connect._tcp.", host = pairing.host, timeoutMillis = 8_000)
                ?: throw SetupFailure("تم الإقران، لكن التلفاز لم يظهر بعد. اترك صفحة «Wireless debugging» مفتوحة، ثم اطلب رقمًا جديدًا.")
            val found = withTimeoutOrNull(75_000) { io { access.connect(endpoint) } }
                ?: throw SetupFailure("انتهت مدة الانتظار. اطلب رقمًا جديدًا من التلفاز.")
            connected(access, found)
        }
    }

    private suspend fun newAdb(host: String): AdbSetup {
        releaseAdb()
        bindTo(networkFor(app, host))
        return io { AdbSetup() }.also { adb = it }
    }

    private suspend fun connected(access: AdbSetup, tv: Television) {
        television = tv
        // The TV is found: no more knocking on the network while the phone works.
        finder?.cancel()
        finder = null
        if (guidedSetup) {
            change(Page.INSTALL)
            runInstall(access, tv)
        } else {
            change(Page.APPLY)
        }
    }

    // ---------------------------------------------------------------- The automatic part

    private suspend fun <T> item(vararg steps: SetupItem, action: suspend () -> T): T {
        steps.forEach { items[it] = ItemState.RUNNING }
        return try {
            action().also { steps.forEach { items[it] = ItemState.DONE } }
        } catch (e: Throwable) {
            steps.forEach { items[it] = if (e is CancellationException) ItemState.WAITING else ItemState.FAILED }
            throw e
        }
    }

    fun retryInstall() {
        val access = adb ?: return startUnlock()
        val tv = television ?: return
        if (page != Page.INSTALL || working != null) return
        items.entries.filter { it.value == ItemState.FAILED }.forEach { items[it.key] = ItemState.WAITING }
        run("جارٍ تجهيز التلفاز…", "تعذّر تجهيز التلفاز. تحقّق من الاتصال ثم أعد المحاولة.") { runInstall(access, tv) }
    }

    private suspend fun runInstall(access: AdbSetup, initial: Television) {
        val prepared = item(SetupItem.DOWNLOAD) {
            preparedApk ?: run {
                startDownload()
                working = "جارٍ تنزيل تطبيق المواقيت…"
                download?.await() ?: throw SetupFailure("تعذّر تنزيل تطبيق المواقيت. صِل الهاتف بالإنترنت لحظة ثم أعد المحاولة، أو اختر ملف التطبيق.")
            }.also { preparedApk = it }
        }
        var tv = io { access.currentInstallation(initial) { working = it } }
        tv = item(SetupItem.INSTALL) {
            val apk = prepared.apk
            val needed = tv.installed == null || (tv.installed == apk.app && (tv.versionCode ?: 0L) < apk.versionCode)
            if (!needed) tv
            else {
                if (!apk.file.isFile) throw SetupFailure("ملف التطبيق لم يعد موجودًا. أعد المحاولة ليُنزَّل من جديد.")
                withTimeoutOrNull(5 * 60_000L) { io { access.installApk(tv, apk) { working = it } } }
                    ?: throw SetupFailure("استغرق التثبيت وقتًا طويلًا. أعد المحاولة.")
            }
        }
        television = tv
        item(SetupItem.AUTOSTART, SetupItem.AWAKE) { provisionNotice = io { access.provision(tv) { working = it } } }
        val info = item(SetupItem.LINK) { linkThisPhone(access, checkNotNull(tv.installed)) }
        finalPending = true
        if (info.configured) startFinal() else afterLink()
    }

    /** Links this phone over the setup connection and saves the TV, without a second approval on the TV. */
    private suspend fun linkThisPhone(access: AdbSetup, target: TelevisionApp): ScreenStatus {
        working = "جارٍ ربط هذا الهاتف بالتلفاز…"
        val key = CompanionProtocol.newSecret()
        when (io { access.linkPhone(target, CompanionProtocol.tokenHash(key), phoneName(), deviceId()) }) {
            LinkResult.LINKED -> Unit
            LinkResult.BANNED -> throw SetupFailure("منع مسؤولُ المسجد هذا الهاتف من التحكم في التلفاز.")
            LinkResult.FAILED -> throw SetupFailure("تعذّر ربط الهاتف بالتلفاز. أعد المحاولة.")
        }
        val (endpoint, pin) = withTimeoutOrNull(25_000) {
            var ready = io { access.companionEndpoint(target) }
            while (ready == null) {
                delay(500)
                ready = io { access.companionEndpoint(target) }
            }
            ready
        } ?: throw SetupFailure("لم يفتح تطبيق المواقيت على التلفاز. افتحه بجهاز التحكم، ثم أعد المحاولة.")
        val info = withTimeoutOrNull(20_000) {
            var answer: ScreenStatus? = null
            while (answer == null) {
                answer = io { statusOrNull { connection(endpoint, pin).status(key) } }
                if (answer == null) delay(700)
            }
            answer
        } ?: throw SetupFailure("الهاتف لا يصل إلى تطبيق المواقيت على التلفاز. تحقّق من الشبكة ثم أعد المحاولة.")
        val screen = SavedScreen(pin, key, endpoint, info.name, network = hostedNetworkFor(endpoint.host))
        updateSaved(screens.filterNot { it.pin == pin } + screen)
        current = screen
        status = info
        return info
    }

    /** The phone's own fixed network, when the TV at [host] is on it: kept with the TV for the next visits. */
    private suspend fun hostedNetworkFor(host: String): WifiCode? =
        ownNetwork.running?.takeIf { ownNetwork.fixed && io { readPhoneLink(app) }.own?.contains(host) == true }

    /** Called from inside the operation that set the location or linked the phone: runs once that one has ended. */
    private fun startFinal() {
        if (!finalPending) return
        items.remove(SetupItem.CLOSE)
        change(Page.FINAL)
        val previous = operation
        viewModelScope.launch {
            previous?.join()
            if (page == Page.FINAL) runFinal()
        }
    }

    fun retryFinal() {
        if (page != Page.FINAL || working != null) return
        items.entries.filter { it.value == ItemState.FAILED }.forEach { items[it.key] = ItemState.WAITING }
        runFinal()
    }

    /** The last step: the TV app closes developer options, which the setup opened. */
    private fun runFinal() {
        val screen = current ?: return
        run("جارٍ إنهاء الإعداد…", "تعذّر إنهاء الإعداد. أعد المحاولة.") {
            item(SetupItem.CLOSE) {
                val (found, _) = locate(screen)
                val response = io { connection(found).request(found.key, "POST", CompanionProtocol.CLOSE_DEBUGGING) }
                val closed = response.status == 200 && JSONObject(response.text).optBoolean("closed")
                if (!closed) {
                    finalPending = false
                    change(Page.DISABLE_DEBUG)
                    return@item
                }
            }
            if (page == Page.FINAL) finishSetup()
        }
    }

    /** Ends the wizard once developer options are closed. */
    private fun finishSetup() {
        finalPending = false
        setupFinished = true
        guidedSetup = false
        stopWatching()
        viewModelScope.launch { releaseAdb() }
        bindTo(null)
        change(Page.DONE)
    }

    fun leaveDone() {
        val screen = current
        if (screen == null) change(Page.SCREENS) else openMosque(screen.mosqueKey)
    }

    // ---------------------------------------------------------------- A TV reached over its setup connection

    fun selectApk(uri: Uri) {
        if (working != null) return
        if (page == Page.INSTALL) {
            val access = adb
            val tv = television
            run("جارٍ فحص ملف التطبيق…", "تعذّر قراءة ملف التطبيق.") {
                preparedApk = io { apks.importForInstall(uri) }
                items.entries.filter { it.value == ItemState.FAILED }.forEach { items[it.key] = ItemState.WAITING }
                if (access != null && tv != null) runInstall(access, tv)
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
                io { access.openPlay(tv) { working = it } }
                change(Page.PLAY)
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
            finishDeployment(access, installed, configure = install)
        }
    }

    fun confirmPlay() {
        val access = adb ?: return
        val tv = television ?: return
        run("جارٍ التحقّق من الإصدار…", "تعذّر التحقّق من التطبيق على التلفاز.") {
            val found = io { access.currentInstallation(tv) { working = it } }
            if (found.installed != TelevisionApp.PLAY) throw SetupFailure("اختر «تثبيت» على التلفاز ثم أعد التحقّق.")
            if (tv.versionCode?.let { (found.versionCode ?: 0) <= it } == true) {
                throw SetupFailure("لم يتغيّر الإصدار. تحقّق من زر «تحديث» على التلفاز.")
            }
            television = found
            finishDeployment(access, found, configure = tv.installed == null)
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
        val closed = turnOffDebugging(access)
        releaseAdb()
        setupApk = null
        stopWatching()
        if (!closed) {
            change(Page.DISABLE_DEBUG)
            return
        }
        val screen = setupScreen
        if (screen != null) open(screen) else change(Page.SCREENS)
    }

    private suspend fun turnOffDebugging(access: AdbSetup): Boolean {
        working = "جارٍ إغلاق «خيارات المطوّر»…"
        try {
            withTimeoutOrNull(5_000) { io { access.requestDebuggingShutdown() } }
        } catch (_: IOException) {
            // Turning debugging off can close the shell before it returns its result.
        }
        return withTimeoutOrNull(4_000) {
            while (!io { access.debuggingPortClosed() }) delay(250)
            true
        } == true
    }

    /** After the person turned developer options off by hand. */
    fun debugDisabled() {
        if (setupFinished || current != null && guidedSetup) {
            finishSetup()
            return
        }
        val existing = setupScreen ?: current
        if (existing != null) open(existing) else change(Page.SCREENS)
    }

    // ---------------------------------------------------------------- Updates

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
                val response = try {
                    io { link.request(key, "POST", CompanionProtocol.UPDATE_APK, type = CompanionProtocol.APK_TYPE, file = apk.file) }
                } catch (e: IOException) {
                    // The installer can restart the TV app before the reply reaches the phone.
                    val upgraded = withTimeoutOrNull(12_000L) {
                        var latest: ScreenUpdateInfo? = null
                        while (latest == null) {
                            latest = try {
                                io { readUpdateInfo(link, key) }.takeIf { it.edition == before.edition && it.versionCode == apk.versionCode }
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

    // ---------------------------------------------------------------- Joining as an admin

    fun beginScan(afterSetup: Boolean = false) {
        pairingAfterSetup = afterSetup
        justJoined = false
        change(Page.SCAN)
    }

    /**
     * A code from another admin's phone, from the TV's screen, or a phone hotspot's Wi-Fi code. An admin's phone that
     * made the TV's network shows both in one code: the network on the first line, the invitation on the second.
     */
    fun scan(text: String) {
        if (working != null || page != Page.SCAN) return
        val lines = text.trim().lines().map(String::trim).filter(String::isNotEmpty)
        val wifi = lines.firstNotNullOfOrNull(WifiCode::parse)
        // A mosque's code carries an invitation for each of its TVs.
        val invites = lines.mapNotNull(CompanionProtocol.Invitation::parse)
        val invite = invites.firstOrNull()
        if (wifi != null && invite == null) {
            if (joinedNetwork != wifi.ssid) run("جارٍ الاتصال بشبكة «${wifi.ssid}»…", "تعذّر الاتصال بالشبكة. اقترب من الهاتف الآخر وحاول مجددًا.") {
                joinNetwork(wifi)
            }
            return
        }
        if (invite == null) {
            error = "هذا الرمز ليس رمز «تلفاز المسجد». امسح الرمز الظاهر في هاتف المسؤول أو على التلفاز."
            return
        }
        val phone = phoneName()
        approvalCode = ""
        run("جارٍ ربط الهاتف بالتلفاز…", "تعذّر الوصول إلى التلفاز. صِل هاتفك بالشبكة نفسها التي يتصل بها التلفاز، ثم امسح الرمز من جديد.") {
            if (wifi != null && joinedNetwork != wifi.ssid) {
                working = "جارٍ الاتصال بشبكة «${wifi.ssid}»…"
                joinNetwork(wifi)
                working = "جارٍ ربط الهاتف بالتلفاز…"
            }
            invites.forEachIndexed { index, each ->
                if (invites.size > 1) working = "جارٍ ربط الهاتف بتلفازات المسجد (${index + 1} من ${invites.size})…"
                linkInvited(each, wifi, phone)
            }
            if (invites.size > 1) current?.let { screen -> afterThis { openMosque(screen.mosqueKey) } }
        }
    }

    /** Links this phone to the TV of [invite]; a TV that asks for approval shows the approval page. */
    private suspend fun linkInvited(invite: CompanionProtocol.Invitation, wifi: WifiCode?, phone: String) {
        val endpoint = Endpoint(invite.host, invite.port)
        val existing = screens.firstOrNull { it.pin == invite.pin }
        val key = CompanionProtocol.newSecret()
        val link = ScreenConnection(endpoint, invite.pin, joined?.network ?: networkFor(app, endpoint.host))
        if (existing != null) {
            val alreadyLinked = io { statusOrNull(allowUnapproved = true) { link.status(existing.key) } }
            if (alreadyLinked != null) {
                justJoined = true
                rememberScreen(existing.copy(endpoint = endpoint, name = alreadyLinked.name, network = wifi ?: existing.network), alreadyLinked)
                if (!alreadyLinked.configured) beginLocation()
                return
            }
        }
        val body = JSONObject().put("key", key).put("name", phone).put("device", deviceId()).toString().encodeToByteArray()
        val response = try {
            io { link.request(invite.secret, "POST", CompanionProtocol.PAIR, body = body, type = "application/json") }
        } catch (e: IOException) {
            // The phone may already be approved if the TV saved it before the reply was lost.
            if (io { statusOrNull(allowUnapproved = true) { link.status(key) } } == null) throw e
            null
        }
        if (response != null && response.status != 200) {
            val answer = runCatching { JSONObject(response.text) }.getOrNull()
            val reason = answer?.optString("error")?.takeIf { it.isNotBlank() }
            throw SetupFailure(
                when {
                    response.status == 403 && answer?.optBoolean("banned") == true ->
                        reason ?: "منع مسؤولُ المسجد هذا الهاتف من التحكم في التلفاز."
                    response.status == 409 && reason != null -> reason
                    else -> "انتهت صلاحية الرمز. اطلب رمزًا جديدًا."
                },
            )
        }
        if (response != null && JSONObject(response.text).optBoolean("waiting", true)) {
            approvalCode = CompanionProtocol.confirmationCode(CompanionProtocol.tokenHash(key))
            change(Page.APPROVAL)
            working = "بانتظار الموافقة من التلفاز…"
        }
        saveApprovedPhone(endpoint, invite.pin, key, wifi)
    }

    /** Joins the network another admin's phone shows, and keeps the app on it. */
    private suspend fun joinNetwork(code: WifiCode) {
        joined?.close()
        joined = null
        val wifi = joinWifi(app, code) {
            viewModelScope.launch {
                if (joinedNetwork == code.ssid) {
                    joinedNetwork = null
                    bindTo(null)
                }
            }
        } ?: throw SetupFailure("لم يتصل الهاتف بشبكة «${code.ssid}». اقترب من الهاتف الآخر وحاول مجددًا.")
        joined = wifi
        joinedNetwork = code.ssid
        wifi.network?.let { bindTo(it) }
    }

    private fun phoneName(): String = listOf(Build.MANUFACTURER, Build.MODEL).distinct().joinToString(" ").take(45)

    /** What a TV's ban list keeps: the same after a reinstall of this app, new after a factory reset. Only a hash. */
    @SuppressLint("HardwareIds")
    private fun deviceId(): String =
        CompanionProtocol.deviceId(Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID).orEmpty())

    private suspend fun saveApprovedPhone(endpoint: Endpoint, pin: String, key: String, network: WifiCode? = null) {
        val link = ScreenConnection(endpoint, pin, joined?.network ?: networkFor(app, endpoint.host))
        val approved = withTimeoutOrNull(3 * 60_000L) {
            var accepted: ScreenStatus? = null
            while (accepted == null) {
                accepted = io { statusOrNull(allowUnapproved = true) { link.status(key) } }
                if (accepted == null) delay(900)
            }
            accepted
        } ?: throw SetupFailure("لم تتم الموافقة على الهاتف. اطلب رمزًا جديدًا وحاول مجددًا.")
        justJoined = true
        // The network the inviting phone made: this phone makes the same one when it comes alone.
        rememberScreen(SavedScreen(pin, key, endpoint, approved.name, network = network), approved)
        if (!approved.configured) beginLocation()
    }

    // ---------------------------------------------------------------- A linked TV

    fun open(screen: SavedScreen) {
        current = screen
        status = null
        change(Page.SCREEN)
        refresh(identify = true)
    }

    /** With [identify], the TV shows its name for a few seconds: the admin sees which screen this page is. */
    fun refresh(identify: Boolean = false) {
        val screen = current ?: return
        run("جارٍ الاتصال بالتلفاز…", "تعذّر الوصول إلى التلفاز. صِل هاتفك بالشبكة التي يتصل بها التلفاز، وتأكّد أن التلفاز يعمل.") {
            val (found, info) = locate(screen)
            rememberScreen(found, ownMosque(found, info))
            if (identify) {
                try {
                    io { connection(found).request(found.key, "POST", CompanionProtocol.IDENTIFY) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // An older TV app has no name to show.
                }
            }
        }
    }

    /**
     * The TV by its saved address, by its announcement, or by its port on the phone's own networks. When it is
     * nowhere and it knows a network this phone can make (a mosque without a router), the phone makes it and waits
     * for the TV to join, unless [patient] is false (a caller that already waits in a loop).
     */
    private suspend fun locate(screen: SavedScreen, patient: Boolean = true): Pair<SavedScreen, ScreenStatus> {
        findOnPhoneNetworks(screen)?.let { return it }
        val network = screen.network
        if (patient && network != null) {
            if (ownNetwork.running != network) {
                working = "نشغّل شبكة المسجد من هاتفك، وننتظر اتصال التلفاز…"
                try {
                    ownNetwork.start(network) {}
                } catch (e: OwnNetwork.Failure) {
                    throw SetupFailure(hostProblem(e.problem), e)
                }
                hosted = ownNetwork.running
                hostedFixed = ownNetwork.fixed
                hostState = HostState.RUNNING
                if (!ownNetwork.fixed) {
                    ownNetwork.stop()
                    hostState = HostState.IDLE
                    throw SetupFailure("لا يستطيع هاتفك إنشاء شبكة المسجد. صِل الهاتف والتلفاز بشبكة واحدة.")
                }
            }
            withTimeoutOrNull(2 * 60_000L) {
                var found: Pair<SavedScreen, ScreenStatus>? = null
                while (found == null) {
                    delay(2_000)
                    found = findOnPhoneNetworks(screen)
                }
                found
            }?.let { return it }
        }
        throw IOException("screen unavailable")
    }

    private suspend fun findOnPhoneNetworks(screen: SavedScreen): Pair<SavedScreen, ScreenStatus>? {
        val direct = io { statusOrNull { connection(screen).status(screen.key) } }
        if (direct != null) return screen.copy(name = direct.name) to direct
        val announced = findService(app, CompanionProtocol.SERVICE_TYPE, name = CompanionProtocol.serviceName(screen.pin))
        if (announced != null) {
            val info = io { statusOrNull { connection(announced, screen.pin).status(screen.key) } }
            if (info != null) return screen.copy(endpoint = announced, name = info.name) to info
        }
        // A phone's network gives the TV a new address and carries no announcements on some Android versions.
        val subnets = io { readPhoneLink(app).subnets }
        for (host in knockAll(subnets, screen.endpoint.port, 300)) {
            val endpoint = Endpoint.parse("$host:${screen.endpoint.port}") ?: continue
            val info = io { statusOrNull { connection(endpoint, screen.pin).status(screen.key) } } ?: continue
            return screen.copy(endpoint = endpoint, name = info.name) to info
        }
        return null
    }

    private fun hostProblem(problem: OwnNetwork.Problem): String = when (problem) {
        OwnNetwork.Problem.PERMISSION -> "اسمح للتطبيق بالوصول إلى «الأجهزة القريبة» لينشئ شبكة المسجد."
        OwnNetwork.Problem.WIFI_OFF -> "شغّل Wi-Fi في هاتفك لينشئ شبكة المسجد. لا يلزم الاتصال بأي شبكة."
        OwnNetwork.Problem.LOCATION_OFF -> "شغّل الموقع في هاتفك لينشئ شبكة المسجد."
        OwnNetwork.Problem.FAILED -> "لا يستطيع هاتفك إنشاء شبكة المسجد. صِل الهاتف والتلفاز بشبكة واحدة."
    }

    private fun connection(screen: SavedScreen) = connection(screen.endpoint, screen.pin)
    private fun connection(endpoint: Endpoint, pin: String) =
        ScreenConnection(endpoint, pin, joined?.network?.takeIf { joinedNetwork != null } ?: networkFor(app, endpoint.host))

    private fun statusOrNull(allowUnapproved: Boolean = false, block: () -> ScreenStatus): ScreenStatus? = try {
        block()
    } catch (e: InstallerApprovalDeclined) {
        throw e
    } catch (e: AccessRevoked) {
        if (allowUnapproved) null else throw e
    } catch (_: IOException) {
        null
    }

    private suspend fun rememberScreen(given: SavedScreen, info: ScreenStatus) {
        val screen = given.withStatus(info)
        updateSaved(screens.filterNot { it.pin == screen.pin } + screen)
        current = screen
        status = info
        restartResult = false
        change(if (screen.bootBeforeTest == null) Page.SCREEN else Page.RESTART)
    }

    fun manage() {
        if (status?.configured == false) beginLocation() else openDashboard()
    }

    // ---------------------------------------------------------------- The mosque's location

    private fun beginLocation() {
        autoLocationStarted = false
        locationSuggestion = null
        locationName = ""
        locationApplied = false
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
                    completeLocation(found, info)
                    return@run
                }
                current = found
                status = info
                val suggestion = io {
                    val response = connection(found).request(found.key, "GET", "/api/places")
                    if (response.status != 200) throw IOException("places")
                    val places = prayerPlaces(response.text)
                    mosqueLocation.suggest(fix, places).also {
                        if (it == null && BuildConfig.DEBUG) {
                            android.util.Log.w("MosqueAdmin", "no delegation: accuracy=${fix.accuracyMetres} recent=${fix.recent} " +
                                "valid=${fix.point.valid} places=${places.size}")
                        }
                    }
                } ?: throw SetupFailure("تعذّر تحديد المعتمدية من موقع الهاتف.")
                locationSuggestion = suggestion
                locationName = suggestion.proposedName
                if (suggestion.canApplyAutomatically) {
                    findingLocation = false
                    working = "جارٍ إرسال موقع الصلاة إلى التلفاز…"
                    val link = connection(found)
                    val latest = io { link.status(found.key) }
                    if (latest.configured) {
                        completeLocation(found, latest)
                        return@run
                    }
                    val savedInfo = try {
                        io { applyLocation(link, found.key, JSONObject(suggestion.placeFields())) }
                    } catch (e: IOException) {
                        if (e is AccessRevoked) throw e
                        throw SetupFailure("تعذّر إرسال الموقع إلى التلفاز. حاول حفظه مجددًا.", e)
                    }
                    current = found.copy(name = savedInfo.name)
                    status = savedInfo
                    locationApplied = true
                }
            } finally {
                findingLocation = false
            }
        }
    }

    fun editLocationName(name: String) {
        if (name.length <= MOSQUE_NAME_MAX) locationName = name
    }

    fun saveLocation() {
        val suggestion = locationSuggestion ?: return
        val screen = current ?: return
        val name = locationName.trim()
        if (name.length < 2) return
        val applied = locationApplied
        // Owner, 19 Dec: on success the name and the precise point go to the app team, with nothing to tick.
        val report = suggestion.report(name)
        val fields = if (applied) JSONObject() else JSONObject(suggestion.placeFields())
        fields.put("name", name)
        run("جارٍ حفظ موقع المسجد…", "تعذّر حفظ موقع المسجد. حاول مرة أخرى.") {
            val (found, info) = locate(screen)
            if (info.configured && !applied) {
                completeLocation(found, info)
                return@run
            }
            if (applied && !info.configured) throw SetupFailure("تغيّر إعداد التلفاز. حدّد الموقع مجددًا.")
            // A TV that starts a mosque gets the mosque's id and the label «التلفاز 1».
            val savedInfo = ownMosque(found, io { applyLocation(connection(found), found.key, fields) })
            if (report != null) runCatching { enqueueMosqueLocationReport(app, report) }
            if (nameForMosque) {
                nameForMosque = false
                val group = mosques.firstOrNull { it.key == found.withStatus(savedInfo).mosqueKey }
                val missed = group?.screens.orEmpty().filter { it.pin != found.pin }.filterNot { other ->
                    val reached = reach(other) ?: return@filterNot false
                    try {
                        io { applyLocation(connection(reached.first), reached.first.key, JSONObject().put("name", name)) }
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        false
                    }
                }
                rememberScreen(found, savedInfo)
                if (missed.isNotEmpty()) error = "لم يصل الاسم إلى: ${missed.joinToString("، ") { group!!.labelOf(it) }}."
                afterThis { openMosque(found.withStatus(savedInfo).mosqueKey) }
                return@run
            }
            completeLocation(found, savedInfo)
        }
    }

    private fun applyLocation(link: ScreenConnection, key: String, fields: JSONObject): ScreenStatus {
        val text = JSONObject().put("mosque", fields).toString().encodeToByteArray()
        for (path in listOf("/api/preview", "/api/apply")) {
            val response = link.request(key, "POST", path, body = text)
            if (response.status != 200 || !JSONObject(response.text).getBoolean("ok")) throw IOException("location save")
        }
        return link.status(key).also { if (!it.configured) throw IOException("location not applied") }
    }

    /**
     * After the place was chosen by hand in the settings pages during an install: the mosque's name comes next,
     * from the mosques of that place, unless it was written there already.
     */
    private fun afterManualPlace() = showMosqueNames(duringSetup = true)

    /** The TV page's «اسم المسجد»: the same choice among the mosques of the TV's place. */
    fun chooseMosqueName() = showMosqueNames(duringSetup = false)

    /** The button of the mosque step: it goes on with an install, it only saves otherwise. */
    val mosqueStepContinues: Boolean get() = finalPending

    private fun showMosqueNames(duringSetup: Boolean) {
        val screen = current ?: return
        run("جارٍ قراءة إعداد التلفاز…", "تعذّرت قراءة إعداد التلفاز. أعد المحاولة.") {
            val (found, info) = locate(screen)
            current = found
            status = info
            if (!info.configured) {
                beginLocation()
                return@run
            }
            val link = connection(found)
            val mosque = io {
                val response = link.request(found.key, "GET", "/api/state")
                if (response.status != 200) throw IOException("state")
                JSONObject(response.text).optJSONObject("mosque")
            }
            val name = mosque?.optString("name").orEmpty().trim()
            val place = mosque?.takeIf { !duringSetup || name.isEmpty() }?.let {
                io { prayerPlaces(link.request(found.key, "GET", "/api/places").text) }[it.optInt("delegationId")]
            }
            if (place == null) {
                if (duringSetup) completeLocation(found, info) else throw SetupFailure("تعذّرت قراءة موقع المسجد من التلفاز.")
                return@run
            }
            locationSuggestion = mosqueLocation.forPlace(place, mosque.optString("sectorId").ifBlank { null })
            locationName = name
            locationApplied = true
            autoLocationStarted = true
            change(Page.LOCATION)
        }
    }

    private suspend fun completeLocation(screen: SavedScreen, info: ScreenStatus) {
        rememberScreen(screen.copy(name = info.name), info)
        if (finalPending) startFinal()
    }

    fun manualLocation() {
        if (page != Page.LOCATION) return
        val lookup = operation.takeIf { findingLocation }
        lookup?.cancel()
        viewModelScope.launch {
            lookup?.join()
            if (page == Page.LOCATION) openDashboard(section = "mosque")
        }
    }

    /** The settings pages of the current TV; with [forAll], every save also goes to its mosque's other TVs. */
    private fun openDashboard(section: String? = null, forAll: Boolean = false) {
        val screen = current ?: return
        run("جارٍ فتح الإدارة…", "تعذّر فتح الإدارة. أعد الاتصال بالتلفاز.") {
            val (found, info) = locate(screen)
            current = found
            status = info
            dashboardSection = section ?: if (info.configured) "overview" else "mosque"
            val group = mosques.firstOrNull { it.key == found.mosqueKey }?.takeIf { it.screens.size > 1 }
            val others = mutableListOf<OtherTv>()
            val away = mutableListOf<String>()
            if (forAll && group != null) for (other in group.screens.filter { it.pin != found.pin }) {
                val reached = reach(other)
                if (reached == null) away += group.labelOf(other)
                else others += OtherTv(group.labelOf(other), connection(reached.first), reached.first.key)
            }
            dashboardForAll = forAll && group != null
            awayTvs = away
            missedTvs = away
            dashboard?.close()
            dashboard = null
            dashboard = io {
                DashboardProxy(connection(found), found.key, app.assets, others) { missed ->
                    viewModelScope.launch { missedTvs = (awayTvs + missed).distinct() }
                }
            }
            change(Page.DASHBOARD)
        }
    }

    // ---------------------------------------------------------------- Restart test of a linked TV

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
        run("ننتظر ظهور المواقيت وحدها…", "لم تظهر المواقيت وحدها. أعد تشغيل التلفاز وانتظر دون لمس جهاز التحكم.") {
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
                        throw SetupFailure("لم يعد التشغيل التلقائي مفعّلًا على التلفاز. اختر «إصلاح التشغيل التلقائي» ثم أعد الاختبار.")
                    }
                    if (ready == null) delay(1_200)
                }
                ready
            } ?: throw SetupFailure("لم تظهر المواقيت وحدها. أعد تشغيل التلفاز وانتظر دون لمس جهاز التحكم.")
            val screen = result.first.copy(bootBeforeTest = null)
            updateSaved(screens.map { if (it.pin == screen.pin) screen else it })
            current = screen
            status = result.second
            restartResult = true
            // The TV came back by itself: developer options are no longer needed (a TV installed from this phone may
            // still have them on). Best effort: an older TV app does not know the request.
            runCatching {
                io { connection(screen).request(screen.key, "POST", CompanionProtocol.CLOSE_DEBUGGING) }
            }
        }
    }

    // ---------------------------------------------------------------- Admins

    fun openAdmins() {
        if (current == null) return
        change(Page.ADMINS)
        loadAdmins()
    }

    private fun loadAdmins() = screenOperation("جارٍ قراءة المسؤولين…", "تعذّرت قراءة قائمة المسؤولين.") { link, key ->
        val response = io { link.request(key, "GET", CompanionProtocol.ADMINS) }
        if (response.status != 200) throw IOException("admins")
        val phones = JSONObject(response.text).getJSONArray("phones")
        admins = List(phones.length()) { index ->
            val phone = phones.getJSONObject(index)
            Admin(
                phone.getString("id"), phone.getString("name"), phone.optString("via"),
                phone.optString("by").ifBlank { null }, phone.optLong("since").takeIf { it > 0 }, phone.optBoolean("you"),
            )
        }.sortedWith(compareByDescending<Admin> { it.you }.thenBy { it.name })
    }

    fun removeAdmin(admin: Admin) {
        val screen = current ?: return
        screenOperation("جارٍ إزالة المسؤول…", "تعذّرت إزالة المسؤول.") { link, key ->
            val body = JSONObject().put("id", admin.id).toString().encodeToByteArray()
            val response = io { link.request(key, "POST", CompanionProtocol.ADMINS_REMOVE, body = body, type = "application/json") }
            if (response.status !in listOf(200, 404)) throw IOException("remove admin")
            if (admin.you) {
                updateSaved(screens.filterNot { it.pin == screen.pin }, removing = screen.pin)
                change(Page.SCREENS)
                return@screenOperation
            }
            admins = admins.filterNot { it.id == admin.id }
        }
    }

    fun inviteAdmin() {
        if (current == null) return
        invite = null
        change(Page.INVITE)
        screenOperation("جارٍ تجهيز رمز المسؤول الجديد…", "تعذّر تجهيز الرمز. أعد المحاولة.") { link, key ->
            val screen = checkNotNull(current)
            val (invitation, minutes) = invitation(link, key, screen)
            // One code for the whole mosque: an invitation for each of its TVs that answers.
            val others = mosques.firstOrNull { it.key == screen.mosqueKey }?.screens.orEmpty().filter { it.pin != screen.pin }
                .mapNotNull { other ->
                    val reached = reach(other)?.first ?: return@mapNotNull null
                    try {
                        invitation(connection(reached), reached.key, reached).first
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                }
            val linkNow = io { readPhoneLink(app) }
            // On the network this phone made, the code carries it: the new admin's phone joins it with the same scan.
            val hostedHere = hostedNetworkFor(screen.endpoint.host)
            val code = (listOfNotNull(hostedHere?.encode(), invitation) + others).joinToString("\n")
            val place = when {
                hostedHere != null || linkNow.hotspot?.contains(screen.endpoint.host) == true -> null
                else -> linkNow.wifiName
            }
            invite = AdminInvite(code, SystemClock.elapsedRealtime() + minutes * 60_000, place, hosted = hostedHere != null)
        }
    }

    /** A one-time invitation of [screen] and the minutes it lasts. */
    private suspend fun invitation(link: ScreenConnection, key: String, screen: SavedScreen): Pair<String, Long> {
        val response = io { link.request(key, "POST", CompanionProtocol.INVITE) }
        if (response.status == 404) throw SetupFailure("حدّث تطبيق المواقيت على التلفاز لإضافة مسؤولين من الهاتف.")
        if (response.status != 200) throw IOException("invite")
        val answer = JSONObject(response.text)
        val code = CompanionProtocol.Invitation(screen.endpoint.host, screen.endpoint.port, screen.pin, answer.getString("secret")).encode()
        return code to answer.optLong("minutes", 10).coerceIn(1, 60)
    }

    // ---------------------------------------------------------------- Mosques: one or more TVs

    /** The phone's TVs grouped by mosque. */
    val mosques: List<MosqueGroup> get() = mosquesOf(screens)

    /** The mosque on the mosque page, by its key. */
    var mosqueKey by mutableStateOf<String?>(null)
        private set
    val currentMosque: MosqueGroup? get() = mosqueKey?.let { key -> mosques.firstOrNull { it.key == key } }

    /** Which TVs of the mosque page answered, by pin: absent while asking. */
    val reachable = mutableStateMapOf<String, Boolean>()

    /** The settings pages save for all the mosque's TVs, or for the TV shown only. */
    var dashboardForAll by mutableStateOf(false)
        private set
    /** The TVs a save for the whole mosque does not reach, by label. */
    var missedTvs by mutableStateOf(emptyList<String>())
        private set
    private var awayTvs = emptyList<String>()

    /** The mosque chosen before an install («إضافة تلفاز لهذا المسجد»), and the network its TVs know. */
    private var setupMosque: String? = null
    private var mosqueNetworkCode: WifiCode? = null
    /** The known mosques a new TV may join. */
    var joinChoices by mutableStateOf(emptyList<MosqueGroup>())
        private set
    /** The mosque step was opened from a mosque page: the name goes to all the mosque's TVs. */
    private var nameForMosque = false

    fun openMosque(key: String) {
        mosqueKey = key
        reachable.clear()
        change(Page.MOSQUE)
        val group = currentMosque ?: return change(Page.SCREENS)
        run("جارٍ الاتصال بتلفازات المسجد…", "تعذّر الوصول إلى تلفازات المسجد.") {
            group.screens.forEachIndexed { index, screen ->
                // The first one may need the network this phone makes; the others are on it then.
                val found = reach(screen, patient = index == 0)
                reachable[screen.pin] = found != null
                if (found != null) {
                    val fresh = found.first.withStatus(ownMosque(found.first, found.second))
                    updateSaved(screens.map { if (it.pin == fresh.pin) fresh else it })
                    if (mosqueKey == screen.mosqueKey) mosqueKey = fresh.mosqueKey
                }
            }
        }
    }

    /** The TV, or null when it does not answer. */
    private suspend fun reach(screen: SavedScreen, patient: Boolean = false): Pair<SavedScreen, ScreenStatus>? = try {
        locate(screen, patient)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** A configured TV that belongs to no mosque yet gets its own, so other TVs can join it later. */
    private suspend fun ownMosque(found: SavedScreen, info: ScreenStatus): ScreenStatus =
        if (!info.configured || info.mosque.isNotBlank()) info
        else setScreen(found, CompanionProtocol.newSecret(), info.label.ifBlank { "التلفاز 1" }) ?: info

    /** Sets the TV's mosque and label; null when its app is too old for that. */
    private suspend fun setScreen(found: SavedScreen, mosque: String?, label: String?): ScreenStatus? {
        val body = JSONObject().apply {
            mosque?.let { put("mosque", it) }
            label?.let { put("label", it) }
        }.toString().encodeToByteArray()
        val link = connection(found)
        val response = io { link.request(found.key, "POST", CompanionProtocol.SCREEN, body = body, type = "application/json") }
        if (response.status != 200) return null
        return io { link.status(found.key) }
    }

    /** Runs [next] once the operation that calls this has ended: an operation cannot start another. */
    private fun afterThis(next: () -> Unit) {
        val previous = operation
        viewModelScope.launch {
            previous?.join()
            next()
        }
    }

    /** «إدارة المسجد»: the settings pages of one of its TVs, every save going to all of them. */
    fun manageMosque() {
        val group = currentMosque ?: return
        current = group.screens.firstOrNull { reachable[it.pin] == true } ?: group.screens.first()
        openDashboard(forAll = group.screens.size > 1)
    }

    /** The bar above the settings pages: all the mosque's TVs, or [screen] alone. */
    fun dashboardTarget(forAll: Boolean, screen: SavedScreen) {
        if (working != null) return
        current = screen
        openDashboard(dashboardSection, forAll)
    }

    /** «اسم المسجد» on the mosque page: the mosques of its place; the name goes to all its TVs. */
    fun chooseMosqueNameForMosque() {
        val group = currentMosque ?: return
        current = group.screens.firstOrNull { reachable[it.pin] == true } ?: group.screens.first()
        nameForMosque = true
        chooseMosqueName()
    }

    /** «إضافة مسؤول» on the mosque page: one code for all its TVs. */
    fun inviteToMosque() {
        val group = currentMosque ?: return
        current = group.screens.firstOrNull { reachable[it.pin] == true } ?: group.screens.first()
        inviteAdmin()
    }

    /** After the install: a known mosque the TV joins (its settings copied from one of its TVs), or a new one. */
    private fun afterLink() {
        val pin = current?.pin
        val chosen = setupMosque
        joinChoices = mosques.filter { group -> group.screens.none { it.pin == pin } && (group.joinable || group.place.isNotEmpty()) }
        when {
            chosen != null && joinChoices.any { it.key == chosen } -> afterThis { joinMosque(chosen) }
            joinChoices.isNotEmpty() -> change(Page.JOIN_MOSQUE)
            else -> beginLocation()
        }
    }

    /** The new TV joins the mosque [key]: the settings of one of its TVs, the mosque's id, the next label. */
    fun joinMosque(key: String) {
        val screen = current ?: return
        run("جارٍ نسخ إعدادات المسجد…", "تعذّر نسخ إعدادات المسجد. أعد المحاولة.") {
            val group = mosques.firstOrNull { it.key == key } ?: throw SetupFailure("لم يعد هذا المسجد في هاتفك.")
            var source: Pair<SavedScreen, ScreenStatus>? = null
            for (other in group.screens.filter { it.pin != screen.pin }) {
                source = reach(other) ?: continue
                break
            }
            val (otherTv, otherInfo) = source
                ?: throw SetupFailure("لم يجد الهاتف تلفازًا آخر من هذا المسجد. شغّله وصِله بالشبكة نفسها، ثم أعد المحاولة.")
            val mosqueInfo = ownMosque(otherTv, otherInfo)
            if (mosqueInfo.mosque.isBlank()) throw SetupFailure("حدّث تطبيق المواقيت على تلفاز المسجد الآخر، ثم أعد المحاولة.")
            val file = io {
                val response = connection(otherTv).request(otherTv.key, "GET", "/api/state")
                if (response.status != 200) throw IOException("state")
                JSONObject(response.text).getString("settingsFile")
            }
            val (found, _) = locate(screen)
            val link = connection(found)
            for (path in listOf("/api/preview", "/api/apply")) {
                val response = io { link.request(found.key, "POST", path, body = file.encodeToByteArray()) }
                if (response.status != 200 || !JSONObject(response.text).getBoolean("ok")) throw IOException("copy settings")
            }
            val info = setScreen(found, mosqueInfo.mosque, group.nextLabel)
                ?: throw SetupFailure("حدّث تطبيق المواقيت على هذا التلفاز، ثم أعد المحاولة.")
            updateSaved(screens.map { if (it.pin == otherTv.pin) otherTv.withStatus(mosqueInfo) else it })
            completeLocation(found, info)
        }
    }

    /** «مسجد آخر»: the new TV starts a mosque of its own, from its place. */
    fun newMosque() = beginLocation()

    /** The TV's own label in its mosque. */
    fun renameScreen(label: String) {
        val clean = label.trim().replace(Regex("""\s+"""), " ")
        if (clean.isEmpty() || clean.length > 40) return
        screenOperation("جارٍ حفظ اسم التلفاز…", "تعذّر حفظ اسم التلفاز.") { _, _ ->
            val screen = checkNotNull(current)
            val info = setScreen(screen, null, clean) ?: throw SetupFailure("حدّث تطبيق المواقيت على التلفاز لتسميته.")
            rememberScreen(screen, info)
        }
    }

    // ---------------------------------------------------------------- Linked TV housekeeping

    fun forget() {
        val screen = current ?: return
        run("جارٍ إلغاء ربط الهاتف…", "تعذّر إلغاء الربط. افتح التطبيق على التلفاز ثم حاول ثانية.") {
            try {
                val (found, _) = locate(screen)
                val response = io { connection(found).request(found.key, "POST", CompanionProtocol.FORGET) }
                if (response.status !in listOf(200, 403)) throw IOException("forget")
            } catch (_: AccessRevoked) {
                // Another admin or the TV already removed this phone.
            }
            updateSaved(screens.filterNot { it.pin == screen.pin }, removing = screen.pin)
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

    fun dismissRestore() {
        restore = null
    }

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
            action(connection(found), found.key)
        }
    }

    // ---------------------------------------------------------------- Navigation

    fun back() {
        if (working != null) {
            if (page !in listOf(Page.ROUTER, Page.HOTSPOT, Page.FOUND, Page.UNLOCK, Page.ALLOW, Page.CODE, Page.MANUAL,
                    Page.APPROVAL, Page.RESTART, Page.SCAN, Page.INVITE, Page.ADMINS, Page.SCREEN, Page.MOSQUE) &&
                !(page == Page.LOCATION && findingLocation)
            ) return
            operation?.cancel()
        }
        when (page) {
            Page.DASHBOARD -> {
                dashboard?.close()
                dashboard = null
                val screen = current
                when {
                    finalPending -> afterManualPlace()
                    dashboardForAll && screen != null -> openMosque(screen.mosqueKey)
                    else -> {
                        change(Page.SCREEN)
                        refresh()
                    }
                }
            }
            Page.NETWORK -> leaveSetup()
            Page.ROUTER, Page.HOTSPOT -> change(Page.NETWORK)
            Page.FOUND -> change(if (network == SetupNetwork.HOTSPOT) Page.HOTSPOT else if (network == SetupNetwork.ROUTER) Page.ROUTER else Page.NETWORK)
            Page.UNLOCK -> when {
                !guidedSetup -> leaveSetup()
                tvs.isNotEmpty() -> change(Page.FOUND)
                else -> change(if (network == SetupNetwork.HOTSPOT) Page.HOTSPOT else Page.ROUTER)
            }
            Page.ALLOW, Page.CODE, Page.MANUAL -> {
                viewModelScope.launch { releaseAdb() }
                startUnlock()
            }
            Page.INSTALL, Page.APPLY, Page.PLAY -> {
                viewModelScope.launch { releaseAdb() }
                if (page == Page.PLAY) change(Page.APPLY) else leaveSetup()
            }
            Page.FINAL, Page.DONE -> leaveDone()
            // Owner, 19 Dec: the arrow on the mosque step of an install is no confirmation: it leaves the setup unfinished.
            Page.LOCATION -> when {
                finalPending -> leaveSetup()
                nameForMosque && current != null -> {
                    nameForMosque = false
                    openMosque(checkNotNull(current).mosqueKey)
                }
                current != null -> change(Page.SCREEN)
                else -> beginScan(pairingAfterSetup)
            }
            Page.INVITE -> current?.let { openMosque(it.mosqueKey) } ?: beginScan(pairingAfterSetup)
            Page.APPROVAL, Page.ADMINS, Page.UPDATE ->
                if (current != null && page != Page.APPROVAL) change(Page.SCREEN) else beginScan(pairingAfterSetup)
            Page.JOIN_MOSQUE -> leaveSetup()
            Page.MOSQUE -> change(Page.SCREENS)
            Page.SCAN -> change(Page.SCREENS)
            Page.RESTART -> leaveRestartTest()
            Page.DISABLE_DEBUG -> debugDisabled()
            Page.SCREEN -> {
                justJoined = false
                current?.let { openMosque(it.mosqueKey) } ?: change(Page.SCREENS)
            }
            Page.SCREENS -> change(Page.SCREENS)
        }
    }

    private fun leaveSetup() {
        // An abandoned new TV keeps nothing running; a known TV keeps its network for the work that follows.
        if (guidedSetup && current == null) {
            hostJob?.cancel()
            ownNetwork.stop()
            hosted = null
            hostState = HostState.IDLE
        }
        guidedSetup = false
        finalPending = false
        stopWatching()
        bindTo(null)
        viewModelScope.launch { releaseAdb() }
        val screen = setupScreen
        if (screen != null) open(screen) else change(Page.SCREENS)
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

    /**
     * Saves the TVs. Only an explicit removal ([removing], the TV's pin) may drop one: on 19 Dec a list was once written
     * empty right after the app came back from a kill, by a path not found yet. Any other drop keeps the TV and logs where from.
     */
    private suspend fun updateSaved(items: List<SavedScreen>, removing: String? = null) {
        val kept = screens.filter { old -> old.pin != removing && items.none { it.pin == old.pin } }
        if (kept.isNotEmpty() && BuildConfig.DEBUG) android.util.Log.w("MosqueAdmin", "a save would drop ${kept.size} TV(s)", Throwable())
        val ordered = (items + kept).sortedBy { it.name }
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
                error = "أُلغي ربط هذا الهاتف. اطلب من مسؤول آخر رمزًا جديدًا."
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) android.util.Log.w("MosqueAdmin", label, e)
                error = failed
            } finally {
                working = null
            }
        }
    }

    /** ADB's sockets cannot name a network, so the whole app follows the TV's Wi-Fi while the setup connection is open. */
    private fun bindTo(network: Network?) {
        if (boundNetwork == network) return
        boundNetwork = network
        runCatching { connectivity.bindProcessToNetwork(network) }
    }

    private suspend fun releaseAdb() {
        val access = adb
        adb = null
        if (access != null) kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { access.close() }
        if (joined == null) bindTo(null)
    }

    override fun onCleared() {
        stopWatching()
        dashboard?.close()
        joined?.close()
        ownNetwork.stop()
        runCatching { connectivity.bindProcessToNetwork(null) }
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

private fun String.latinDigits(): String = map { char -> char.digitToIntOrNull()?.digitToChar() ?: char }.joinToString("")
