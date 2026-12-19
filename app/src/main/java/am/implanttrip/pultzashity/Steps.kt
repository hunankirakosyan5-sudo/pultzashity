package am.implanttrip.pultzashity

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.StringRes

data class Step(
    val id: String,
    @StringRes val title: Int,
    @StringRes val hint: Int,
    val inDoctor: Boolean,
    val intents: List<Intent>
)

private fun gms(cls: String) = Intent().setComponent(ComponentName("com.google.android.gms", cls))

val ALL_STEPS: List<Step> = listOf(
    Step("lockntf", R.string.step_lockntf_t, R.string.step_lockntf_h, true,
        listOf(Intent("android.settings.NOTIFICATION_SETTINGS"))),
    Step("loc", R.string.step_loc_t, R.string.step_loc_h, true,
        listOf(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))),
    Step("scan", R.string.step_scan_t, R.string.step_scan_h, false,
        listOf(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))),
    Step("ads", R.string.step_ads_t, R.string.step_ads_h, false,
        listOf(
            Intent("com.google.android.gms.settings.ADS_PRIVACY"),
            Intent(Settings.ACTION_PRIVACY_SETTINGS)
        )),
    Step("unk", R.string.step_unk_t, R.string.step_unk_h, true,
        listOf(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES))),
    Step("upd", R.string.step_upd_t, R.string.step_upd_h, true,
        listOf(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.android.vending")))),
    Step("bak", R.string.step_bak_t, R.string.step_bak_h, true,
        listOf(
            gms("com.google.android.gms.backup.component.BackupOrRestoreSettingsActivity"),
            Intent(Settings.ACTION_PRIVACY_SETTINGS)
        )),
    Step("find", R.string.step_find_t, R.string.step_find_h, true,
        listOf(
            gms("com.google.android.gms.mdm.settings.FindMyDeviceSettingsActivity"),
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        )),
    Step("dev", R.string.step_dev_t, R.string.step_dev_h, false,
        listOf(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
        )),
    Step("famlink", R.string.step_famlink_t, R.string.step_famlink_h, false,
        listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.kids.familylink")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://families.google.com/familylink"))
        )),
    Step("speed", R.string.step_speed_t, R.string.step_speed_h, true,
        listOf(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)))
)

fun stepsFor(profile: String): List<Step> =
    if (profile == "max") ALL_STEPS else ALL_STEPS.filter { it.inDoctor }

/** Пробует открыть экраны по очереди; если ни один не открылся — общие настройки. */
fun openStep(ctx: Context, step: Step) {
    if (step.id == "speed") {
        val launch = try { ctx.packageManager.getLaunchIntentForPackage("com.samsung.android.lool") } catch (e: Exception) { null }
        if (launch != null) {
            try {
                ctx.startActivity(launch)
                return
            } catch (e: Exception) {
                // пробуем общий вариант ниже
            }
        }
    }
    for (i in step.intents) {
        try {
            ctx.startActivity(Intent(i))
            return
        } catch (e: Exception) {
            // пробуем следующий вариант
        }
    }
    try {
        ctx.startActivity(Intent(Settings.ACTION_SETTINGS))
        Toast.makeText(ctx, R.string.helper_fallback, Toast.LENGTH_LONG).show()
    } catch (e: Exception) {
        // нечего делать
    }
}

fun openAppSettings(ctx: Context, pkg: String) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
        )
    } catch (e: Exception) {
        // нечего делать
    }
}

private fun gInt(ctx: Context, key: String): Int? =
    try { Settings.Global.getInt(ctx.contentResolver, key) } catch (e: Exception) { null }

private fun sInt(ctx: Context, key: String): Int? =
    try { Settings.Secure.getInt(ctx.contentResolver, key) } catch (e: Exception) { null }

/** true = в порядке, false = нужно изменить, null = автоматически проверить нельзя. */
fun autoState(ctx: Context, id: String): Boolean? = try {
    when (id) {
        "dev" -> {
            val adb = gInt(ctx, Settings.Global.ADB_ENABLED) ?: 0
            val dev = gInt(ctx, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) ?: 0
            adb == 0 && dev == 0
        }
        "scan" -> {
            val w = gInt(ctx, "wifi_scan_always_enabled")
            val b = gInt(ctx, "ble_scan_always_enabled")
            if (w == null && b == null) null else (w ?: 0) == 0 && (b ?: 0) == 0
        }
        "lockntf" -> {
            val a = sInt(ctx, "lock_screen_show_notifications")
            val p = sInt(ctx, "lock_screen_allow_private_notifications")
            if (a == null && p == null) null else (a == 0 || p == 0)
        }
        "speed" -> {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            if (total <= 0) null else (stat.availableBytes.toDouble() / total) > 0.12
        }
        else -> null
    }
} catch (e: Exception) {
    null
}
