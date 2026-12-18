package am.implanttrip.pultzashity

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { App() } }
    }
}

private const val PREFS = "pult_prefs"

@Composable
fun App() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var done by remember { mutableStateOf(prefs.getStringSet("done", emptySet())!!.toSet()) }
    var profile by remember { mutableStateOf(prefs.getString("profile", "doctor") ?: "doctor") }
    var tab by remember { mutableIntStateOf(0) }

    fun toggle(id: String) {
        val n = if (id in done) done - id else done + id
        done = n
        prefs.edit().putStringSet("done", n).apply()
    }

    fun chooseProfile(p: String) {
        profile = p
        prefs.edit().putString("profile", p).apply()
    }

    val tabs = listOf(
        "🏠" to R.string.tab_home,
        "🔍" to R.string.tab_audit,
        "🧭" to R.string.tab_helper,
        "👤" to R.string.tab_profiles,
        "ℹ" to R.string.tab_about
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text(t.first, fontSize = 20.sp) },
                        label = {
                            Text(stringResource(t.second), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    )
                }
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                0 -> HomeScreen(profile, done) { toggle(it) }
                1 -> AuditScreen()
                2 -> HelperScreen(done) { toggle(it) }
                3 -> ProfilesScreen(profile) { chooseProfile(it) }
                else -> AboutScreen()
            }
        }
    }
}

@Composable
fun Title(text: String) {
    Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
fun profileName(profile: String): String =
    stringResource(if (profile == "max") R.string.profile_max else R.string.profile_doctor)

@Composable
fun HomeScreen(profile: String, done: Set<String>, onToggle: (String) -> Unit) {
    val steps = stepsFor(profile)
    val count = steps.count { it.id in done }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item {
            Title(stringResource(R.string.home_title))
            Text(stringResource(R.string.home_profile, profileName(profile)))
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { if (steps.isEmpty()) 0f else count.toFloat() / steps.size },
                modifier = Modifier.fillMaxWidth().height(8.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.home_progress, count, steps.size), fontWeight = FontWeight.Medium)
            if (count == steps.size && steps.isNotEmpty()) {
                Text(stringResource(R.string.home_all_done))
            }
            Spacer(Modifier.height(8.dp))
        }
        items(steps, key = { it.id }) { s ->
            Row(
                Modifier.fillMaxWidth().clickable { onToggle(s.id) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = s.id in done, onCheckedChange = { onToggle(s.id) })
                Column(Modifier.weight(1f)) {
                    Text(stringResource(s.title), fontWeight = FontWeight.Medium)
                    Text(stringResource(s.hint), fontSize = 13.sp)
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
fun AuditScreen() {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppRow>?>(null) }
    var onlyUser by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.Default) {
            try {
                loadApps(ctx.packageManager, ctx.packageName)
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    val names = listOf(
        stringResource(R.string.perm_camera),
        stringResource(R.string.perm_mic),
        stringResource(R.string.perm_location)
    )
    val granted = stringResource(R.string.audit_granted, "%s")
    val requested = stringResource(R.string.audit_requested, "%s")

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Title(stringResource(R.string.audit_title))
        Text(stringResource(R.string.audit_desc), fontSize = 13.sp)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.audit_only_user), Modifier.weight(1f))
            Switch(checked = onlyUser, onCheckedChange = { onlyUser = it })
        }
        val list = apps
        if (list == null) {
            Text(stringResource(R.string.audit_loading))
        } else {
            val shown = if (onlyUser) list.filter { !it.system } else list
            if (shown.isEmpty()) Text(stringResource(R.string.audit_none))
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { it.pkg }) { a ->
                    Column(
                        Modifier.fillMaxWidth().clickable { openAppSettings(ctx, a.pkg) }.padding(vertical = 8.dp)
                    ) {
                        Text(a.label, fontWeight = FontWeight.Medium)
                        if (a.granted.isNotEmpty()) {
                            Text(granted.replace("%s", a.granted.sorted().joinToString(", ") { names[it] }), fontSize = 13.sp)
                        }
                        val notGranted = a.requested - a.granted
                        if (notGranted.isNotEmpty()) {
                            Text(requested.replace("%s", notGranted.sorted().joinToString(", ") { names[it] }), fontSize = 13.sp)
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun HelperScreen(done: Set<String>, onToggle: (String) -> Unit) {
    val ctx = LocalContext.current
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Title(stringResource(R.string.helper_title))
            Text(stringResource(R.string.helper_desc), fontSize = 13.sp)
        }
        items(ALL_STEPS, key = { it.id }) { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(stringResource(s.title), fontWeight = FontWeight.Bold)
                    Text(stringResource(s.hint), fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { openStep(ctx, s) }) { Text(stringResource(R.string.helper_open)) }
                        Spacer(Modifier.weight(1f))
                        Checkbox(checked = s.id in done, onCheckedChange = { onToggle(s.id) })
                        Text(stringResource(R.string.helper_done))
                    }
                }
            }
        }
    }
}

@Composable
fun ProfilesScreen(profile: String, onChoose: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Title(stringResource(R.string.profiles_title))
        ProfileCard("doctor", R.string.profile_doctor, R.string.profile_doctor_desc, profile, onChoose)
        ProfileCard("max", R.string.profile_max, R.string.profile_max_desc, profile, onChoose)
    }
}

@Composable
fun ProfileCard(id: String, name: Int, desc: Int, current: String, onChoose: (String) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(stringResource(name), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(stringResource(desc), fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
            Text(stringResource(R.string.profile_steps, stepsFor(id).size), fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            if (current == id) {
                OutlinedButton(onClick = {}, enabled = false) { Text(stringResource(R.string.profile_selected)) }
            } else {
                Button(onClick = { onChoose(id) }) { Text(stringResource(R.string.profile_choose)) }
            }
        }
    }
}

@Composable
fun AboutScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Title(stringResource(R.string.about_title))
        Text(stringResource(R.string.about_text))
    }
}
