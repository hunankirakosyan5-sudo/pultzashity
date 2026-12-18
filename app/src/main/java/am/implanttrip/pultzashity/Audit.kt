package am.implanttrip.pultzashity

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.provider.Settings

/** Категории: 0 камера, 1 микрофон, 2 геолокация. */
data class AppRow(
    val pkg: String,
    val label: String,
    val requested: Set<Int>,
    val granted: Set<Int>,
    val system: Boolean
)

@Suppress("DEPRECATION")
fun loadApps(pm: PackageManager, selfPkg: String): List<AppRow> {
    val result = ArrayList<AppRow>()
    val packages: List<PackageInfo> = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
    for (pi in packages) {
        if (pi.packageName == selfPkg) continue
        val perms = pi.requestedPermissions ?: continue
        val flags = pi.requestedPermissionsFlags
        val req = HashSet<Int>()
        val gr = HashSet<Int>()
        for (idx in perms.indices) {
            val cat = when (perms[idx]) {
                "android.permission.CAMERA" -> 0
                "android.permission.RECORD_AUDIO" -> 1
                "android.permission.ACCESS_FINE_LOCATION",
                "android.permission.ACCESS_COARSE_LOCATION" -> 2
                else -> -1
            }
            if (cat < 0) continue
            req.add(cat)
            val f = if (flags != null && idx < flags.size) flags[idx] else 0
            if (f and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0) gr.add(cat)
        }
        if (req.isEmpty()) continue
        val ai = pi.applicationInfo
        val label = ai?.loadLabel(pm)?.toString() ?: pi.packageName
        val system = ai != null && (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        result.add(AppRow(pi.packageName, label, req, gr, system))
    }
    return result.sortedWith(
        compareByDescending<AppRow> { it.granted.size }.thenBy { it.label.lowercase() }
    )
}

/** Виды особых прав: 0 специальные возможности, 1 чтение уведомлений, 2 администратор устройства. */
data class SpecialRow(val pkg: String, val label: String, val kind: Int)

@Suppress("DEPRECATION")
fun loadSpecial(ctx: Context): List<SpecialRow> {
    val res = ArrayList<SpecialRow>()
    val pm = ctx.packageManager
    fun add(pkg: String, kind: Int) {
        if (pkg == ctx.packageName) return
        val label = try {
            pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString()
        } catch (e: Exception) {
            pkg
        }
        res.add(SpecialRow(pkg, label, kind))
    }
    fun parse(list: String?, kind: Int) {
        if (list.isNullOrEmpty()) return
        for (c in list.split(":")) {
            val p = ComponentName.unflattenFromString(c)?.packageName
            if (p != null) add(p, kind)
        }
    }
    try {
        parse(Settings.Secure.getString(ctx.contentResolver, "enabled_accessibility_services"), 0)
        parse(Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners"), 1)
    } catch (e: Exception) {
        // пропускаем
    }
    try {
        val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        dpm.activeAdmins?.forEach { add(it.packageName, 2) }
    } catch (e: Exception) {
        // пропускаем
    }
    return res.sortedBy { it.label.lowercase() }
}
