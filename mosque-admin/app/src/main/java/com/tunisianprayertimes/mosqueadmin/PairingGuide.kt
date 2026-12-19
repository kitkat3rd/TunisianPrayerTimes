package com.tunisianprayertimes.mosqueadmin

import android.animation.ValueAnimator
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val phoneMenu = "لوحة الإدارة من الهاتف"
private const val linkPhone = "ربط هاتف بتطبيق تلفاز المسجد"
private const val setupFromPhone = "الإعداد من الهاتف"
private val tvGround = Color(0xFF080B18)
private val tvPanel = Color(0xFF1A2134)
private val tvText = Color(0xFFEEE7D8)
private val tvGold = Color(0xFFD9B45C)
private val settingsRows = listOf(
    "المسجد والموقع", "الإقامة ومدة الصلاة", "رمضان والعيد", "الساعة", "الإعلانات والصور", "المظهر", phoneMenu,
)

private enum class PairingStep {
    HOLD_OK, PHONE_MENU, LINK_PHONE, FIRST_START, SCAN_CODE,
}

private val setupSteps = listOf(PairingStep.FIRST_START, PairingStep.SCAN_CODE)
private val settingsSteps = listOf(
    PairingStep.HOLD_OK, PairingStep.PHONE_MENU, PairingStep.LINK_PHONE, PairingStep.SCAN_CODE,
)

@Composable
internal fun PairingGuide(startWithSetup: Boolean, onDismiss: () -> Unit) {
    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    val motion = ValueAnimator.areAnimatorsEnabled() && accessibility?.isTouchExplorationEnabled != true
    var firstStart by rememberSaveable { mutableStateOf(startWithSetup) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val steps = if (firstStart) setupSteps else settingsSteps
    val last = index == steps.lastIndex

    fun selectRoute(setup: Boolean) {
        if (firstStart == setup) return
        firstStart = setup
        index = 0
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("عرض رمز الربط") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!firstStart, { selectRoute(false) }, label = { Text("المواقيت ظاهرة") })
                    FilterChip(firstStart, { selectRoute(true) }, label = { Text("أول تشغيل") })
                }
                Crossfade(steps[index], animationSpec = tween(if (motion) 220 else 0), label = "Pairing step") { step ->
                    PairingGuideFrame(step, motion)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { index-- }, enabled = index > 0) {
                        Text("السابق")
                    }
                    TextButton(onClick = { index = if (last) 0 else index + 1 }) {
                        Text(if (last) "إعادة العرض" else "التالي", textAlign = TextAlign.Center)
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("إغلاق") } },
    )
}

@Composable
private fun PairingGuideFrame(step: PairingStep, motion: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    val progress = remember(step, motion) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(progress, step) {
        if (!motion) return@LaunchedEffect
        val duration = when (step) {
            PairingStep.HOLD_OK -> 3_000
            PairingStep.PHONE_MENU -> 1_100
            PairingStep.SCAN_CODE -> 1_350
            else -> 380
        }
        progress.animateTo(1f, tween(duration, easing = LinearEasing))
    }
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // The labels below the illustration use the phone's text setting.
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9)
                    .background(tvGround, RoundedCornerShape(8.dp)).padding(8.dp).clearAndSetSemantics {},
            ) {
                when (step) {
                    PairingStep.HOLD_OK -> PrayerTimesPreview { progress.value }
                    PairingStep.PHONE_MENU -> SettingsPreview { progress.value }
                    PairingStep.LINK_PHONE -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TvLabel(phoneMenu, heading = true)
                        TvMenuItem(linkPhone, Modifier.fillMaxWidth(), focus = progress.value)
                        TvMenuItem("الهواتف المرتبطة")
                        TvMenuItem("فتح جلسة في المتصفح")
                        TvMenuItem("رجوع")
                    }
                    PairingStep.FIRST_START -> FirstStartPreview { progress.value }
                    PairingStep.SCAN_CODE -> Row(
                        Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            TvLabel("ربط هاتف", heading = true)
                            GuideCode(Modifier.size(42.dp))
                        }
                        Box(
                            Modifier.background(Color.White, RoundedCornerShape(6.dp))
                                .border(2.dp, tvGold, RoundedCornerShape(6.dp)).padding(horizontal = 4.dp, vertical = 8.dp),
                        ) {
                            GuideCode(Modifier.size(28.dp), accent) { progress.value }
                        }
                    }
                }
            }
            Box(Modifier.size(width = 42.dp, height = 4.dp).background(tvGround, RoundedCornerShape(2.dp)))
        }
        Text(
            when (step) {
                PairingStep.HOLD_OK -> "اضغط على OK لثلاث ثوانٍ"
                PairingStep.PHONE_MENU -> "من الإعدادات، اختر «$phoneMenu»"
                PairingStep.LINK_PHONE -> "اختر «$linkPhone»"
                PairingStep.FIRST_START -> "اختر «$setupFromPhone»"
                PairingStep.SCAN_CODE -> "امسح الرمز بالهاتف"
            },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun PrayerTimesPreview(progress: () -> Float) {
    val prayers = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF233F63), tvGround))),
    ) {
        Column(
            Modifier.fillMaxSize().padding(5.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            TvLabel("المسجد", heading = true)
            Text("12:30", Modifier.align(Alignment.CenterHorizontally), color = tvText, fontSize = 23.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                prayers.forEach { name ->
                    Box(Modifier.weight(1f).background(tvPanel, RoundedCornerShape(2.dp)).padding(vertical = 3.dp),
                        contentAlignment = Alignment.Center) {
                        TvLabel(name)
                    }
                }
            }
        }
        Box(
            Modifier.align(Alignment.CenterEnd).padding(horizontal = 6.dp)
                .background(tvGround, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(32.dp)) {
                val inset = 2.dp.toPx()
                drawArc(
                    tvGold, -90f, 360f * progress(), useCenter = false,
                    topLeft = Offset(inset, inset), size = Size(size.width - 2 * inset, size.height - 2 * inset),
                    style = Stroke(inset),
                )
            }
            TvLabel("OK", heading = true)
        }
    }
}

@Composable
private fun SettingsPreview(progress: () -> Float) {
    val focusedIndex = (progress() * settingsRows.size).toInt().coerceAtMost(settingsRows.lastIndex)
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            TvLabel("الإعدادات", heading = true)
            settingsRows.forEachIndexed { index, label ->
                TvMenuItem(label, Modifier.fillMaxWidth(), focus = if (index == focusedIndex) 1f else null)
            }
        }
        Column(Modifier.weight(1.2f).fillMaxHeight().background(tvPanel, RoundedCornerShape(4.dp)).padding(5.dp)) {
            TvLabel(phoneMenu, heading = true)
        }
    }
}

@Composable
private fun FirstStartPreview(progress: () -> Float) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        TvLabel("أوقات الصلاة تونس", heading = true)
        TvMenuItem(setupFromPhone, focus = progress())
        TvLabel("اختر الولاية")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("تونس", "أريانة", "بن عروس", "منوبة").forEach { TvMenuItem(it) }
        }
    }
}

@Composable
private fun TvMenuItem(label: String, modifier: Modifier = Modifier, focus: Float? = null) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier.background(if (focus == null) tvPanel else tvText, shape)
            .border(1.dp, tvGold.copy(alpha = focus ?: 0f), shape).padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Text(label, color = if (focus == null) tvText else tvGround, fontSize = 8.sp, lineHeight = 10.sp)
    }
}

@Composable
private fun TvLabel(label: String, heading: Boolean = false) {
    Text(label, color = tvText, fontSize = if (heading) 11.sp else 8.sp, lineHeight = if (heading) 14.sp else 10.sp)
}

@Composable
private fun GuideCode(modifier: Modifier, scanColor: Color = Color.Unspecified, scanProgress: () -> Float = { 0f }) {
    Canvas(modifier.background(Color.White).padding(3.dp)) {
        val module = size.width / 9
        for ((x, y) in listOf(0 to 0, 6 to 0, 0 to 6)) {
            drawRect(tvGround, Offset(x * module, y * module), Size(3 * module, 3 * module))
            drawRect(Color.White, Offset((x + 1) * module, (y + 1) * module), Size(module, module))
        }
        for ((x, y) in listOf(4 to 3, 5 to 5, 6 to 5, 8 to 5, 4 to 7, 7 to 7, 7 to 8, 8 to 8)) {
            drawRect(tvGround, Offset(x * module, y * module), Size(module, module))
        }
        if (scanColor != Color.Unspecified) {
            val scanY = module / 2 + scanProgress() * (size.height - module)
            drawLine(scanColor, Offset(0f, scanY), Offset(size.width, scanY), strokeWidth = 2.dp.toPx())
        }
    }
}

