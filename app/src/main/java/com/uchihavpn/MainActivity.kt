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
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.uchihavpn.engine.XrayVpnService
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
private val Panel = Color(0xFF10203B)
private val Cyan = Color(0xFF59E1FF)
private val Violet = Color(0xFF8B7CFF)
private val Green = Color(0xFF4DDB9A)
private val Amber = Color(0xFFFFC857)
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



    LaunchedEffect(Unit) {
        val prefs = context.preferences.data.first()
        config = prefs[ConfigKey]
        requested = prefs[RequestedKey] == true
        deviceId = prefs[DeviceIdKey] ?: UUID.randomUUID().toString().also { id -> context.preferences.edit { it[DeviceIdKey] = id } }
        provisionToken = prefs[ProvisionTokenKey]
        planName = prefs[PlanNameKey]
        assignmentExpiry = prefs[AssignmentExpiryKey]
        autoConnect = prefs[AutoConnectKey] == true
        if (provisionToken != null) {
            NexoraApi.provision(provisionToken!!).onSuccess { state ->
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
                        context.preferences.edit { prefs ->
                            state.payload?.let { prefs[ConfigKey] = it }
                            state.planName?.let { prefs[PlanNameKey] = it }
                            state.expiresAt?.let { prefs[AssignmentExpiryKey] = it }
                        }
                    }
                    "revoked", "blocked" -> {
                        config = null
                        context.preferences.edit { it.remove(ConfigKey) }
                    }
                }
            }
        }
        delay(900)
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
                            screen = Screen.Home
                            scope.launch { context.preferences.edit { prefs -> state.payload?.let { prefs[ConfigKey] = it }; state.planName?.let { prefs[PlanNameKey] = it }; state.expiresAt?.let { prefs[AssignmentExpiryKey] = it } } }
                        }
                        "revoked", "blocked" -> errorMessage = state.reason ?: "Access is not available for this device."
                    }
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
                        if (voucherCode.isBlank()) { errorMessage = "Enter your voucher code before submitting."; return@let }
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
                onAutoConnect = { enabled -> autoConnect = enabled; scope.launch { context.preferences.edit { it[AutoConnectKey] = enabled } } },
                onHome = { screen = Screen.Home },
                onUsage = { screen = Screen.Usage }
            )
        }
    }
}

@Composable private fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ShieldMark(Modifier.size(92.dp))
            Spacer(Modifier.height(24.dp))
            Text("NEXORA VPN", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Spacer(Modifier.height(10.dp))
            Text("Securing your connection...", color = TextMuted, fontSize = 14.sp)
            Spacer(Modifier.height(18.dp))
            Text("Loading organization settings", color = Cyan, fontSize = 12.sp)
        }
    }
}

@Composable private fun WelcomeScreen(deviceId: String?, paymentProvider: String, voucherCode: String, onPaymentProvider: (String) -> Unit, onVoucherCode: (String) -> Unit, busy: Boolean, errorMessage: String?, onRequest: () -> Unit) {
    PageScaffold(title = "Welcome to Nexora VPN", subtitle = "Secure access managed by your organization") {
        ShieldMark(Modifier.size(116.dp).align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(28.dp))
        Text("Private access, managed by Nexora.", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(22.dp))
        Feature("Configuration supplied by admin")
        Feature("Protected on approved networks")
        Feature("No manual server setup required")
        Spacer(Modifier.height(18.dp))
        Text("Your device ID", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(deviceId ?: "Loading device ID…", color = Cyan, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(16.dp))
        Text("Payment method", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            OutlinedButton(onClick = { onPaymentProvider("onevoucher") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(contentColor = if (paymentProvider == "onevoucher") Cyan else TextMuted)) { Text("1Voucher") }
            OutlinedButton(onClick = { onPaymentProvider("ott") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(contentColor = if (paymentProvider == "ott") Cyan else TextMuted)) { Text("OTT Voucher") }
        }
        OutlinedTextField(value = voucherCode, onValueChange = onVoucherCode, singleLine = true, label = { Text("Voucher code") }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = .72f)), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Your voucher and device ID are sent securely for administrator verification. Entry does not approve payment automatically.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(14.dp)) }
        Spacer(Modifier.height(28.dp))
        Button(onClick = onRequest, enabled = !busy, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Navy)) { Text(if (busy) "Sending request..." else "Request access", fontWeight = FontWeight.Bold) }
        if (!errorMessage.isNullOrBlank()) Text(errorMessage, color = Color(0xFFFF9BA9), fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable private fun PendingScreen(planName: String?, errorMessage: String?, onBack: () -> Unit) {
    PageScaffold(title = "Waiting for approval", subtitle = "Your request is being reviewed") {
        Spacer(Modifier.height(34.dp))
        Box(Modifier.size(124.dp).align(Alignment.CenterHorizontally).clip(CircleShape).background(Amber.copy(alpha = .16f)), contentAlignment = Alignment.Center) { Text("◷", color = Amber, fontSize = 64.sp) }
        Spacer(Modifier.height(28.dp))
        Text("Waiting for admin approval", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Text("An administrator must approve your access and supply the Nexora VPN configuration before you can connect.", color = TextMuted, fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        StatusCard("Request sent", "Approval pending", Amber)
        Text(planName?.let { "Assigned plan: $it" } ?: "Your administrator will securely provide the configuration after approval.", color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
        if (!errorMessage.isNullOrBlank()) Text(errorMessage, color = Color(0xFFFF9BA9), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        Spacer(Modifier.height(10.dp)); Text("Back", color = Cyan, modifier = Modifier.align(Alignment.CenterHorizontally).clickable { onBack() }.padding(12.dp))
    }
}

@Composable private fun HomeScreen(connection: ConnectionState, hasConfig: Boolean, errorMessage: String?, onlineUsers: Int?, loadPercent: Int?, latencyMs: Int?, networkStatus: String?, serverName: String?, assignmentExpiry: String?, onConnect: () -> Unit, onDisconnect: () -> Unit, onUsage: () -> Unit, onSettings: () -> Unit) {
    PageScaffold(title = "Good morning, Owami", subtitle = "Nexora VPN") {
        StatusCard(when (connection) { ConnectionState.Connected -> "Connected"; ConnectionState.Connecting -> "Connecting"; ConnectionState.Failed -> "Connection failed"; ConnectionState.Disconnected -> if (hasConfig) "Ready to connect" else "Waiting for admin approval" }, when (connection) { ConnectionState.Connected -> "Protected by your organization"; ConnectionState.Connecting -> "Starting secure tunnel"; ConnectionState.Failed -> "Check your configuration and try again"; ConnectionState.Disconnected -> if (hasConfig) "Approved configuration available" else "Configuration not available" }, when (connection) { ConnectionState.Connected -> Green; ConnectionState.Connecting -> Cyan; ConnectionState.Failed -> Color(0xFFFF7185); ConnectionState.Disconnected -> Amber })
        Spacer(Modifier.height(24.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ShieldMark(Modifier.size(176.dp), active = connection == ConnectionState.Connected) }
        Spacer(Modifier.height(18.dp))
        Text(if (connection == ConnectionState.Connected) "Protected" else "Not protected", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(20.dp))
        if (connection == ConnectionState.Connected) Button(onClick = onDisconnect, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263753))) { Text("Disconnect", color = TextPrimary) }
        else Button(onClick = onConnect, enabled = hasConfig && connection != ConnectionState.Connecting, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Navy)) { Text(if (connection == ConnectionState.Connecting) "Connecting..." else "Connect securely", fontWeight = FontWeight.Bold) }
        if (!errorMessage.isNullOrBlank()) Text(errorMessage, color = Color(0xFFFF9BA9), fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
        Spacer(Modifier.height(18.dp))
        if (hasConfig) {
            Text("LIVE NETWORK", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) { SmallInfo("PEOPLE ONLINE", onlineUsers?.toString() ?: "—", Modifier.weight(1f)); SmallInfo("LATENCY", latencyMs?.let { "${it}ms" } ?: "—", Modifier.weight(1f)); SmallInfo("NODE", serverName ?: "—", Modifier.weight(1f)) }
            Spacer(Modifier.height(10.dp))
            NetworkBar(loadPercent = loadPercent ?: 0, status = networkStatus ?: "checking")
            Text("Network load ${loadPercent?.let { "$it%" } ?: "checking"} · ${networkStatus ?: "checking"}${assignmentExpiry?.let { " · valid until ${it.take(10)}" } ?: ""}", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) { SmallInfo("NETWORK", "Pending", Modifier.weight(1f)); SmallInfo("STATUS", "Standby", Modifier.weight(1f)) }
        Spacer(Modifier.weight(1f)); BottomNav(0, onHome = {}, onUsage = onUsage, onSettings = onSettings)
    }
}

@Composable private fun UsageScreen(onHome: () -> Unit, onSettings: () -> Unit) {
    PageScaffold(title = "Usage", subtitle = "Your protection activity") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) { SmallInfo("PROTECTED TIME", "0h 00m", Modifier.weight(1f)); SmallInfo("DATA SECURED", "0 MB", Modifier.weight(1f)) }
        Spacer(Modifier.height(18.dp)); StatusCard("This week", "Connect to begin collecting usage", Violet)
        Spacer(Modifier.height(18.dp)); Text("Connection history", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp)); Text("Your real sessions will appear here after the first successful connection.", color = TextMuted, fontSize = 14.sp)
        Spacer(Modifier.weight(1f)); BottomNav(1, onHome = onHome, onUsage = {}, onSettings = onSettings)
    }
}

@Composable private fun SettingsScreen(autoConnect: Boolean, hasConfig: Boolean, onAutoConnect: (Boolean) -> Unit, onHome: () -> Unit, onUsage: () -> Unit) {
    PageScaffold(title = "Settings", subtitle = "Nexora VPN preferences") {
        Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp)) { Text("Owami Mthethwa", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold); Text("Organization managed", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) } }
        Spacer(Modifier.height(16.dp)); SettingRow("Configuration", if (hasConfig) "Approved configuration loaded" else "Waiting for admin approval")
        SettingRow("Auto-connect on approved networks", "Connect automatically when allowed") { Switch(checked = autoConnect, onCheckedChange = onAutoConnect) }
        SettingRow("Notifications", "Connection and approval updates")
        SettingRow("Security and privacy", "Protection preferences")
        Spacer(Modifier.height(12.dp)); Text("VPN configuration is supplied and managed by your administrator.", color = TextMuted, fontSize = 12.sp)
        Spacer(Modifier.weight(1f)); BottomNav(2, onHome = onHome, onUsage = onUsage, onSettings = {})
    }
}

@Composable private fun PageScaffold(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) { Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).navigationBarsPadding().verticalScroll(rememberScrollState())) { Spacer(Modifier.height(28.dp)); Text(title, color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold); Text(subtitle, color = TextMuted, fontSize = 14.sp, modifier = Modifier.padding(top = 5.dp)); Spacer(Modifier.height(24.dp)); Column(Modifier.fillMaxWidth(), content = content) } }
@Composable private fun Feature(text: String) { Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text("✓", color = Cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.width(12.dp)); Text(text, color = TextPrimary, fontSize = 15.sp) } }
@Composable private fun StatusCard(title: String, subtitle: String, color: Color) { Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(12.dp).clip(CircleShape).background(color)); Spacer(Modifier.width(14.dp)); Column { Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold); Text(subtitle, color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp)) } } } }
@Composable private fun SmallInfo(label: String, value: String, modifier: Modifier = Modifier) { Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = modifier) { Column(Modifier.padding(14.dp)) { Text(label, color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(value, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp)) } } }
@Composable private fun NetworkBar(loadPercent: Int, status: String) { val safeLoad = loadPercent.coerceIn(0, 100); val color = when { status == "offline" || status == "maintenance" -> Color(0xFFFF7185); safeLoad >= 80 || status == "degraded" -> Amber; else -> Green }; Column { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("NETWORK CAPACITY", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(status.uppercase(), color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold) }; Spacer(Modifier.height(6.dp)); Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)).background(Panel)) { Box(Modifier.fillMaxWidth(safeLoad / 100f).height(8.dp).clip(RoundedCornerShape(99.dp)).background(color)) } } }
@Composable private fun SettingRow(title: String, subtitle: String, trailing: (@Composable () -> Unit)? = null) { Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(title, color = TextPrimary, fontSize = 15.sp); Text(subtitle, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }; trailing?.invoke() } }
@Composable private fun BottomNav(selected: Int, onHome: () -> Unit, onUsage: () -> Unit, onSettings: () -> Unit) { Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.SpaceAround) { NavItem("Home", selected == 0, onHome); NavItem("Usage", selected == 1, onUsage); NavItem("Settings", selected == 2, onSettings) } }
@Composable private fun NavItem(label: String, selected: Boolean, onClick: () -> Unit) { Text(label, color = if (selected) Cyan else TextMuted, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.clickable { onClick() }.padding(10.dp)) }
@Composable private fun ShieldMark(modifier: Modifier, active: Boolean = false) { Box(modifier.clip(RoundedCornerShape(32.dp)).background(if (active) Green.copy(alpha = .18f) else Violet.copy(alpha = .16f)).padding(18.dp), contentAlignment = Alignment.Center) { androidx.compose.foundation.Image(painter = painterResource(id = R.drawable.nexora_vpn_icon), contentDescription = "Nexora VPN", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))) } }
