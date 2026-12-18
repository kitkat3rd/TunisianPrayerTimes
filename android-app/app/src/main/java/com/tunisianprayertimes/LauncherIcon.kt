package com.tunisianprayertimes

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.tunisianprayertimes.quran.audio.QuranAutoBrowserService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Each logo colour has a phone launcher alias and an Android Auto media browser entry. */
internal enum class LauncherIcon(
    private val alias: String,
    private val browserService: Class<out QuranAutoBrowserService>,
    @param:DrawableRes val foreground: Int,
    @param:StringRes val label: Int,
) {
    Teal(
        "LauncherTeal", QuranAutoBrowserService::class.java,
        R.drawable.ic_launcher_foreground, R.string.launcher_icon_teal,
    ),
    Blue(
        "LauncherBlue", QuranAutoBrowserService.Blue::class.java,
        R.drawable.ic_launcher_blue_foreground, R.string.launcher_icon_blue,
    ),
    Rose(
        "LauncherRose", QuranAutoBrowserService.Rose::class.java,
        R.drawable.ic_launcher_rose_foreground, R.string.launcher_icon_rose,
    ),
    Lilac(
        "LauncherLilac", QuranAutoBrowserService.Lilac::class.java,
        R.drawable.ic_launcher_lilac_foreground, R.string.launcher_icon_lilac,
    );

    /** The package differs between builds (.dev); the class name does not. */
    fun component(context: Context) =
        ComponentName(context.packageName, MainActivity::class.java.name.replaceAfterLast('.', alias))

    fun androidAutoComponent(context: Context) = ComponentName(context, browserService)

    companion object {
        private val revision = MutableStateFlow(0)
        val changes = revision.asStateFlow()

        /** The manifest turns [Teal] on, so another colour is the chosen one only after [choose] turned it on. */
        fun current(context: Context): LauncherIcon = entries.firstOrNull {
            it != Teal && context.packageManager.getComponentEnabledSetting(it.component(context)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: Teal

        fun choose(context: Context, icon: LauncherIcon) {
            if (icon == current(context)) return
            // The chosen entry goes on before the others go off, so the launcher always has one to show.
            for (entry in listOf(icon) + (entries - icon)) {
                context.packageManager.setComponentEnabledSetting(
                    entry.component(context),
                    if (entry == icon) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            // The long-press shortcuts belong to one launcher entry: move them to the new one.
            LauncherShortcuts.refresh(context)
            revision.update { it + 1 }
            syncAndroidAutoIcon(context)
        }

        fun syncAndroidAutoIcon(context: Context) {
            val packages = context.packageManager
            val selected = current(context)
            val updates = (listOf(selected) + (entries - selected)).mapNotNull { entry ->
                val component = entry.androidAutoComponent(context)
                val shouldBeEnabled = entry == selected
                val enabled = when (packages.getComponentEnabledSetting(component)) {
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> entry == Teal
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                    else -> false
                }
                val targetState = if (shouldBeEnabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                if (enabled == shouldBeEnabled) null else component to targetState
            }
            // Changing the browse endpoint during projection can disconnect the car's media client.
            if (updates.isEmpty() || AndroidAutoConnection.isProjected(context)) return
            if (Build.VERSION.SDK_INT >= 33) {
                packages.setComponentEnabledSettings(updates.map { (component, state) ->
                    PackageManager.ComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
                })
            } else {
                for ((component, state) in updates) {
                    packages.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
                }
            }
        }
    }
}
