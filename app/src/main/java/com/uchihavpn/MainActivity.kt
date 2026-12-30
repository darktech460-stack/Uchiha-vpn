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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
private val DeviceIdKey = stringPreferencesKey("device_id")
private val ProvisionTokenKey = stringPreferencesKey("provision_token")
private val PlanNameKey = stringPreferencesKey("plan_name")
private val AssignmentExpiryKey = stringPreferencesKey("assignment_expiry")

private val Navy = Color(0xFF071225)
private val SurfaceNavy = Color(0xFF0B1830)
private val Panel = Color(0xFF122442)
private val PanelRaised = Color(0xFF162B4D)
private val Cyan = Color(0xFF59E1FF)
private val Violet = Color(0xFF9A82FF)
private val Green = Color(0xFF4DDB9A)
private val Amber = Color(0xFFFFC857)
private val Rose = Color(0xFFFF7185)
private val TextPrimary = Color(0xFFF5F8FF)
private val TextMuted = Color(0xFF9BAAC4)

private enum class Screen { Loading, Welcome, Pending, Home, Usage, Settings }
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
    var screen by remember { mutableStateOf(Screen.Loading) }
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
        deviceId = prefs[DeviceIdKey] ?: UUID.randomUUID().toString().also { id -> context.preferences.edit { it[DeviceIdKey] = id } }
        provisionToken = prefs[ProvisionTokenKey]
        planName = prefs[PlanNameKey]
        assignmentExpiry = prefs[AssignmentExpiryKey]
        autoConnect = prefs[AutoConnectKey] == true
        provisionToken?.let { token -> NexoraApi.provision(token).onSuccess(::applyProvision) }
        delay(700)
        screen = when {
            config != null -> Screen.Home
            requested -> Screen.Pending
            else -> Screen.Welcome
        }
    }

    LaunchedEffect(screen, provisionToken) {
        if ((screen == Screen.Pending || screen == Screen.Home) && provisionToken != null) {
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

    Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
        when (screen) {
            Screen.Loading -> LoadingScreen()
            Screen.Welcome -> WelcomeScreen(
                deviceId = deviceId,
                paymentProvider = paymentProvider,
                voucherCode = voucherCode,
                onPaymentProvider = { paymentProvider = it },
                onVoucherCode = { voucherCode = it },
                busy = requestInProgress,
                errorMessage = errorMessage,
                onRequest = {
                    deviceId?.let { id ->
                        if (voucherCode.isBlank()) {
                            errorMessage = "Enter your voucher code before submitting."
                            return@let
                        }
                        requestInProgress = true
                        errorMessage = null
                        scope.launch {
                            NexoraApi.requestAccess(id, "Android device", paymentProvider, voucherCode).onSuccess { state ->
                                requested = true
                                provisionToken = state.token
                                context.preferences.edit { prefs ->
                                    prefs[RequestedKey] = true
                                    state.token?.let { prefs[ProvisionTokenKey] = it }
                                }
                                screen = Screen.Pending
                            }.onFailure { errorMessage = it.message ?: "Unable to contact Nexora." }
                            requestInProgress = false
                        }
                    }
                }
            )
            Screen.Pending -> PendingScreen(planName = planName, errorMessage = errorMessage, onBack = { screen = Screen.Welcome })
            Screen.Home -> HomeScreen(
                connection = connection,
                hasConfig = config != null,
                errorMessage = errorMessage,
                onlineUsers = onlineUsers,
                loadPercent = loadPercent,
                latencyMs = latencyMs,
                networkStatus = networkStatus,
                serverName = serverName,
                planName = planName,
                assignmentExpiry = assignmentExpiry,
                onConnect = {
                    val raw = config
                    if (raw.isNullOrBlank()) {
                        errorMessage = "Nexora is waiting for an approved configuration."
                    } else {
                        activity?.requestVpnPermission { granted ->
                            if (granted) {
                                errorMessage = null
                                connection = ConnectionState.Connecting
                                ContextCompat.startForegroundService(context, XrayVpnService.startIntent(context, raw))
                            } else errorMessage = "VPN permission is required to protect your traffic."
                        }
                    }
                },
                onDisconnect = {
                    context.startService(XrayVpnService.stopIntent(context))
                    connection = ConnectionState.Disconnected
                },
                onUsage = { screen = Screen.Usage },
                onSettings = { screen = Screen.Settings }
            )
            Screen.Usage -> UsageScreen(onHome = { screen = Screen.Home }, onSettings = { screen = Screen.Settings })
            Screen.Settings -> SettingsScreen(
                autoConnect = autoConnect,
                hasConfig = config != null,
                deviceId = deviceId,
                onAutoConnect = { enabled -> autoConnect = enabled; scope.launch { context.preferences.edit { it[AutoConnectKey] = enabled } } },
                onHome = { screen = Screen.Home },
                onUsage = { screen = Screen.Usage }
            )
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ShieldMark(Modifier.size(104.dp))
            Spacer(Modifier.height(24.dp))
            BrandWordmark()
            Spacer(Modifier.height(12.dp))
            Text("Preparing your private network", color = TextMuted, fontSize = 14.sp)
            Spacer(Modifier.height(18.dp))
            Text("SECURE CONTROL PLANE", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        }
    }
}

@Composable
private fun WelcomeScreen(
    deviceId: String?,
    paymentProvider: String,
    voucherCode: String,
    onPaymentProvider: (String) -> Unit,
    onVoucherCode: (String) -> Unit,
    busy: Boolean,
    errorMessage: String?,
    onRequest: () -> Unit,
) {
    PageScaffold {
        BrandHeader(showNotification = false)
        Spacer(Modifier.height(28.dp))
        Text("Your private network,\nmanaged by Nexora.", color = TextPrimary, fontSize = 32.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold)
        Text("Secure access without manual server setup.", color = TextMuted, fontSize = 16.sp, modifier = Modifier.padding(top = 12.dp))
        Spacer(Modifier.height(24.dp))
        FeatureCard("ADMIN CONTROLLED", "Your configuration is supplied and assigned by Nexora.", Cyan)
        FeatureCard("WAIT FOR APPROVAL", "An administrator reviews your device before access is enabled.", Violet)
        Spacer(Modifier.height(20.dp))
        SectionLabel("PAYMENT FOR ACCESS")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 9.dp)) {
            ProviderButton("1Voucher", paymentProvider == "onevoucher", Modifier.weight(1f)) { onPaymentProvider("onevoucher") }
            ProviderButton("OTT Voucher", paymentProvider == "ott", Modifier.weight(1f)) { onPaymentProvider("ott") }
        }
        OutlinedTextField(
            value = voucherCode,
            onValueChange = onVoucherCode,
            singleLine = true,
            label = { Text("Voucher code") },
            placeholder = { Text("Enter your voucher") },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            colors = fieldColors(),
        )
        Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text("SECURE SUBMISSION", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Text("Your voucher is encrypted and submitted with this device ID for administrator verification.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                Text(deviceId ?: "Creating device ID…", color = TextMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(onClick = onRequest, enabled = !busy, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Navy)) {
            Text(if (busy) "Submitting securely…" else "Request secure access", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        if (!errorMessage.isNullOrBlank()) ErrorText(errorMessage)
    }
}

@Composable
private fun PendingScreen(planName: String?, errorMessage: String?, onBack: () -> Unit) {
    PageScaffold {
        BrandHeader(showNotification = true)
        Spacer(Modifier.height(38.dp))
        Box(Modifier.size(150.dp).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(color = Amber.copy(alpha = .10f), radius = size.minDimension / 2)
                drawArc(color = Amber, startAngle = -80f, sweepAngle = 285f, useCenter = false, style = Stroke(10f, cap = StrokeCap.Round))
            }
            Text("…", color = Amber, fontSize = 54.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(28.dp))
        Text("Waiting for admin approval", color = TextPrimary, fontSize = 27.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text("Your secure access request is in the Nexora control queue.", color = TextMuted, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        Spacer(Modifier.height(26.dp))
        StatusCard("REQUEST RECEIVED", "An administrator must approve this device", Amber)
        Spacer(Modifier.height(12.dp))
        StatusCard("CONFIGURATION", planName ?: "Will appear after assignment", Violet)
        if (!errorMessage.isNullOrBlank()) ErrorText(errorMessage)
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMuted)) { Text("Back to request") }
    }
}

@Composable
private fun HomeScreen(
    connection: ConnectionState,
    hasConfig: Boolean,
    errorMessage: String?,
    onlineUsers: Int?,
    loadPercent: Int?,
    latencyMs: Int?,
    networkStatus: String?,
    serverName: String?,
    planName: String?,
    assignmentExpiry: String?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onUsage: () -> Unit,
    onSettings: () -> Unit,
) {
    PageScaffold {
        BrandHeader(showNotification = true)
        Spacer(Modifier.height(23.dp))
        Text("NEXORA VPN", color = TextPrimary, fontSize = 31.sp, fontWeight = FontWeight.Bold, letterSpacing = .5.sp)
        Text("Privacy for a bolder tomorrow.", color = TextMuted, fontSize = 17.sp, modifier = Modifier.padding(top = 5.dp))
        Spacer(Modifier.height(22.dp))
        ConnectionOrbital(connection = connection, hasConfig = hasConfig, onTap = if (connection == ConnectionState.Connected) onDisconnect else onConnect)
        Text(connectionTitle(connection, hasConfig), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        Text(connectionSubtitle(connection, hasConfig), color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        if (!errorMessage.isNullOrBlank()) ErrorText(errorMessage)
        Spacer(Modifier.height(20.dp))
        LiveSection(onlineUsers, latencyMs, serverName, loadPercent, networkStatus)
        Spacer(Modifier.height(14.dp))
        PlanCard(planName, assignmentExpiry, hasConfig)
        Spacer(Modifier.height(8.dp))
        BottomNav(0, onHome = {}, onUsage = onUsage, onSettings = onSettings)
    }
}

@Composable
private fun UsageScreen(onHome: () -> Unit, onSettings: () -> Unit) {
    PageScaffold {
        BrandHeader(showNotification = false)
        Spacer(Modifier.height(24.dp))
        Text("Your usage", color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Protection activity from real VPN sessions.", color = TextMuted, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(22.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                SectionLabel("THIS WEEK")
                Text("No protected sessions yet", color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Text("Connect through an assigned configuration to begin recording usage.", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionLabel("CONNECTION HISTORY")
        EmptyCard("Your real sessions will appear here after the first successful connection.")
        Spacer(Modifier.height(8.dp))
        BottomNav(1, onHome = onHome, onUsage = {}, onSettings = onSettings)
    }
}

@Composable
private fun SettingsScreen(autoConnect: Boolean, hasConfig: Boolean, deviceId: String?, onAutoConnect: (Boolean) -> Unit, onHome: () -> Unit, onUsage: () -> Unit) {
    PageScaffold {
        BrandHeader(showNotification = false)
        Spacer(Modifier.height(24.dp))
        Text("Settings", color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Control your Nexora experience.", color = TextMuted, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(22.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("OWAMI MTHETHWA", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Text("Organization managed", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
                Text(deviceId ?: "Device ID loading…", color = TextMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 7.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        SettingRow("Configuration status", if (hasConfig) "Approved configuration loaded" else "Waiting for administrator assignment")
        SettingRow("Auto-connect", "Connect when an approved configuration is available") { Switch(checked = autoConnect, onCheckedChange = onAutoConnect) }
        SettingRow("Notifications", "Approval and connection updates")
        SettingRow("Security and privacy", "Nexora protection preferences")
        Spacer(Modifier.height(14.dp))
        InfoCard("VPN configuration is supplied and managed by your administrator. Users cannot upload or import files.")
        Spacer(Modifier.height(8.dp))
        BottomNav(2, onHome = onHome, onUsage = onUsage, onSettings = {})
    }
}

@Composable
private fun PageScaffold(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Navy).navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(18.dp))
        content()
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun BrandHeader(showNotification: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShieldMark(Modifier.size(42.dp))
            Column(Modifier.padding(start = 10.dp)) {
                Text("NEXORA", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("VPN", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
        }
        if (showNotification) Text("◉", color = Cyan, fontSize = 22.sp)
    }
}

@Composable
private fun BrandWordmark() {
    Text("NEXORA VPN", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
}

@Composable
private fun ConnectionOrbital(connection: ConnectionState, hasConfig: Boolean, onTap: () -> Unit) {
    val active = connection == ConnectionState.Connected
    val connecting = connection == ConnectionState.Connecting
    val orbitColor = when {
        active -> Green
        connecting -> Amber
        hasConfig -> Cyan
        else -> Violet
    }
    Box(Modifier.size(202.dp).clickable(onClick = onTap), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(color = Panel.copy(alpha = .68f), radius = size.minDimension / 2 - 5.dp.toPx())
            drawArc(color = orbitColor.copy(alpha = .22f), startAngle = 0f, sweepAngle = 360f, useCenter = false, style = Stroke(12.dp.toPx()))
            drawArc(color = orbitColor, startAngle = -70f, sweepAngle = if (connecting) 120f else 245f, useCenter = false, style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(color = orbitColor.copy(alpha = .10f), radius = 55.dp.toPx())
        }
        Box(Modifier.size(105.dp).clip(CircleShape).background(PanelRaised).border(1.dp, orbitColor.copy(alpha = .7f), CircleShape), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (active) "✓" else "⏻", color = orbitColor, fontSize = 42.sp, fontWeight = FontWeight.Light)
                Text(if (active) "ON" else if (connecting) "…" else "GO", color = orbitColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            }
        }
    }
}

@Composable
private fun LiveSection(onlineUsers: Int?, latencyMs: Int?, serverName: String?, loadPercent: Int?, networkStatus: String?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        SectionLabel("LIVE")
        Text("Real-time network status", color = TextMuted, fontSize = 12.sp)
    }
    Spacer(Modifier.height(9.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        MetricCard("PEOPLE ONLINE", onlineUsers?.toString() ?: "—", "connected", Cyan, Modifier.weight(1f))
        MetricCard("LATENCY", latencyMs?.let { "${it}ms" } ?: "—", "network", Violet, Modifier.weight(1f))
        MetricCard("NODE", serverName ?: "—", networkStatus ?: "awaiting", Cyan, Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    NetworkBar(loadPercent, networkStatus)
}

@Composable
private fun NetworkBar(loadPercent: Int?, status: String?) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(15.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SectionLabel("NETWORK CAPACITY")
                Text(loadPercent?.let { "$it%" } ?: "—", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(9.dp))
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(20.dp)).background(SurfaceNavy)) {
                loadPercent?.let { value ->
                    Box(Modifier.fillMaxWidth(value.coerceIn(0, 100) / 100f).height(10.dp).clip(RoundedCornerShape(20.dp)).background(Brush.horizontalGradient(listOf(Cyan, Violet))))
                }
            }
            Text(status?.uppercase() ?: "WAITING FOR LIVE TELEMETRY", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(top = 7.dp))
        }
    }
}

@Composable
private fun PlanCard(planName: String?, assignmentExpiry: String?, hasConfig: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Cyan.copy(alpha = .12f)), contentAlignment = Alignment.Center) { Text("▣", color = Cyan, fontSize = 22.sp) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("ASSIGNED PLAN", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(planName ?: if (hasConfig) "Nexora plan" else "Awaiting assignment", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                Text(if (assignmentExpiry != null) "Valid until ${assignmentExpiry.take(10)}" else "Administrator-controlled access", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
            }
            if (hasConfig) Text("ACTIVE", color = Green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FeatureCard(label: String, body: String, color: Color) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(color))
            Column(Modifier.padding(start = 12.dp)) {
                Text(label, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(body, color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun ProviderButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier.height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = if (selected) Cyan else TextMuted), border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) Cyan else PanelRaised)) { Text(label, fontSize = 12.sp) }
}

@Composable
private fun MetricCard(label: String, value: String, caption: String, color: Color, modifier: Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = modifier) {
        Column(Modifier.padding(11.dp)) {
            Text(label, color = TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp, maxLines = 1)
            Text(value, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
            Text(caption, color = color, fontSize = 9.sp, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
private fun StatusCard(title: String, subtitle: String, color: Color) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(11.dp).clip(CircleShape).background(color))
            Column(Modifier.padding(start = 13.dp)) {
                Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun EmptyCard(body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Text(body, color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(16.dp)) }
}

@Composable
private fun InfoCard(body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Violet.copy(alpha = .12f)), modifier = Modifier.fillMaxWidth()) { Text(body, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(15.dp)) }
}

@Composable
private fun SettingRow(title: String, subtitle: String, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 15.sp)
            Text(subtitle, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
        trailing?.invoke()
    }
}

@Composable
private fun BottomNav(selected: Int, onHome: () -> Unit, onUsage: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceAround) {
        NavItem("⌂", "Home", selected == 0, onHome)
        NavItem("◔", "Usage", selected == 1, onUsage)
        NavItem("⚙", "Settings", selected == 2, onSettings)
    }
}

@Composable
private fun NavItem(icon: String, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }.padding(horizontal = 18.dp, vertical = 8.dp)) {
        Text(icon, color = if (selected) Cyan else TextMuted, fontSize = 21.sp)
        Text(label, color = if (selected) Cyan else TextMuted, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun SectionLabel(text: String) { Text(text, color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp) }

@Composable
private fun ErrorText(message: String) { Text(message, color = Rose, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) }

@Composable
private fun ShieldMark(modifier: Modifier, active: Boolean = false) {
    Box(modifier.clip(RoundedCornerShape(15.dp)).background(if (active) Green.copy(alpha = .16f) else Cyan.copy(alpha = .10f)).padding(5.dp), contentAlignment = Alignment.Center) {
        Image(painter = painterResource(id = R.drawable.nexora_vpn_icon), contentDescription = "Nexora VPN", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)))
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Cyan,
    unfocusedBorderColor = PanelRaised,
    focusedLabelColor = Cyan,
    unfocusedLabelColor = TextMuted,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = Cyan,
)

private fun connectionTitle(connection: ConnectionState, hasConfig: Boolean): String = when (connection) {
    ConnectionState.Connected -> "Protected"
    ConnectionState.Connecting -> "Connecting securely"
    ConnectionState.Failed -> "Connection failed"
    ConnectionState.Disconnected -> if (hasConfig) "Ready to connect" else "Waiting for approval"
}

private fun connectionSubtitle(connection: ConnectionState, hasConfig: Boolean): String = when (connection) {
    ConnectionState.Connected -> "Your traffic is passing through Nexora"
    ConnectionState.Connecting -> "Starting the administrator-assigned tunnel"
    ConnectionState.Failed -> "The secure tunnel could not start"
    ConnectionState.Disconnected -> if (hasConfig) "Tap the orbital control to connect" else "An administrator must assign your configuration"
}
