package com.tunisianprayertimes.mosqueadmin

import android.animation.ValueAnimator
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** The TV display's own colours, so the pictures look like the screen the person is facing. */
internal object TvInk {
    val Ground = Color(0xFF080B18)
    val Panel = Color(0xFF1A2134)
    val Text = Color(0xFFEEE7D8)
    val Gold = Color(0xFFD9B45C)
    val Green = Color(0xFF3FB27F)
}

/** The words of the TV's own menus, as the TV shows them in its language. Our instructions quote them. */
internal class TvWords(
    val settings: String, val devicePreferences: String, val about: String, val build: String,
    val system: String, val osBuild: String, val developerOptions: String, val usbDebugging: String,
    val adbDebugging: String, val wireless: String, val pairWithCode: String, val network: String,
    val allowQuestion: String, val allow: String, val cancel: String, val deviceName: String,
    val pairing: String, val saveNetwork: String, val save: String,
)

internal fun tvWords(language: MenuLanguage, menus: TvMenus): TvWords = when (language) {
    MenuLanguage.ENGLISH -> TvWords(
        "Settings", "Device Preferences", "About", "Build", "System", "Android TV OS build", "Developer options",
        "USB debugging", "ADB debugging", "Wireless debugging", "Pair device with pairing code", "Network & Internet",
        "Allow USB debugging?", if (menus == TvMenus.FIRE_OS) "OK" else "Allow", "Cancel", "Device name",
        "Pair with device", "Save this network?", "Save",
    )
    MenuLanguage.FRENCH -> TvWords(
        "Paramètres", "Préférences de l'appareil", "À propos", "Build", "Système", "Build de l'OS Android TV",
        "Options pour les développeurs", "Débogage USB", "Débogage ADB", "Débogage sans fil",
        "Associer l'appareil avec un code d'association", "Réseau et Internet", "Autoriser le débogage USB ?",
        if (menus == TvMenus.FIRE_OS) "OK" else "Autoriser", "Annuler", "Nom de l'appareil", "Associer à l'appareil",
        "Enregistrer ce réseau ?", "Enregistrer",
    )
    MenuLanguage.ARABIC -> TvWords(
        "الإعدادات", "الإعدادات المفضّلة للجهاز", "لمحة", "الإصدار", "النظام", "إصدار نظام Android TV",
        "خيارات المطوّرين", "تصحيح أخطاء USB", "تصحيح أخطاء ADB", "تصحيح الأخطاء اللاسلكي",
        "إقران الجهاز باستخدام رمز الإقران", "الشبكة والإنترنت", "هل تريد السماح بتصحيح أخطاء USB؟", "السماح", "إلغاء",
        "اسم الجهاز", "الإقران مع الجهاز", "هل تريد حفظ هذه الشبكة؟", "حفظ",
    )
}

/** One step of the one-time unlock: what to do, in our words, and the TV picture that shows it. */
internal class UnlockStep(val text: String, val picture: @Composable () -> Unit)

internal fun unlockSteps(menus: TvMenus, language: MenuLanguage, slow: Boolean): List<UnlockStep> {
    val w = tvWords(language, menus)
    val rtl = language == MenuLanguage.ARABIC
    val steps = when (menus) {
        TvMenus.ANDROID_TV -> listOf(
            UnlockStep("اضغط زر البيت في جهاز التحكم، ثم افتح «${w.settings}»: صورة الترس في أعلى الشاشة.") {
                TvHome(rtl, gearAt = GearAt.TOP)
            },
            UnlockStep("اختر «${w.devicePreferences}»، ثم «${w.about}».") {
                TvMenu(rtl, w.devicePreferences, listOf(w.about, "•••", "•••", "•••"), focused = 0, side = w.settings)
            },
            UnlockStep("انزل إلى «${w.build}» واضغط OK سبع مرات، حتى تظهر رسالة قصيرة.") {
                TvMenu(rtl, w.about, listOf("•••", "•••", w.build, "•••"), focused = 2, presses = true)
            },
            UnlockStep("ارجع، وافتح «${w.developerOptions}»، ثم شغّل «${w.usbDebugging}».") {
                TvMenu(rtl, w.developerOptions, listOf("•••", w.usbDebugging, "•••"), focused = 1, switchAt = 1)
            },
        )
        TvMenus.GOOGLE_TV -> listOf(
            UnlockStep("اضغط زر البيت، ثم اختر صورة الترس في أعلى الشاشة، ثم «${w.settings}».") {
                TvHome(rtl, gearAt = GearAt.TOP)
            },
            UnlockStep("اختر «${w.system}»، ثم «${w.about}».") {
                TvMenu(rtl, w.system, listOf(w.about, "•••", "•••", "•••"), focused = 0, side = w.settings)
            },
            UnlockStep("انزل إلى «${w.osBuild}» واضغط OK سبع مرات، حتى تظهر رسالة قصيرة.") {
                TvMenu(rtl, w.about, listOf("•••", "•••", w.osBuild, "•••"), focused = 2, presses = true)
            },
            UnlockStep("ارجع إلى «${w.system}»، وافتح «${w.developerOptions}»، ثم شغّل «${w.usbDebugging}».") {
                TvMenu(rtl, w.developerOptions, listOf("•••", w.usbDebugging, "•••"), focused = 1, switchAt = 1)
            },
        )
        TvMenus.FIRE_OS -> listOf(
            UnlockStep("اضغط زر البيت، ثم اختر صورة الترس في آخر القائمة العلوية.") {
                TvHome(rtl, gearAt = GearAt.MENU_END)
            },
            UnlockStep("اختر الخانة التي عليها صورة جهاز، ثم «${w.about}».") { TvTiles(rtl) },
            UnlockStep("اضغط OK سبع مرات على السطر الأول، حتى تظهر رسالة قصيرة.") {
                TvMenu(rtl, w.about, listOf(w.deviceName, "•••", "•••", "•••"), focused = 0, presses = true)
            },
            UnlockStep("ارجع، وافتح «${w.developerOptions}»، ثم شغّل «${w.adbDebugging}».") {
                TvMenu(rtl, w.developerOptions, listOf(w.adbDebugging, "•••", "•••"), focused = 0, switchAt = 0)
            },
        )
    }
    val wireless = if (slow && menus != TvMenus.FIRE_OS) listOf(
        UnlockStep("إن لم يتغيّر شيء على الهاتف: افتح «${w.wireless}» في «${w.developerOptions}» وشغّله، ثم اختر «${w.pairWithCode}».") {
            TvMenu(rtl, w.wireless, listOf("•••", w.pairWithCode, "•••"), focused = 1)
        },
    ) else emptyList()
    return steps + wireless
}

internal enum class GearAt { TOP, MENU_END }

/**
 * A TV with its stand. The drawings keep their proportions whatever the phone's text size: the words below them use
 * the phone's size.
 */
@Composable
internal fun TvScreen(modifier: Modifier = Modifier, rtl: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
        CompositionLocalProvider(
            LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f),
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        ) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9).background(Color.Black, RoundedCornerShape(8.dp)).padding(5.dp)
                    .background(TvInk.Ground, RoundedCornerShape(4.dp)).padding(8.dp),
                content = content,
            )
        }
        Box(Modifier.size(width = 56.dp, height = 5.dp).background(Color.Black, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)))
    }
}

@Composable
private fun TvText(text: String, size: Int = 9, color: Color = TvInk.Text, bold: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        text, modifier, color = color, fontSize = size.sp, lineHeight = (size + 3).sp, maxLines = 2,
        overflow = TextOverflow.Ellipsis, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
    )
}

@Composable
private fun TvRow(label: String, focused: Boolean, modifier: Modifier = Modifier, switch: Boolean? = null) {
    val shape = RoundedCornerShape(3.dp)
    Row(
        modifier.fillMaxWidth().background(if (focused) TvInk.Text else TvInk.Panel, shape)
            .then(if (focused) Modifier.border(1.5.dp, TvInk.Gold, shape) else Modifier)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvText(label, color = if (focused) TvInk.Ground else TvInk.Text, bold = focused, modifier = Modifier.weight(1f))
        if (switch != null) {
            Box(
                Modifier.size(width = 18.dp, height = 10.dp).background(if (switch) TvInk.Green else Color.Gray, CircleShape),
                contentAlignment = if (switch) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(Modifier.padding(1.dp).size(8.dp).background(Color.White, CircleShape))
            }
        }
    }
}

/** The OK key pressed again and again, counted up to seven. Still on a phone that asks for less motion. */
@Composable
private fun PressCount(modifier: Modifier) {
    val context = LocalContext.current
    val motion = remember {
        ValueAnimator.areAnimatorsEnabled() &&
            context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled != true
    }
    var count by remember { mutableIntStateOf(if (motion) 1 else 7) }
    if (motion) LaunchedEffect(Unit) {
        while (true) {
            delay(if (count == 7) 1_400 else 450)
            count = if (count == 7) 1 else count + 1
        }
    }
    Box(modifier.background(TvInk.Gold, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text("OK × $count", color = TvInk.Ground, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun TvMenu(
    rtl: Boolean,
    title: String,
    rows: List<String>,
    focused: Int,
    side: String? = null,
    presses: Boolean = false,
    switchAt: Int? = null,
    switchValue: Boolean = true,
) {
    TvScreen(rtl = rtl) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (side != null) {
                Column(Modifier.weight(0.8f).fillMaxHeight().background(TvInk.Panel, RoundedCornerShape(4.dp)).padding(6.dp)) {
                    TvText(side, size = 10, bold = true)
                }
            }
            Column(Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                TvText(title, size = 11, bold = true)
                rows.forEachIndexed { index, row ->
                    TvRow(row, focused = index == focused, switch = switchAt?.let { if (it == index) switchValue else null })
                }
            }
        }
        if (presses) PressCount(Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun TvHome(rtl: Boolean, gearAt: GearAt) {
    TvScreen(rtl = rtl) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (gearAt == GearAt.MENU_END) {
                    repeat(4) { Box(Modifier.size(width = 22.dp, height = 7.dp).background(TvInk.Panel, RoundedCornerShape(3.dp))) }
                    Gear(focused = true)
                    Spacer(Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                    Gear(focused = true)
                }
            }
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(4) { Box(Modifier.weight(1f).aspectRatio(16f / 9).background(TvInk.Panel, RoundedCornerShape(3.dp))) }
                }
            }
        }
    }
}

@Composable
private fun Gear(focused: Boolean) {
    Box(
        Modifier.size(20.dp).background(if (focused) TvInk.Text else TvInk.Panel, CircleShape)
            .then(if (focused) Modifier.border(1.5.dp, TvInk.Gold, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(12.dp)) {
            val color = if (focused) TvInk.Ground else TvInk.Text
            val r = size.minDimension / 2
            for (i in 0 until 8) {
                val angle = Math.toRadians(i * 45.0)
                drawLine(
                    color, center, Offset(center.x + (r * kotlin.math.cos(angle)).toFloat(), center.y + (r * kotlin.math.sin(angle)).toFloat()),
                    strokeWidth = r * 0.45f, cap = StrokeCap.Round,
                )
            }
            drawCircle(color, r * 0.62f)
            drawCircle(if (focused) TvInk.Text else TvInk.Panel, r * 0.28f)
        }
    }
}

/** A row of settings tiles with icons, where one tile shows a small device. */
@Composable
private fun TvTiles(rtl: Boolean) {
    TvScreen(rtl = rtl) {
        Row(Modifier.fillMaxWidth().align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(5) { index ->
                val focused = index == 1
                val shape = RoundedCornerShape(4.dp)
                Box(
                    Modifier.weight(1f).aspectRatio(1f).background(if (focused) TvInk.Text else TvInk.Panel, shape)
                        .then(if (focused) Modifier.border(1.5.dp, TvInk.Gold, shape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (focused) DiagramIcon(ConnectionIcon.Tv, Modifier.size(20.dp), TvInk.Ground)
                    else Box(Modifier.size(10.dp).background(TvInk.Text.copy(alpha = 0.35f), CircleShape))
                }
            }
        }
    }
}

/** The TV's Wi-Fi list with [network] chosen, and its keyboard when a password is typed. */
@Composable
internal fun TvWifiPicture(network: String, keyboard: Boolean, language: MenuLanguage, digits: Boolean = false) {
    val w = tvWords(language, TvMenus.ANDROID_TV)
    TvScreen(rtl = language == MenuLanguage.ARABIC) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(0.8f).fillMaxHeight().background(TvInk.Panel, RoundedCornerShape(4.dp)).padding(6.dp)) {
                TvText(w.settings, size = 10, bold = true)
                TvText(w.network, size = 9)
            }
            Column(Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                TvText("Wi-Fi", size = 11, bold = true)
                TvRow(network, focused = true)
                TvRow("•••", focused = false)
                if (!keyboard) TvRow("•••", focused = false)
            }
        }
        if (keyboard) {
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                (if (digits) "1234567890" else "qwertyuiop").forEachIndexed { index, key ->
                    Box(
                        Modifier.weight(1f).background(if (index == 3) TvInk.Text else TvInk.Panel, RoundedCornerShape(2.dp)),
                        contentAlignment = Alignment.Center,
                    ) { TvText(key.toString(), size = 8, color = if (index == 3) TvInk.Ground else TvInk.Text) }
                }
            }
        }
    }
}

/** A system message on the TV with its two buttons, [allow] chosen. */
@Composable
internal fun TvDialogPicture(title: String, body: String?, cancel: String, allow: String, rtl: Boolean) {
    TvScreen(rtl = rtl) {
        Column(
            Modifier.align(Alignment.Center).fillMaxWidth(0.78f).background(Color(0xFF22293B), RoundedCornerShape(6.dp)).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TvText(title, size = 10, bold = true)
            if (body != null) TvText(body, size = 8, color = TvInk.Text.copy(alpha = 0.7f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TvRow(cancel, focused = false, modifier = Modifier.weight(1f))
                TvRow(allow, focused = true, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** The TV's pairing page: six digits and an address the phone reads by itself. */
@Composable
internal fun TvCodePicture(language: MenuLanguage) {
    val w = tvWords(language, TvMenus.ANDROID_TV)
    TvScreen(rtl = language == MenuLanguage.ARABIC) {
        Column(
            Modifier.align(Alignment.Center).fillMaxWidth(0.7f).background(Color(0xFF22293B), RoundedCornerShape(6.dp)).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TvText(w.pairing, size = 10, bold = true)
            Box(Modifier.border(1.5.dp, TvInk.Gold, RoundedCornerShape(4.dp)).padding(horizontal = 10.dp, vertical = 2.dp)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text("482 913", color = TvInk.Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                }
            }
            TvText("•••.•••.•.••:•••••", size = 8, color = TvInk.Text.copy(alpha = 0.6f))
        }
    }
}

/** The display as it should look once installed: the clock and the six prayer tiles. */
@Composable
internal fun TvBoardPicture() {
    TvScreen {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text("12:41", Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp), color = TvInk.Text, fontSize = 28.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء").forEachIndexed { index, name ->
                    val shape = RoundedCornerShape(3.dp)
                    Box(
                        Modifier.weight(1f).background(TvInk.Panel, shape)
                            .then(if (index == 2) Modifier.border(1.5.dp, TvInk.Gold, shape) else Modifier).padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) { TvText(name, size = 8) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Small icons drawn in the app's colour

internal enum class ConnectionIcon { Tv, Wifi, Phone, Router, Hotspot, Code, Check, Switch, File, People, Restart }

@Composable
internal fun DiagramIcon(icon: ConnectionIcon, modifier: Modifier = Modifier.size(24.dp), tint: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier) {
        val unit = size.minDimension / 24f
        val stroke = unit * 1.65f
        fun point(x: Float, y: Float) = Offset(x * unit, y * unit)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, point(x1, y1), point(x2, y2), stroke, StrokeCap.Round)
        fun frame(x: Float, y: Float, width: Float, height: Float, corner: Float = 2f) =
            drawRoundRect(tint, point(x, y), Size(width * unit, height * unit), CornerRadius(corner * unit), style = Stroke(stroke))
        fun arcs(cx: Float, cy: Float, radii: List<Float>, start: Float, sweep: Float) {
            for (radius in radii) {
                drawArc(tint, start, sweep, false, point(cx - radius, cy - radius),
                    Size(2f * radius * unit, 2f * radius * unit), style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        when (icon) {
            ConnectionIcon.Tv -> {
                frame(2f, 4f, 20f, 13f)
                line(12f, 17f, 12f, 21f)
                line(8f, 21f, 16f, 21f)
            }
            ConnectionIcon.Phone -> {
                frame(6f, 2f, 12f, 20f)
                line(10f, 18.5f, 14f, 18.5f)
            }
            ConnectionIcon.Wifi -> {
                arcs(12f, 17f, listOf(10f, 6f, 2f), 225f, 90f)
                drawCircle(tint, unit, point(12f, 19f))
            }
            ConnectionIcon.Router -> {
                frame(2f, 12f, 20f, 8f, 3f)
                line(7f, 12f, 7f, 5f)
                line(17f, 12f, 17f, 5f)
                drawCircle(tint, unit, point(7f, 16f))
                drawCircle(tint, unit, point(11f, 16f))
            }
            ConnectionIcon.Hotspot -> {
                frame(13f, 3f, 9f, 18f, 2.5f)
                arcs(12f, 12f, listOf(4f, 8f), 135f, 90f)
            }
            ConnectionIcon.Code -> {
                for ((x, y) in listOf(3f to 3f, 14f to 3f, 3f to 14f)) frame(x, y, 7f, 7f, 1f)
                drawRect(tint, point(15f, 15f), Size(3f * unit, 3f * unit))
                drawRect(tint, point(19f, 19f), Size(2f * unit, 2f * unit))
            }
            ConnectionIcon.Check -> {
                line(4f, 12f, 9f, 17f)
                line(9f, 17f, 20f, 6f)
            }
            ConnectionIcon.Switch -> {
                drawRoundRect(tint, point(2f, 6f), Size(20f * unit, 12f * unit), CornerRadius(6f * unit), style = Stroke(stroke))
                drawCircle(tint, 3.5f * unit, point(16f, 12f))
            }
            ConnectionIcon.File -> {
                frame(5f, 2f, 14f, 20f)
                line(9f, 9f, 15f, 9f)
                line(9f, 14f, 15f, 14f)
            }
            ConnectionIcon.People -> {
                drawCircle(tint, 3.2f * unit, point(9f, 8f), style = Stroke(stroke))
                drawArc(tint, 180f, 180f, false, point(3f, 14f), Size(12f * unit, 10f * unit), style = Stroke(stroke))
                drawCircle(tint, 2.6f * unit, point(17f, 9f), style = Stroke(stroke))
                drawArc(tint, 200f, 140f, false, point(13f, 15f), Size(9f * unit, 8f * unit), style = Stroke(stroke))
            }
            ConnectionIcon.Restart -> {
                drawArc(tint, 300f, 300f, false, point(4f, 4f), Size(16f * unit, 16f * unit), style = Stroke(stroke, cap = StrokeCap.Round))
                line(18f, 3f, 18f, 8f)
                line(18f, 8f, 13f, 8f)
            }
        }
    }
}

@Composable
internal fun IconBadge(icon: ConnectionIcon, modifier: Modifier = Modifier, size: Int = 44) {
    Box(
        modifier.size(size.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) { DiagramIcon(icon, Modifier.size((size * 0.55f).dp)) }
}
