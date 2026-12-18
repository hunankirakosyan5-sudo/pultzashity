package am.implanttrip.pultzashity

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager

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
