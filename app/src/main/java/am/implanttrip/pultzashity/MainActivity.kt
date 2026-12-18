package am.implanttrip.pultzashity

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Увеличивается при возврате в приложение: так статусы настроек обновляются после смены переключателей. */
private var resumeTick by mutableIntStateOf(0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Без скриншотов и без превью в списке недавних программ
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        setContent { MaterialTheme { App() } }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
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
        "🔒" to R.string.tab_vault,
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
                            Text(stringResource(t.second), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                4 -> VaultScreen()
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
fun rememberStates(): Map<String, Boolean?> {
    val ctx = LocalContext.current
    val tick = resumeTick
    return remember(tick) { ALL_STEPS.associate { it.id to autoState(ctx, it.id) } }
}

@Composable
fun StatusText(auto: Boolean?) {
    val res = when (auto) {
        true -> R.string.status_ok
        false -> R.string.status_bad
        null -> R.string.status_manual
    }
    val color = when (auto) {
        true -> Color(0xFF2E7D32)
        false -> Color(0xFFC62828)
        null -> Color(0xFF616161)
    }
    Text(stringResource(res), fontSize = 12.sp, color = color)
}

@Composable
fun HomeScreen(profile: String, done: Set<String>, onToggle: (String) -> Unit) {
    val steps = stepsFor(profile)
    val states = rememberStates()
    val count = steps.count { (states[it.id] ?: (it.id in done)) }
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
            Text(stringResource(R.string.home_auto_note), fontSize = 12.sp)
            if (count == steps.size && steps.isNotEmpty()) {
                Text(stringResource(R.string.home_all_done))
            }
            Spacer(Modifier.height(8.dp))
        }
        items(steps, key = { it.id }) { s ->
            val auto = states[s.id]
            Row(
                Modifier.fillMaxWidth().clickable(enabled = auto == null) { onToggle(s.id) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = auto ?: (s.id in done),
                    onCheckedChange = if (auto == null) ({ _: Boolean -> onToggle(s.id) }) else null
                )
                Column(Modifier.weight(1f)) {
                    Text(stringResource(s.title), fontWeight = FontWeight.Medium)
                    Text(stringResource(s.hint), fontSize = 13.sp)
                    StatusText(auto)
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
    var special by remember { mutableStateOf<List<SpecialRow>?>(null) }
    var onlyUser by remember { mutableStateOf(true) }
    val tick = resumeTick

    LaunchedEffect(tick) {
        val loaded = withContext(Dispatchers.Default) {
            try {
                loadApps(ctx.packageManager, ctx.packageName)
            } catch (e: Exception) {
                emptyList()
            }
        }
        val loadedSpecial = withContext(Dispatchers.Default) {
            try {
                loadSpecial(ctx)
            } catch (e: Exception) {
                emptyList()
            }
        }
        apps = loaded
        special = loadedSpecial
    }

    val names = listOf(
        stringResource(R.string.perm_camera),
        stringResource(R.string.perm_mic),
        stringResource(R.string.perm_location)
    )
    val kinds = listOf(
        stringResource(R.string.special_acc),
        stringResource(R.string.special_ntf),
        stringResource(R.string.special_admin)
    )
    val granted = stringResource(R.string.audit_granted, "%s")
    val requested = stringResource(R.string.audit_requested, "%s")

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Title(stringResource(R.string.audit_title))
        val list = apps
        val spec = special
        if (list == null || spec == null) {
            Text(stringResource(R.string.audit_loading))
        } else {
            val shown = if (onlyUser) list.filter { !it.system } else list
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Text(stringResource(R.string.audit_special_title), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(stringResource(R.string.audit_special_desc), fontSize = 13.sp)
                    if (spec.isEmpty()) Text(stringResource(R.string.audit_special_none), modifier = Modifier.padding(top = 8.dp))
                }
                items(spec, key = { it.pkg + "#" + it.kind }) { r ->
                    Column(
                        Modifier.fillMaxWidth().clickable { openAppSettings(ctx, r.pkg) }.padding(vertical = 8.dp)
                    ) {
                        Text(r.label, fontWeight = FontWeight.Medium)
                        Text(kinds[r.kind], fontSize = 13.sp)
                    }
                    HorizontalDivider()
                }
                item {
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.audit_perm_title), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(stringResource(R.string.audit_desc), fontSize = 13.sp)
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.audit_only_user), Modifier.weight(1f))
                        Switch(checked = onlyUser, onCheckedChange = { onlyUser = it })
                    }
                    if (shown.isEmpty()) Text(stringResource(R.string.audit_none))
                }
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
    val states = rememberStates()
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
                    val auto = states[s.id]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { openStep(ctx, s) }) { Text(stringResource(R.string.helper_open)) }
                        Spacer(Modifier.weight(1f))
                        if (auto == null) {
                            Checkbox(checked = s.id in done, onCheckedChange = { onToggle(s.id) })
                            Text(stringResource(R.string.helper_done))
                        }
                    }
                    StatusText(auto)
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

@Composable
fun VaultScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var exists by remember { mutableStateOf(Vault.exists(ctx)) }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf<List<Note>?>(null) }
    var newTitle by remember { mutableStateOf("") }
    var newText by remember { mutableStateOf("") }

    fun persist(list: List<Note>) {
        val p = pass.toCharArray()
        notes = list
        scope.launch { withContext(Dispatchers.Default) { Vault.save(ctx, p, list) } }
    }

    val current = notes
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Title(stringResource(R.string.vault_title))
        if (current == null) {
            Text(stringResource(R.string.vault_desc), fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = pass,
                onValueChange = { pass = it; error = false },
                label = { Text(stringResource(R.string.vault_password)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )
            if (!exists) Text(stringResource(R.string.vault_warn), fontSize = 13.sp)
            if (error) {
                Text(
                    stringResource(if (exists) R.string.vault_wrong else R.string.vault_short),
                    color = Color(0xFFC62828)
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                enabled = !busy,
                onClick = {
                    val p = pass.toCharArray()
                    if (!exists && p.size < 6) {
                        error = true
                    } else {
                        busy = true
                        scope.launch {
                            val result: List<Note>? = withContext(Dispatchers.Default) {
                                if (exists) {
                                    Vault.open(ctx, p)
                                } else {
                                    Vault.save(ctx, p, emptyList())
                                    emptyList<Note>()
                                }
                            }
                            busy = false
                            if (result == null) {
                                error = true
                            } else {
                                exists = true
                                notes = result
                            }
                        }
                    }
                }
            ) { Text(stringResource(if (exists) R.string.vault_unlock else R.string.vault_create)) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.vault_notes_count, current.size), Modifier.weight(1f))
                OutlinedButton(onClick = { notes = null; pass = "" }) { Text(stringResource(R.string.vault_lock)) }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newTitle,
                onValueChange = { newTitle = it },
                label = { Text(stringResource(R.string.vault_note_title)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = newText,
                onValueChange = { newText = it },
                label = { Text(stringResource(R.string.vault_note_text)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                enabled = newTitle.isNotBlank() || newText.isNotBlank(),
                onClick = {
                    persist(current + Note(newTitle.trim(), newText.trim()))
                    newTitle = ""
                    newText = ""
                }
            ) { Text(stringResource(R.string.vault_add)) }
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(current.size) { i ->
                    val n = current[i]
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            if (n.title.isNotEmpty()) Text(n.title, fontWeight = FontWeight.Bold)
                            if (n.text.isNotEmpty()) Text(n.text)
                            OutlinedButton(
                                onClick = { persist(current.filterIndexed { j, _ -> j != i }) }
                            ) { Text(stringResource(R.string.vault_delete)) }
                        }
                    }
                }
            }
        }
    }
}
