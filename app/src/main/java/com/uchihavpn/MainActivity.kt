package com.uchihavpn

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.uchihavpn.engine.XrayVpnService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

private val Context.preferences by preferencesDataStore(name = "nexora_preferences")
private val ConfigKey = stringPreferencesKey("xray_config")
private val RequestedKey = booleanPreferencesKey("access_requested")
private val AutoConnectKey = booleanPreferencesKey("auto_connect")
private val HapticFeedbackKey = booleanPreferencesKey("haptic_feedback")
private val DeviceIdKey = stringPreferencesKey("device_id")
private val ProvisionTokenKey = stringPreferencesKey("provision_token")
private val PlanNameKey = stringPreferencesKey("plan_name")
private val AssignmentExpiryKey = stringPreferencesKey("assignment_expiry")

private val Ink = Color(0xFF06111F)
private val InkSoft = Color(0xFF0A1A2E)
private val CardBlue = Color(0xFF102943)
private val CardBlue2 = Color(0xFF153452)
private val Electric = Color(0xFF62E7F5)
private val Purple = Color(0xFF9C7BFF)
private val Lime = Color(0xFFB7E66A)
private val Gold = Color(0xFFFFCA68)
private val Red = Color(0xFFFF7586)
private val White = Color(0xFFF5F8FC)
private val Muted = Color(0xFF91A5BC)

private enum class Screen { Splash, Home, Usage, Settings }
private enum class ConnectionState { Disconnected, Connecting, Connected, Failed }

class MainActivity : ComponentActivity() {
    private var vpnPermissionResult: ((Boolean) -> Unit)? = null
    private val vpnPermissionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        vpnPermissionResult?.invoke(result.resultCode == Activity.RESULT_OK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { NexoraApp() } }
    }

    fun requestVpnPermission(onResult: (Boolean) -> Unit) {
        vpnPermissionResult = onResult
        val intent = VpnService.prepare(this)
        if (intent == null) onResult(true) else vpnPermissionLauncher.launch(intent)
    }
}

@Composable
private fun NexoraApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? MainActivity
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf(Screen.Splash) }
    var config by remember { mutableStateOf<String?>(null) }
    var requested by remember { mutableStateOf(false) }
    var deviceId by remember { mutableStateOf<String?>(null) }
    var provisionToken by remember { mutableStateOf<String?>(null) }
    var planName by remember { mutableStateOf<String?>(null) }
    var assignmentExpiry by remember { mutableStateOf<String?>(null) }
    var onlineUsers by remember { mutableStateOf<Int?>(null) }
    var loadPercent by remember { mutableStateOf<Int?>(null) }
    var latencyMs by remember { mutableStateOf<Int?>(null) }
    var networkStatus by remember { mutableStateOf<String?>(null) }
    var serverName by remember { mutableStateOf<String?>(null) }
    var requestInProgress by remember { mutableStateOf(false) }
    var autoConnect by remember { mutableStateOf(false) }
    var hapticFeedback by remember { mutableStateOf(true) }
    var connection by remember { mutableStateOf(ConnectionState.Disconnected) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var paymentProvider by remember { mutableStateOf("onevoucher") }
    var voucherCode by remember { mutableStateOf("") }

    fun applyProvision(state: NexoraApi.ProvisionState) {
        when (state.status) {
            "ready" -> {
                config = state.payload
                planName = state.planName
                assignmentExpiry = state.expiresAt
                onlineUsers = state.onlineUsers
                loadPercent = state.loadPercent
                latencyMs = state.latencyMs
                networkStatus = state.networkStatus
                serverName = state.serverName
                scope.launch {
                    context.preferences.edit { prefs ->
                        state.payload?.let { prefs[ConfigKey] = it }
                        state.planName?.let { prefs[PlanNameKey] = it }
                        state.expiresAt?.let { prefs[AssignmentExpiryKey] = it }
                    }
                }
            }
            "revoked", "blocked" -> {
                config = null
                scope.launch { context.preferences.edit { it.remove(ConfigKey) } }
                errorMessage = state.reason ?: "Access is not available for this device."
            }
        }
    }

    LaunchedEffect(Unit) {
        val prefs = context.preferences.data.first()
        config = prefs[ConfigKey]
        requested = prefs[RequestedKey] == true
        deviceId = prefs[DeviceIdKey] ?: UUID.randomUUID().toString().also { id -> scope.launch { context.preferences.edit { it[DeviceIdKey] = id } } }
        provisionToken = prefs[ProvisionTokenKey]
        planName = prefs[PlanNameKey]
        assignmentExpiry = prefs[AssignmentExpiryKey]
        autoConnect = prefs[AutoConnectKey] == true
        hapticFeedback = prefs[HapticFeedbackKey] ?: true
        provisionToken?.let { token -> NexoraApi.provision(token).onSuccess(::applyProvision) }
        delay(1100)
        screen = Screen.Home
    }

    LaunchedEffect(screen, provisionToken) {
        if ((screen == Screen.Splash || screen == Screen.Home) && provisionToken != null) {
            while (true) {
                delay(15000)
                NexoraApi.provision(provisionToken!!).onSuccess { state ->
                    applyProvision(state)
                    if (state.status == "ready") screen = Screen.Home
                }
            }
        }
    }

    val receiver = remember {
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                connection = runCatching { ConnectionState.valueOf(intent?.getStringExtra(XrayVpnService.EXTRA_STATUS) ?: "Disconnected") }
                    .getOrDefault(ConnectionState.Disconnected)
                errorMessage = intent?.getStringExtra(XrayVpnService.EXTRA_ERROR)
            }
        }
    }
    LaunchedEffect(Unit) {
        ContextCompat.registerReceiver(context, receiver, IntentFilter(XrayVpnService.ACTION_STATUS), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    Surface(Modifier.fillMaxSize(), color = Ink) {
        when (screen) {
            Screen.Splash -> SplashScreen()
            Screen.Home -> HomeScreen(connection, config != null, errorMessage, onlineUsers, loadPercent, latencyMs, networkStatus, serverName, planName, assignmentExpiry,
                onConnect = {
                    val raw = config
                    if (raw.isNullOrBlank()) errorMessage = "Nexora is waiting for an approved configuration."
                    else activity?.requestVpnPermission { granted ->
                        if (granted) { errorMessage = null; connection = ConnectionState.Connecting; ContextCompat.startForegroundService(context, XrayVpnService.startIntent(context, raw)) }
                        else errorMessage = "VPN permission is required to protect your traffic."
                    }
                },
                onDisconnect = { context.startService(XrayVpnService.stopIntent(context)); connection = ConnectionState.Disconnected },
                onUsage = { screen = Screen.Usage }, onSettings = { screen = Screen.Settings })
            Screen.Usage -> UsageScreen({ screen = Screen.Home }, { screen = Screen.Settings })
            Screen.Settings -> SettingsScreen(autoConnect, hapticFeedback, config != null, deviceId, { enabled -> autoConnect = enabled; scope.launch { context.preferences.edit { it[AutoConnectKey] = enabled } } }, { enabled -> hapticFeedback = enabled; scope.launch { context.preferences.edit { it[HapticFeedbackKey] = enabled } } }, { screen = Screen.Home }, { screen = Screen.Usage })
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(InkSoft, Ink))), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandIcon(96.dp)
            Spacer(Modifier.height(22.dp))
            Text("NEXORA", color = White, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
            Text("VPN", color = Electric, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.5.sp, modifier = Modifier.padding(top = 7.dp))
            Spacer(Modifier.height(26.dp))
            Text("SECURE NETWORK INITIALIZING", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(InkSoft, Ink))), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandIcon(92.dp)
            Spacer(Modifier.height(22.dp))
            Text("NEXORA", color = White, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
            Text("PRIVATE NETWORK", color = Electric, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.2.sp, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(26.dp))
            Text("Preparing your secure space", color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun WelcomeScreen(deviceId: String?, paymentProvider: String, voucherCode: String, onProvider: (String) -> Unit, onVoucher: (String) -> Unit, busy: Boolean, error: String?, onRequest: () -> Unit) {
    AppShell {
        BrandHeader("WELCOME")
        Spacer(Modifier.height(26.dp))
        Text("Your private network\nstarts here.", color = White, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Black)
        Text("Nexora gives you a managed, protected connection without asking you to handle server files.", color = Muted, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 12.dp))
        Spacer(Modifier.height(22.dp))
        TrustStrip()
        Spacer(Modifier.height(22.dp))
        Label("CHOOSE PAYMENT")
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChoiceChip("1Voucher", paymentProvider == "onevoucher", Modifier.weight(1f)) { onProvider("onevoucher") }
            ChoiceChip("OTT Voucher", paymentProvider == "ott", Modifier.weight(1f)) { onProvider("ott") }
        }
        OutlinedTextField(value = voucherCode, onValueChange = onVoucher, singleLine = true, label = { Text("Voucher code") }, placeholder = { Text("Enter payment voucher") }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), colors = inputColors())
        Text("Submitted securely with this device ID: ${deviceId?.take(8) ?: "creating…"}…", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 9.dp))
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRequest, enabled = !busy, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Electric, contentColor = Ink)) {
            Text(if (busy) "Sending securely…" else "Request access", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        if (!error.isNullOrBlank()) ErrorMessage(error)
    }
}

@Composable
private fun PendingScreen(planName: String?, error: String?, onBack: () -> Unit) {
    AppShell {
        BrandHeader("ACCESS QUEUE")
        Spacer(Modifier.height(22.dp))
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(CircleShape).background(Gold.copy(alpha = .14f)), contentAlignment = Alignment.Center) { Text("02", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Black) }
                    Column(Modifier.padding(start = 14.dp)) {
                        Text("REVIEW IN PROGRESS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Text("Waiting for approval", color = White, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Text("Your request is safely in the Nexora control queue. Once approved, your assigned plan will appear here automatically.", color = Muted, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 22.dp))
                Spacer(Modifier.height(22.dp))
                TimelineStep("REQUEST RECEIVED", "Device and voucher sent for review", true, Gold)
                TimelineStep("ADMIN APPROVAL", "An administrator is checking your access", false, Electric)
                TimelineStep("CONFIGURATION", planName ?: "Will appear after assignment", false, Purple)
            }
        }
        Spacer(Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = InkSoft), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("↻", color = Electric, fontSize = 22.sp)
                Text("This screen checks for approval automatically.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp))
            }
        }
        if (!error.isNullOrBlank()) ErrorMessage(error)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Muted), border = androidx.compose.foundation.BorderStroke(1.dp, CardBlue2)) { Text("Edit access request") }
    }
}

@Composable
private fun HomeScreen(connection: ConnectionState, hasConfig: Boolean, error: String?, online: Int?, load: Int?, latency: Int?, status: String?, server: String?, plan: String?, expiry: String?, onConnect: () -> Unit, onDisconnect: () -> Unit, onUsage: () -> Unit, onSettings: () -> Unit) {
    AppShell(bottom = { BottomNav(0, {}, onUsage, onSettings) }) {
        HomeHeader(connection == ConnectionState.Connected)
        Spacer(Modifier.height(18.dp))
        NexoraPowerControl(connection, hasConfig, if (connection == ConnectionState.Connected) onDisconnect else onConnect)
        Text(homeStateTitle(connection, hasConfig), color = if (connection == ConnectionState.Connected) Lime else Electric, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        Text(homeStateSubtitle(connection, hasConfig), color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 7.dp))
        Spacer(Modifier.height(18.dp))
        AccessConfigurationCard(connection, hasConfig, online, load, latency, status, server, plan, expiry)
        if (!error.isNullOrBlank()) ErrorMessage(error)
    }
}

@Composable
private fun HomeHeader(connected: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandIcon(42.dp)
            Text("NEXORA", color = White, fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 1.7.sp, modifier = Modifier.padding(start = 11.dp))
            Text(" VPN", color = Electric, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        }
        Box(Modifier.size(40.dp).clip(CircleShape).background(CardBlue).border(1.dp, CardBlue2, CircleShape), contentAlignment = Alignment.Center) {
            Text("♧", color = if (connected) Lime else White, fontSize = 21.sp)
        }
    }
}

@Composable
private fun NexoraPowerControl(connection: ConnectionState, hasConfig: Boolean, onClick: () -> Unit) {
    val active = connection == ConnectionState.Connected
    val color = when { active -> Lime; connection == ConnectionState.Connecting -> Gold; hasConfig -> Electric; else -> Electric }
    Box(Modifier.fillMaxWidth().height(245.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(232.dp)) {
            drawCircle(color = color.copy(alpha = .035f), radius = size.minDimension / 2)
            drawCircle(color = color.copy(alpha = .11f), radius = size.minDimension / 2 - 7.dp.toPx(), style = Stroke(1.dp.toPx()))
            drawCircle(color = color.copy(alpha = .27f), radius = size.minDimension / 2 - 18.dp.toPx(), style = Stroke(1.dp.toPx()))
            drawArc(color = color, startAngle = -72f, sweepAngle = if (connection == ConnectionState.Connecting) 110f else 300f, useCenter = false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (active) "✓" else "⏻", color = color, fontSize = 58.sp, fontWeight = FontWeight.Light)
            Text(if (active) "ON" else if (connection == ConnectionState.Connecting) "…" else "", color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        }
    }
}

@Composable
private fun AccessConfigurationCard(connection: ConnectionState, hasConfig: Boolean, online: Int?, load: Int?, latency: Int?, status: String?, server: String?, plan: String?, expiry: String?) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBlue.copy(alpha = .72f)), shape = RoundedCornerShape(23.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ACCESS CONFIGURATION", color = Electric, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Box(Modifier.size(30.dp).clip(CircleShape).background(Electric.copy(alpha = .10f)), contentAlignment = Alignment.Center) { Text("i", color = Electric, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(Electric.copy(alpha = .10f)).border(1.dp, Electric.copy(alpha = .35f), RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) { Text("▤", color = Electric, fontSize = 22.sp) }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(if (hasConfig) (plan ?: "Nexora plan") else "Server configuration unavailable", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(if (hasConfig) "MANAGED PROFILE CONNECTED" else "NO MANAGED PROFILE CONNECTED", color = if (hasConfig) Lime else Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(top = 5.dp))
                    Text(if (hasConfig) "Ready for an administrator-approved session." else "Connect stays disabled until a real server configuration is securely available to Nexora.", color = Muted, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                ConfigStat("PROFILE", if (hasConfig) (plan ?: "Configured") else "Not configured")
                ConfigStat("HTTP PING", latency?.let { "${it} ms" } ?: "Not verified")
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(CardBlue2))
            Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Session time", color = Muted, fontSize = 12.sp)
                Text(if (connection == ConnectionState.Connected) "Active" else "—", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(CardBlue2))
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceAround) {
                ConfigStat("DOWNLOAD", "—")
                ConfigStat("UPLOAD", "—")
            }
            if (hasConfig) Text("${server ?: "Assigned Nexora node"}  •  ${status ?: "Telemetry available"}${if (expiry != null) "  •  ${expiry.take(10)}" else ""}", color = Muted, fontSize = 9.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
        }
    }
}

@Composable
private fun ConfigStat(label: String, value: String) {
    Column { Text(label, color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp); Text(value, color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)) }
}

@Composable
private fun UsageScreen(onHome: () -> Unit, onSettings: () -> Unit) {
    AppShell(bottom = { BottomNav(1, onHome, {}, onSettings) }) {
        Label("CONNECTION INSIGHTS")
        Text("Usage", color = White, fontSize = 31.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 8.dp))
        Text("Live tunnel status; plan and traffic appear only when verified data exists.", color = Muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(20.dp))
        UsageSessionCard()
        Spacer(Modifier.height(26.dp))
        Label("PLAN & ALLOWANCE")
        UsageProviderCard()
        Spacer(Modifier.height(26.dp))
        Label("DATA TRANSFER")
        UsageTransferCard()
    }
}

@Composable
private fun UsageSessionCard() {
    Card(colors = CardDefaults.cardColors(containerColor = CardBlue.copy(alpha = .72f)), shape = RoundedCornerShape(23.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(43.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, CardBlue2, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Text("♢", color = Muted, fontSize = 22.sp) }
                    Column(Modifier.padding(start = 12.dp)) { Label("CURRENT SESSION"); Text("Unavailable in this build", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)) }
                }
                StatusPill("NOT ACTIVE")
            }
            Spacer(Modifier.height(17.dp)); UsageDivider()
            UsageValueRow("Session time", "—")
            UsageDivider()
            UsageValueRow("Endpoint", "Not connected")
            UsageDivider()
            UsageValueRow("Ping", "Not verified")
        }
    }
}

@Composable
private fun UsageProviderCard() {
    Card(colors = CardDefaults.cardColors(containerColor = CardBlue.copy(alpha = .72f)), shape = RoundedCornerShape(23.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("▤", color = Electric, fontSize = 18.sp); Text("PROVIDER DATA", color = Electric, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = Modifier.padding(start = 9.dp)) }
            Spacer(Modifier.height(11.dp)); UsageValueRow("Plan / network", "Not loaded"); UsageDivider(); UsageValueRow("Devices allowed", "Not loaded"); UsageDivider(); UsageValueRow("Expires", "Not loaded"); UsageDivider(); UsageValueRow("Data allowance", "Not loaded")
        }
    }
}

@Composable
private fun UsageTransferCard() {
    Card(colors = CardDefaults.cardColors(containerColor = CardBlue.copy(alpha = .72f)), shape = RoundedCornerShape(23.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("⌁", color = Electric, fontSize = 20.sp); Text("PROVIDER-VERIFIED TOTALS", color = Electric, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 9.dp)) }
            Spacer(Modifier.height(12.dp)); UsageValueRow("Downloaded", "—"); UsageDivider(); UsageValueRow("Uploaded", "—")
        }
    }
}

@Composable
private fun UsageValueRow(label: String, value: String) { Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(label, color = Muted, fontSize = 12.sp); Text(value, color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold) } }
@Composable
private fun UsageDivider() { Box(Modifier.fillMaxWidth().height(1.dp).background(CardBlue2.copy(alpha = .7f))) }
@Composable
private fun StatusPill(text: String) { Box(Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, CardBlue2, RoundedCornerShape(20.dp)).padding(horizontal = 11.dp, vertical = 6.dp)) { Text(text, color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) } }

@Composable
private fun SettingsScreen(autoConnect: Boolean, hapticFeedback: Boolean, hasConfig: Boolean, deviceId: String?, onAuto: (Boolean) -> Unit, onHaptics: (Boolean) -> Unit, onHome: () -> Unit, onUsage: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val safeDeviceId = deviceId ?: "Device ID unavailable"
    AppShell(bottom = { BottomNav(2, onHome, onUsage, {}) }) {
        Label("NEXORA · THIS DEVICE")
        Text("Settings", color = White, fontSize = 31.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 8.dp))
        Text("Device identity, preferences, and setup readiness.", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(18.dp))
        SettingsReadinessCard(hasConfig)
        Spacer(Modifier.height(24.dp))
        Label("DEVICE IDENTITY")
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue.copy(alpha = .72f)), shape = RoundedCornerShape(23.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(43.dp).clip(CircleShape).background(Electric.copy(alpha = .10f)), contentAlignment = Alignment.Center) { Text("⌁", color = Electric, fontSize = 22.sp) }
                    Column(Modifier.padding(start = 12.dp)) { Text("This device", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold); Text("Device ID · stays on this device unless you copy it.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp)) }
                }
                Box(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(15.dp)).background(InkSoft).border(1.dp, CardBlue2, RoundedCornerShape(15.dp)).padding(13.dp)) { Text(safeDeviceId, color = Electric, fontSize = 11.sp, maxLines = 1) }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager; clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Nexora device ID", safeDeviceId)) }, modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Electric), border = androidx.compose.foundation.BorderStroke(1.dp, Electric.copy(alpha = .7f))) { Text("▣  Copy ID", fontSize = 11.sp) }
                    OutlinedButton(onClick = { val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "Nexora device ID: $safeDeviceId") }; context.startActivity(Intent.createChooser(share, "Share device ID")) }, modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = White), border = androidx.compose.foundation.BorderStroke(1.dp, CardBlue2)) { Text("⇧  Share ID…", fontSize = 11.sp) }
                }
                Text("Share only with an administrator through a channel you trust.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 10.dp))
                Text("A platform device ID is available only in an installed Android app.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 7.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
        Label("PREFERENCES")
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue.copy(alpha = .72f)), shape = RoundedCornerShape(23.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
            SettingItem("Haptic feedback", "Use light touch feedback for supported in-app actions. Saved only on this device.") { Switch(checked = hapticFeedback, onCheckedChange = onHaptics) }
        }
        Spacer(Modifier.height(24.dp))
        Label("ANDROID OPTIONS")
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue.copy(alpha = .72f)), shape = RoundedCornerShape(23.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
            SettingItem("App bypass", "Unavailable in this build")
            UsageDivider()
            SettingItem("Auto-connect", if (hasConfig) "Start when an approved plan is available" else "Unavailable until a plan is assigned") { Switch(checked = autoConnect, onCheckedChange = onAuto) }
        }
    }
}

@Composable
private fun SettingsReadinessCard(hasConfig: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = Gold.copy(alpha = .08f)), shape = RoundedCornerShape(23.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(40.dp).clip(CircleShape).background(Gold.copy(alpha = .12f)), contentAlignment = Alignment.Center) { Text("♢", color = Gold, fontSize = 21.sp) }; Column(Modifier.padding(start = 12.dp)) { Label("VPN READINESS"); Text(if (hasConfig) "Ready for connection" else "Android build required", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)) } }
            Text(if (hasConfig) "The administrator-assigned profile is available to the VPN module." else "The Android VPN module is integrated in this app. A real assigned profile is required before traffic can be routed.", color = Muted, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 13.dp))
        }
    }
}

@Composable
private fun AppShell(bottom: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(InkSoft, Ink))).navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(18.dp)); content(); Spacer(Modifier.height(16.dp)); bottom?.invoke(); Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun BrandHeader(section: String, connected: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) { BrandIcon(42.dp); Column(Modifier.padding(start = 10.dp)) { Text("NEXORA", color = White, fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 2.2.sp); Text(section, color = if (connected) Lime else Electric, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, modifier = Modifier.padding(top = 3.dp)) } }
        Box(Modifier.size(34.dp).clip(CircleShape).background(CardBlue), contentAlignment = Alignment.Center) { Text(if (connected) "●" else "⌁", color = if (connected) Lime else Electric, fontSize = 14.sp) }
    }
}

@Composable
private fun BrandIcon(size: Dp) { Box(Modifier.size(size).clip(RoundedCornerShape(size / 3)).background(Color.White.copy(alpha = .06f)).border(1.dp, Electric.copy(alpha = .35f), RoundedCornerShape(size / 3)).padding(4.dp)) { Image(painterResource(R.drawable.nexora_vpn_icon), "Nexora VPN", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(size / 3))) } }

@Composable
private fun TrustStrip() { Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(15.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { TrustPoint("ADMIN\nCONTROLLED", Electric, Modifier.weight(1f)); TrustPoint("PRIVATE\nBY DEFAULT", Purple, Modifier.weight(1f)); TrustPoint("REAL\nPROVISIONING", Lime, Modifier.weight(1f)) } } }

@Composable
private fun TrustPoint(text: String, color: Color, modifier: Modifier) { Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.size(8.dp).clip(CircleShape).background(color)); Text(text, color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 11.sp, modifier = Modifier.padding(top = 7.dp)) } }

@Composable
private fun ChoiceChip(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) { OutlinedButton(onClick, modifier = modifier.height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = if (selected) Electric else Muted), border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) Electric else CardBlue2)) { Text(text, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) } }

@Composable
private fun TimelineStep(title: String, subtitle: String, done: Boolean, color: Color) { Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(11.dp).clip(CircleShape).background(if (done) color else CardBlue2).border(1.dp, color.copy(alpha = .6f), CircleShape)); Column(Modifier.padding(start = 12.dp)) { Text(title, color = if (done) White else Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp); Text(subtitle, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp)) } } }

@Composable
private fun StatusDot(connection: ConnectionState, hasConfig: Boolean) { val color = when { connection == ConnectionState.Connected -> Lime; connection == ConnectionState.Connecting -> Gold; hasConfig -> Electric; else -> Purple }; Box(Modifier.size(14.dp).clip(CircleShape).background(color.copy(alpha = .18f)).border(1.dp, color, CircleShape)) }

@Composable
private fun ConnectButton(connection: ConnectionState, hasConfig: Boolean, onClick: () -> Unit) { val active = connection == ConnectionState.Connected; val color = when { active -> Lime; connection == ConnectionState.Connecting -> Gold; hasConfig -> Electric; else -> Purple }; Box(Modifier.fillMaxWidth().height(190.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Canvas(Modifier.size(170.dp)) { drawCircle(color = color.copy(alpha = .07f)); drawCircle(color = color.copy(alpha = .12f), radius = size.minDimension / 2 - 14.dp.toPx(), style = Stroke(2.dp.toPx())); drawArc(color = color, startAngle = -55f, sweepAngle = if (connection == ConnectionState.Connecting) 100f else 285f, useCenter = false, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round)) }; Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(if (active) "✓" else if (connection == ConnectionState.Connecting) "…" else "ON", color = color, fontSize = 31.sp, fontWeight = FontWeight.Black); Text(if (active) "PROTECTED" else if (connection == ConnectionState.Connecting) "CONNECTING" else if (hasConfig) "CONNECT" else "PENDING", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 4.dp)) } } }

@Composable
private fun LiveMetric(label: String, value: String, caption: String, color: Color, modifier: Modifier) { Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(17.dp), modifier = modifier) { Column(Modifier.padding(12.dp)) { Text(label, color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp, maxLines = 1); Text(value, color = White, fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 1, modifier = Modifier.padding(top = 8.dp)); Text(caption, color = color, fontSize = 9.sp, maxLines = 1, modifier = Modifier.padding(top = 3.dp)) } } }

@Composable
private fun CapacityCard(load: Int?, status: String?) { Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(19.dp), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(15.dp)) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Label("NETWORK CAPACITY"); Text(load?.let { "$it%" } ?: "—", color = White, fontSize = 18.sp, fontWeight = FontWeight.Black) }; Spacer(Modifier.height(10.dp)); Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(20.dp)).background(InkSoft)) { load?.let { Box(Modifier.fillMaxWidth((it.coerceIn(0, 100) / 100f)).height(8.dp).clip(RoundedCornerShape(20.dp)).background(Brush.horizontalGradient(listOf(Electric, Purple)))) } }; Text(status?.uppercase() ?: "WAITING FOR LIVE TELEMETRY", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(top = 8.dp)) } } }

@Composable
private fun PlanCard(plan: String?, expiry: String?, active: Boolean) { Card(colors = CardDefaults.cardColors(containerColor = if (active) CardBlue2 else CardBlue), shape = RoundedCornerShape(19.dp), modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Electric.copy(alpha = .12f)), contentAlignment = Alignment.Center) { Text("✦", color = Electric, fontSize = 19.sp) }; Column(Modifier.weight(1f).padding(start = 12.dp)) { Text("ASSIGNED PLAN", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp); Text(plan ?: "Awaiting administrator", color = White, fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 4.dp)); Text(if (expiry != null) "Valid until ${expiry.take(10)}" else "Controlled by Nexora", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp)) }; if (active) Text("LIVE", color = Lime, fontSize = 9.sp, fontWeight = FontWeight.Bold) } } }

@Composable
private fun EmptyState(title: String, subtitle: String) { Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(19.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Column(Modifier.padding(17.dp)) { Text("—", color = Electric, fontSize = 22.sp); Text(title, color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp)); Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 5.dp)) } } }

@Composable
private fun SettingItem(title: String, subtitle: String, trailing: (@Composable () -> Unit)? = null) { Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(title, color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold); Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp)) }; trailing?.invoke() } }

@Composable
private fun BottomNav(selected: Int, onHome: () -> Unit, onUsage: () -> Unit, onSettings: () -> Unit) { Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.SpaceAround) { NavItem("⌂", "Home", selected == 0, onHome); NavItem("◔", "Usage", selected == 1, onUsage); NavItem("⚙", "Settings", selected == 2, onSettings) } }

@Composable
private fun NavItem(icon: String, label: String, selected: Boolean, onClick: () -> Unit) { Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }.padding(horizontal = 19.dp, vertical = 9.dp)) { Text(icon, color = if (selected) Electric else Muted, fontSize = 21.sp); Text(label, color = if (selected) Electric else Muted, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = 4.dp)) } }

@Composable private fun Label(text: String) { Text(text, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp) }
@Composable private fun ErrorMessage(text: String) { Text(text, color = Red, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) }
@Composable private fun inputColors() = OutlinedTextFieldDefaults.colors(focusedBorderColor = Electric, unfocusedBorderColor = CardBlue2, focusedLabelColor = Electric, unfocusedLabelColor = Muted, focusedTextColor = White, unfocusedTextColor = White, cursorColor = Electric)

private fun homeStateTitle(connection: ConnectionState, hasConfig: Boolean) = when {
    connection == ConnectionState.Connected -> "VPN CONNECTED"
    connection == ConnectionState.Connecting -> "CONNECTING"
    connection == ConnectionState.Failed -> "CONNECTION FAILED"
    hasConfig -> "VPN READY"
    else -> "VPN UNAVAILABLE"
}

private fun homeStateSubtitle(connection: ConnectionState, hasConfig: Boolean) = when {
    connection == ConnectionState.Connected -> "Traffic is passing through your assigned Nexora node"
    connection == ConnectionState.Connecting -> "Starting the administrator-assigned tunnel"
    connection == ConnectionState.Failed -> "The secure tunnel could not be started"
    hasConfig -> "Your approved plan is ready to connect"
    else -> "No managed server configuration is connected to this build"
}
