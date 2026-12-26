package com.spacex.gamespace

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

private val Bg = Color(0xFF090B10)
private val Panel = Color(0xFF151923)
private val Accent = Color(0xFF54E0B5)
private val Muted = Color(0xFF929BAA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SpaceXApp() }
    }
}

@Composable
fun SpaceXApp() {
    val context = LocalContext.current
    var page by remember { mutableStateOf("Home") }
    var shizukuState by remember { mutableStateOf(shizukuStatus()) }
    var output by remember { mutableStateOf("Ready") }
    var telemetry by remember { mutableStateOf("No telemetry collected yet.") }
    var telemetryLoading by remember { mutableStateOf(false) }
    var nativeReport by remember { mutableStateOf("Native libraries have not been loaded in this process.") }
    var nativeLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val compatibility = remember { detectCompatibility(context) }
    var aiTriggerActive by remember { mutableStateOf(false) }
    var aiTriggerResult by remember { mutableStateOf("AI visual detector belum dijalankan.") }
    DisposableEffect(context) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: Intent?) {
                if (intent?.action == AiTriggerService.ACTION_RESULT) {
                    aiTriggerResult = intent.getStringExtra(AiTriggerService.EXTRA_MESSAGE) ?: "No detector result"
                    aiTriggerActive = intent.getBooleanExtra(AiTriggerService.EXTRA_ACTIVE, true)
                }
            }
        }
        val filter = android.content.IntentFilter(AiTriggerService.ACTION_RESULT)
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") context.registerReceiver(receiver, filter)
        onDispose { try { context.unregisterReceiver(receiver) } catch (_: Exception) {} }
    }
    var selectedMode by remember { mutableStateOf("Balanced") }
    var selectedPanel by remember { mutableStateOf("Energy Cube") }
    var fpsOverlay by remember { mutableStateOf(false) }
    var crosshair by remember { mutableStateOf(false) }
    var gameQuery by remember { mutableStateOf("") }
    var fpsPackage by remember { mutableStateOf("") }
    var fpsResult by remember { mutableStateOf("Belum diukur. Pilih package game lalu ukur saat game berjalan.") }
    var fpsLoading by remember { mutableStateOf(false) }
    var macroX by remember { mutableStateOf("540") }
    var macroY by remember { mutableStateOf("960") }
    var macroDelay by remember { mutableStateOf("500") }
    var macroSteps by remember { mutableStateOf(listOf<MacroStep>()) }
    var macroRunning by remember { mutableStateOf(false) }
    var macroResult by remember { mutableStateOf("Belum ada macro.") }
    val aiCaptureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            val start = Intent(context, AiTriggerService::class.java).apply {
                action = AiTriggerService.ACTION_START
                putExtra(AiTriggerService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(AiTriggerService.EXTRA_DATA, result.data)
            }
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(start) else context.startService(start)
            aiTriggerActive = true
            aiTriggerResult = "Screen capture aktif. ML Kit sedang mendeteksi objek visual."
        } else {
            aiTriggerActive = false
            aiTriggerResult = "Izin screen capture dibatalkan."
        }
    }
    val apps = remember {
        context.packageManager.getInstalledApplications(0)
            .filter { context.packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { context.packageManager.getApplicationLabel(it).toString().lowercase() }
    }
    val filtered = apps.filter {
        context.packageManager.getApplicationLabel(it).toString().contains(gameQuery, true)
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Panel) {
                listOf("Home", "Games", "Tools", "Settings").forEach { item ->
                    NavigationBarItem(
                        selected = page == item,
                        onClick = { page = item },
                        icon = {
                            Icon(when(item) {
                                "Games" -> Icons.Default.SportsEsports
                                "Tools" -> Icons.Default.Tune
                                "Settings" -> Icons.Default.Settings
                                else -> Icons.Default.Home
                            }, null)
                        },
                        label = { Text(item) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Accent, selectedTextColor = Accent,
                            indicatorColor = Accent.copy(alpha = .13f),
                            unselectedIconColor = Muted, unselectedTextColor = Muted
                        )
                    )
                }
            }
        }) { padding ->
            val scrollState = rememberScrollState()
            Column(Modifier.fillMaxSize().padding(padding).then(if (page == "Games") Modifier else Modifier.verticalScroll(scrollState)).padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("SPACEX", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        Text("GAME EXPERIENCE CENTER", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                    }
                    Surface(color = Accent.copy(alpha = .12f), shape = RoundedCornerShape(20.dp)) {
                        Text("SHIZUKU", color = Accent, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(18.dp))
                when(page) {
                    "Home" -> {
                        SectionTitle("Adaptive device profile")
                        CardBlock {
                            Text("Android ${compatibility.androidVersion} · API ${compatibility.apiLevel}", color = Accent, fontWeight = FontWeight.Bold)
                            Text("ABI: ${compatibility.abi}", color = Muted, fontSize = 12.sp)
                            Text("Shizuku: $shizukuState", color = Muted, fontSize = 12.sp)
                            Text("Refresh rate: ${compatibility.refreshRate} Hz", color = Muted, fontSize = 12.sp)
                            Text("Game Mode API: ${if (compatibility.gameModeApi) "Available" else "Not exposed"}", color = Muted, fontSize = 12.sp)
                            Text("Overlay capability: ${if (compatibility.overlayCapable) "Available (permission required)" else "Unavailable"}", color = Muted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        SectionTitle("System status")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("ACCESS", shizukuState, Modifier.weight(1f))
                            MetricCard("MODE", selectedMode, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(12.dp))
                        CardBlock {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Shizuku service", fontWeight = FontWeight.Bold)
                                    Text("ADB-level access provider", color = Muted, fontSize = 12.sp)
                                }
                                Button(onClick = {
                                    shizukuState = shizukuStatus()
                                    if (shizukuState != "Granted") {
                                        try { Shizuku.requestPermission(731) }
                                        catch (_: Exception) { output = "Open Shizuku and start its service first." }
                                    }
                                }, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)) {
                                    Text(if(shizukuState == "Granted") "Refresh" else "Connect")
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        SectionTitle("Live device telemetry")
                        CardBlock {
                            Text("Read live system data through Shizuku shell. Values depend on what the device exposes to the shell UID.", color = Muted, fontSize = 11.sp)
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    telemetryLoading = true
                                    scope.launch {
                                        telemetry = withContext(Dispatchers.IO) { readDeviceTelemetry() }
                                        telemetryLoading = false
                                    }
                                },
                                enabled = !telemetryLoading && shizukuState == "Granted",
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)
                            ) { Text(if (telemetryLoading) "Reading…" else "Read live telemetry") }
                            Spacer(Modifier.height(8.dp))
                            Text(telemetry, color = Muted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        SectionTitle("Quick performance")
                        CardBlock {
                            OutlinedTextField(value = fpsPackage, onValueChange = { fpsPackage = it.filter { ch -> ch.isLetterOrDigit() || ch == '.' || ch == '_' } }, label = { Text("Package game") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            listOf("Eco", "Balanced", "Performance").forEach { mode ->
                                Row(Modifier.fillMaxWidth().clickable { selectedMode = mode }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(mode, Modifier.weight(1f))
                                    RadioButton(selected = selectedMode == mode, onClick = { selectedMode = mode }, colors = RadioButtonDefaults.colors(selectedColor = Accent))
                                }
                            }
                            Button(onClick = {
                                val pkg = fpsPackage.trim()
                                if (!pkg.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) {
                                    output = "Package game tidak valid."
                                } else {
                                    val mode = when (selectedMode) { "Performance" -> "performance"; "Eco" -> "battery"; else -> "standard" }
                                    scope.launch { output = withContext(Dispatchers.IO) { runShizuku("cmd game mode $mode $pkg") } }
                                }
                            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)) {
                                Text("Apply Android Game Mode")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        SectionTitle("Activity")
                        CardBlock { Text(output, color = Muted, fontSize = 12.sp) }
                    }
                    "Games" -> {
                        SectionTitle("Game library")
                        OutlinedTextField(gameQuery, { gameQuery = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Search installed apps") }, singleLine = true)
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filtered) { app ->
                                val label = context.packageManager.getApplicationLabel(app).toString()
                                CardBlock {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(label, fontWeight = FontWeight.SemiBold)
                                            Text(app.packageName, color = Muted, fontSize = 10.sp)
                                        }
                                        TextButton(onClick = { fpsPackage = app.packageName; page = "Home"; output = "Game dipilih: ${app.packageName}" }) { Text("Select", color = Accent) }
                                        TextButton(onClick = {
                                            context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                                        }) { Text("Launch", color = Accent) }
                                    }
                                }
                            }
                        }
                    }
                    "Tools" -> {
                        SectionTitle("Game tools")
                        CardBlock {
                            Text("In-game panel style", fontWeight = FontWeight.Bold)
                            listOf("Energy Cube", "X Mode", "Compact", "Nostalgia").forEach { name ->
                                Row(Modifier.fillMaxWidth().clickable { selectedPanel = name }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(name, Modifier.weight(1f))
                                    RadioButton(selectedPanel == name, { selectedPanel = name }, colors = RadioButtonDefaults.colors(selectedColor = Accent))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        CardBlock {
                            ToggleRow("Floating status overlay", fpsOverlay) { enabled ->
                                fpsOverlay = enabled
                                if (enabled) {
                                    if (Settings.canDrawOverlays(context)) context.startService(Intent(context, SpaceXOverlayService::class.java).putExtra("mode", "status"))
                                    else {
                                        fpsOverlay = false
                                        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                                        output = "Grant overlay permission, then enable the overlay again."
                                    }
                                } else context.stopService(Intent(context, SpaceXOverlayService::class.java))
                            }
                            ToggleRow("Screen-center crosshair", crosshair) { enabled ->
                                crosshair = enabled
                                if (enabled) {
                                    if (Settings.canDrawOverlays(context)) context.startService(Intent(context, SpaceXOverlayService::class.java).putExtra("mode", "crosshair"))
                                    else {
                                        crosshair = false
                                        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                                        output = "Grant overlay permission, then enable the crosshair again."
                                    }
                                } else if (!fpsOverlay) context.stopService(Intent(context, SpaceXOverlayService::class.java))
                                else context.startService(Intent(context, SpaceXOverlayService::class.java).putExtra("mode", "status"))
                            }
                            Text("These are real Android overlay windows. The status panel is not native game FPS telemetry; the crosshair is a screen overlay, not game-memory modification.", color = Muted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        CardBlock {
                            Text("Game FPS (SurfaceFlinger)", fontWeight = FontWeight.Bold)
                            Text("Mengukur frame present dari layer SurfaceFlinger game yang sedang berjalan. Hasil bergantung pada akses ROM dan layer yang diekspos; ini bukan estimasi refresh rate layar.", color = Muted, fontSize = 11.sp)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = fpsPackage, onValueChange = { fpsPackage = it.filter { ch -> ch.isLetterOrDigit() || ch == '.' || ch == '_' } },
                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                label = { Text("Package game") }, placeholder = { Text("com.example.game") }
                            )
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    fpsLoading = true
                                    scope.launch {
                                        fpsResult = withContext(Dispatchers.IO) { measureSurfaceFlingerFps(fpsPackage) }
                                        fpsLoading = false
                                    }
                                },
                                enabled = !fpsLoading && fpsPackage.contains(".") && shizukuState == "Granted",
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)
                            ) { Text(if (fpsLoading) "Measuring…" else "Measure real game FPS") }
                            Spacer(Modifier.height(6.dp))
                            Text(fpsResult, color = Muted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        CardBlock {
                            Text("Macro (Shizuku input)", fontWeight = FontWeight.Bold)
                            Text("Macro tap sederhana berbasis koordinat layar yang kamu masukkan sendiri. Macro hanya berjalan setelah tombol Play ditekan; bukan perekam sentuhan native dan tidak mengunci target game.", color = Muted, fontSize = 11.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(macroX, { macroX = it.filter(Char::isDigit).take(5) }, modifier = Modifier.weight(1f), label = { Text("X") }, singleLine = true)
                                OutlinedTextField(macroY, { macroY = it.filter(Char::isDigit).take(5) }, modifier = Modifier.weight(1f), label = { Text("Y") }, singleLine = true)
                                OutlinedTextField(macroDelay, { macroDelay = it.filter(Char::isDigit).take(4) }, modifier = Modifier.weight(1f), label = { Text("Delay ms") }, singleLine = true)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    val x = macroX.toIntOrNull(); val y = macroY.toIntOrNull(); val delayMs = macroDelay.toLongOrNull()
                                    if (x != null && y != null && delayMs != null && x <= 10000 && y <= 10000 && delayMs in 50L..10000L && macroSteps.size < 30) {
                                        macroSteps = macroSteps + MacroStep(x, y, delayMs); macroResult = "Step ${macroSteps.size} ditambahkan."
                                    } else macroResult = "Koordinat tidak valid; delay harus 50–10000 ms dan maksimal 30 step."
                                }, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)) { Text("Add tap") }
                                OutlinedButton(onClick = { macroSteps = emptyList(); macroResult = "Macro dikosongkan." }) { Text("Clear") }
                                Button(onClick = {
                                    if (macroSteps.isEmpty()) macroResult = "Tambahkan minimal satu step."
                                    else if (shizukuState != "Granted") macroResult = "Hubungkan Shizuku terlebih dahulu."
                                    else {
                                        macroRunning = true
                                        scope.launch { macroResult = withContext(Dispatchers.IO) { playMacro(macroSteps) }; macroRunning = false }
                                    }
                                }, enabled = !macroRunning && macroSteps.isNotEmpty() && shizukuState == "Granted",
                                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)) { Text(if (macroRunning) "Running…" else "Play") }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Steps: ${macroSteps.size}/30", color = Accent, fontSize = 12.sp)
                            macroSteps.forEachIndexed { index, step -> Text("${index + 1}. tap (${step.x}, ${step.y}) → ${step.delayMs} ms", color = Muted, fontSize = 11.sp) }
                            Text(macroResult, color = Muted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        CardBlock {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("AI Trigger · Live visual detection", fontWeight = FontWeight.Bold)
                                    Text("ML Kit object detection dari screen capture Android", color = Muted, fontSize = 11.sp)
                                }
                                Surface(color = if (aiTriggerActive) Accent.copy(alpha = .16f) else Color.DarkGray, shape = RoundedCornerShape(20.dp)) {
                                    Text(if (aiTriggerActive) "ACTIVE" else "IDLE", color = if (aiTriggerActive) Accent else Muted, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Detektor memproses objek visual pada layar dan melaporkan label serta confidence. Ini bukan model pengenal musuh, tidak melakukan auto-aim/auto-fire, dan tidak mengirim input ke game.", color = Muted, fontSize = 11.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    val manager = context.getSystemService(android.content.Context.MEDIA_PROJECTION_SERVICE) as android.media.projection.MediaProjectionManager
                                    aiCaptureLauncher.launch(manager.createScreenCaptureIntent())
                                }, enabled = !aiTriggerActive, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)) { Text("Start AI Trigger") }
                                OutlinedButton(onClick = {
                                    context.stopService(Intent(context, AiTriggerService::class.java))
                                    aiTriggerActive = false
                                    aiTriggerResult = "AI Trigger dihentikan."
                                }, enabled = aiTriggerActive) { Text("Stop") }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(aiTriggerResult, color = Muted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        CardBlock {
                            Text("Native backend loader", fontWeight = FontWeight.Bold)
                            Text("Loads the packaged non-Zygisk native libraries for the device ABI. Loading confirms linker compatibility only; it does not activate undocumented daemon, touch, macro, overlay, or integrity APIs.", color = Muted, fontSize = 11.sp)
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    nativeLoading = true
                                    scope.launch {
                                        nativeReport = withContext(Dispatchers.IO) { NativeBackend.loadAll() }
                                        nativeLoading = false
                                    }
                                },
                                enabled = !nativeLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)
                            ) { Text(if (nativeLoading) "Loading…" else "Load native libraries") }
                            Spacer(Modifier.height(8.dp))
                            Text(nativeReport, color = Muted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        CardBlock {
                            Text("Display shortcuts", fontWeight = FontWeight.Bold)
                            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }) { Text("Open display settings", color = Accent) }
                            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) }) { Text("Overlay permission", color = Accent) }
                        }
                    }
                    else -> {
                        SectionTitle("Settings")
                        CardBlock {
                            Text("Adaptive compatibility", fontWeight = FontWeight.Bold)
                            Text("Android ${compatibility.androidVersion} (API ${compatibility.apiLevel})", color = Accent)
                            Text("Architecture: ${compatibility.abi}", color = Muted, fontSize = 12.sp)
                            Text("Device profile: ${compatibility.profile}", color = Muted, fontSize = 12.sp)
                            Text("Shizuku access: $shizukuState", color = Muted, fontSize = 12.sp)
                            Text("Game Mode: ${if (compatibility.gameModeApi) "API available" else "command fallback only"}", color = Muted, fontSize = 12.sp)
                            Text("Refresh rate: ${compatibility.refreshRate} Hz", color = Muted, fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("Access mode", fontWeight = FontWeight.Bold)
                            Text("Shizuku only. No Zygisk module, Magisk module, or Zygisk library is packaged.", color = Muted, fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("Selected panel: $selectedPanel")
                            Text("Build: SpaceX 1.2.0", color = Muted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        CardBlock {
                            Text("Permissions", fontWeight = FontWeight.Bold)
                            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text("Usage access", color = Accent) }
                            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Notification access", color = Accent) }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun SectionTitle(text: String) {
    Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
}
@Composable private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, color = Muted, fontSize = 10.sp)
            Text(value, color = Accent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}
@Composable private fun CardBlock(content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), content = content)
    }
}
@Composable private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedThumbColor = Bg, checkedTrackColor = Accent))
    }
}
/** A real, permission-gated Android screen overlay. Does not inject into games. */
class SpaceXOverlayService : android.app.Service() {
    private lateinit var windowManager: android.view.WindowManager
    private var overlay: android.view.View? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        val mode = intent?.getStringExtra("mode") ?: "status"
        removeOverlay()
        windowManager = getSystemService(WINDOW_SERVICE) as android.view.WindowManager
        val label = android.widget.TextView(this).apply {
            text = if (mode == "crosshair") "+" else "SPACEX  •  OVERLAY ACTIVE"
            setTextColor(android.graphics.Color.WHITE)
            textSize = if (mode == "crosshair") 30f else 11f
            gravity = android.view.Gravity.CENTER
            setPadding(12, 8, 12, 8)
            if (mode != "crosshair") setBackgroundColor(0xCC151923.toInt())
        }
        val type = android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val params = android.view.WindowManager.LayoutParams(
            if (mode == "crosshair") 64 else android.view.WindowManager.LayoutParams.WRAP_CONTENT,
            if (mode == "crosshair") 64 else android.view.WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = if (mode == "crosshair") android.view.Gravity.CENTER else android.view.Gravity.TOP or android.view.Gravity.END
            if (mode != "crosshair") { x = 12; y = 80 }
        }
        overlay = label
        try { windowManager.addView(label, params) } catch (_: Throwable) { stopSelf() }
        return START_NOT_STICKY
    }

    private fun removeOverlay() {
        overlay?.let { try { windowManager.removeView(it) } catch (_: Throwable) {} }
        overlay = null
    }

    override fun onDestroy() { removeOverlay(); super.onDestroy() }
}

/**
 * Loads the original non-Zygisk ELF payload in dependency-safe order.
 * JNI methods are deliberately not invoked until their exact descriptors and
 * runtime preconditions can be verified against the original DEX.
 */
private object NativeBackend {
    @Volatile private var cachedReport: String? = null
    private val libraries = listOf(
        "androidx.graphics.path",
        "datastore_shared_counter",
        "gamespace_core",
        "gamespace_daemon",
        "gamespace_touch",
        "zkm_engine",
        "zkmintegrity"
    )

    @Synchronized fun loadAll(): String {
        cachedReport?.let { return it }
        val lines = mutableListOf("ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}")
        var loaded = 0
        for (library in libraries) {
            try {
                System.loadLibrary(library)
                lines += "$library: loaded"
                loaded++
            } catch (error: UnsatisfiedLinkError) {
                lines += "$library: LINK ERROR (${error.message?.take(140) ?: "unknown"})"
            } catch (error: SecurityException) {
                lines += "$library: BLOCKED (${error.message?.take(140) ?: "security policy"})"
            } catch (error: Throwable) {
                lines += "$library: ERROR (${error.javaClass.simpleName}: ${error.message?.take(100) ?: "unknown"})"
            }
        }
        lines += "Loaded $loaded/${libraries.size} libraries."
        lines += "JNI entry points are present in the payload, but undocumented methods were not called."
        return lines.joinToString("\n").also { cachedReport = it }
    }
}

private data class MacroStep(val x: Int, val y: Int, val delayMs: Long)

private fun playMacro(steps: List<MacroStep>): String {
    if (steps.isEmpty()) return "Macro kosong."
    val script = buildString {
        append("set -e\n")
        steps.forEach { step ->
            append("input tap ${step.x} ${step.y}\n")
            append("sleep ${"%.3f".format(java.util.Locale.US, step.delayMs / 1000.0)}\n")
        }
        append("echo MACRO_COMPLETE")
    }
    return runShizuku(script)
}

private fun measureSurfaceFlingerFps(packageName: String): String {
    val pkg = packageName.trim()
    if (!pkg.matches(Regex("[A-Za-z0-9_.]+")) || !pkg.contains(".")) return "Package name tidak valid."
    val layerOutput = runShizuku("dumpsys SurfaceFlinger --list | grep -F '$pkg' | head -n 1")
    val layer = layerOutput.substringAfter("exit=0\n", "").lineSequence().firstOrNull()?.trim().orEmpty()
    if (layer.isBlank() || layer.startsWith("exit=")) return "Layer game tidak ditemukan. Buka game terlebih dahulu; beberapa ROM menyembunyikan nama layer dari shell."
    val sample = runShizuku("dumpsys SurfaceFlinger --latency-clear '$layer'; sleep 2; dumpsys SurfaceFlinger --latency '$layer'")
    if (!sample.startsWith("exit=0")) return "SurfaceFlinger tidak dapat dibaca: ${sample.take(220)}"
    val rows = sample.substringAfter('\n', "").lines().drop(1)
    val timestamps = rows.mapNotNull { line ->
        val cols = line.trim().split(Regex("\\s+"))
        if (cols.size < 2) null else cols[1].toLongOrNull()?.takeIf { it > 0L }
    }.distinct()
    if (timestamps.size < 3) return "Data frame tidak cukup (${timestamps.size}). Pastikan game sedang aktif dan layer dapat diakses."
    val fps = timestamps.size / 2.0
    return "Layer: ${layer.take(110)}\nFPS terukur: ${"%.1f".format(java.util.Locale.US, fps)}\nSampel: ${timestamps.size} frame / 2 detik. Nilai dapat berbeda antar-ROM."
}

private fun shizukuStatus(): String = try {
    if (!Shizuku.pingBinder()) "Not running"
    else if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) "Granted"
    else "Permission needed"
} catch (_: Throwable) { "Not running" }

private fun readDeviceTelemetry(): String {
    val script = """
        echo '=== CPU ==='
        printf 'Online cores: '; cat /sys/devices/system/cpu/online 2>/dev/null || echo unavailable
        printf 'CPU model: '; grep -m1 -E 'Hardware|model name|Processor' /proc/cpuinfo 2>/dev/null | cut -d: -f2- | tr -d '\n'; echo
        printf 'CPU freq (kHz): '; for f in /sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq /sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_cur_freq; do if [ -r "${'" ]; then cat "${'"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "$f" ]; then echo "${'"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return "Shell backend unavailable: this Shizuku SDK does not expose newProcess publicly. Use a supported Shizuku UserService implementation."
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then cat "$f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "$f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then cat "${'"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then cat "$f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "${'"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "$f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then cat "${'"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "${'"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "$f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then cat "${'"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "$f" ]; then echo "${'"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then cat "${'"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then cat "${'"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "${'"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "${'"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; break; fi; done
        echo '=== MEMORY ==='
        grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo 2>/dev/null
        echo '=== BATTERY ==='
        dumpsys battery 2>/dev/null | grep -E 'level:|status:|temperature:|voltage:' | head -8
        echo '=== THERMAL ==='
        dumpsys thermalservice 2>/dev/null | head -24
        echo '=== GPU ==='
        for f in /sys/class/kgsl/kgsl-3d0/gpuclk /sys/class/devfreq/*gpu*/cur_freq /sys/devices/platform/*gpu*/devfreq/*/cur_freq; do if [ -r "${'" ]; then echo "${'"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "$f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f" ]; then echo "${'"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
}f"; cat "$f"; fi; done 2>/dev/null | head -12
    """.trimIndent()
    return runShizuku(script)
}

private fun runShizuku(command: String): String {
    return try {
        if (!Shizuku.pingBinder()) return "Shizuku is not running."
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Grant SpaceX permission in Shizuku first."
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = process.waitFor()
        "exit=$code\n${stdout.take(12000)}${if(stderr.isNotBlank()) "\n${stderr.take(1000)}" else ""}".trim()
    } catch (t: Throwable) { "Command failed: ${t.javaClass.simpleName}: ${t.message}" }
}


private data class DeviceCompatibility(
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val refreshRate: String,
    val gameModeApi: Boolean,
    val overlayCapable: Boolean,
    val profile: String
)

private fun detectCompatibility(context: android.content.Context): DeviceCompatibility {
    val api = Build.VERSION.SDK_INT
    val version = Build.VERSION.RELEASE ?: "Unknown"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    val refresh = try {
        val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        val rate = if (Build.VERSION.SDK_INT >= 30) {
            context.display?.refreshRate ?: 0f
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.refreshRate
        }
        "%.1f".format(rate)
    } catch (_: Throwable) { "Unknown" }
    val gameModeApi = api >= 31
    val overlayCapable = Build.VERSION.SDK_INT >= 23
    val profile = when {
        api < 29 -> "Unsupported"
        api >= 37 -> "Android 17+ compatibility path"
        api >= 36 -> "Android 16 compatibility path"
        api >= 35 -> "Android 15 compatibility path"
        api >= 34 -> "Android 14 compatibility path"
        api >= 33 -> "Android 13 compatibility path"
        api >= 31 -> "Android 12 compatibility path"
        api == 30 -> "Android 11 compatibility path"
        else -> "Android 10 compatibility path"
    }
    return DeviceCompatibility(version, api, abi, refresh, gameModeApi, overlayCapable, profile)
}
