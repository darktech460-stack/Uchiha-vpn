package com.uchihavpn

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.math.cos
import kotlin.math.sin

private val Context.appPreferences by preferencesDataStore(name = "uchiha_preferences")
private val WelcomeCompleted = booleanPreferencesKey("welcome_completed")

private val Void = Color(0xFF030303)
private val Charcoal = Color(0xFF111113)
private val Crimson = Color(0xFFE21D3F)
private val SoftCrimson = Color(0xFF8E142B)
private val Mist = Color(0xFFD9D4D2)

private enum class AppStage { Splash, Welcome, Home }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(color = Void) {
                    UchihaApp(preferences = applicationContext)
                }
            }
        }
    }
}

@Composable
private fun UchihaApp(preferences: Context) {
    var stage by remember { mutableStateOf(AppStage.Splash) }
    var returningUser by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        returningUser = preferences.appPreferences.data
            .catch { error ->
                if (error is IOException) emit(emptyPreferences()) else throw error
            }
            .first()[WelcomeCompleted] == true
    }

    AnimatedContent(
        targetState = stage,
        transitionSpec = { fadeIn(tween(420)) togetherWith fadeOut(tween(260)) },
        label = "app_stage"
    ) { currentStage ->
        when (currentStage) {
            AppStage.Splash -> UchihaSplashScreen {
                stage = if (returningUser) AppStage.Home else AppStage.Welcome
            }
            AppStage.Welcome -> UchihaWelcomeScreen {
                scope.launch {
                    preferences.appPreferences.edit { it[WelcomeCompleted] = true }
                    stage = AppStage.Home
                }
            }
            AppStage.Home -> UchihaHomeDestination()
        }
    }
}

@Composable
private fun UchihaSplashScreen(onFinished: () -> Unit) {
    val opening = remember { Animatable(0f) }
    val infinite = rememberInfiniteTransition(label = "splash_motion")
    val particlePhase by infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(12000, easing = LinearEasing)), label = "particle_phase")
    val glowPulse by infinite.animateFloat(0.72f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow_pulse")
    val loaderPhase by infinite.animateFloat(-1f, 1f, infiniteRepeatable(tween(1250, easing = FastOutSlowInEasing)), label = "loader_phase")

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(220)
        opening.animateTo(1f, tween(1600, easing = FastOutSlowInEasing))
        kotlinx.coroutines.delay(380)
        onFinished()
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { drawAtmosphere(particlePhase) }
        Column(Modifier.align(Alignment.Center).padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.width(248.dp).height(190.dp).alpha(opening.value)) { drawAwakenedEye(opening.value, glowPulse) }
            Spacer(Modifier.height(10.dp))
            Text("UCHIHA VPN", color = Color.White.copy(alpha = opening.value), fontSize = 25.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.30.em)
            Spacer(Modifier.height(9.dp))
            Text("AWAKEN THE CONNECTION", color = Mist.copy(alpha = opening.value * 0.72f), fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.28.em)
        }
        Canvas(Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp).width(148.dp).height(3.dp)) { drawLoadingTrack(loaderPhase) }
    }
}

@Composable
private fun UchihaWelcomeScreen(onLetsGo: () -> Unit) {
    val infinite = rememberInfiniteTransition(label = "welcome_motion")
    val moonPulse by infinite.animateFloat(0.86f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "moon_pulse")
    val particles by infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(15000, easing = LinearEasing)), label = "welcome_particles")

    Box(Modifier.fillMaxSize().background(Void)) {
        Canvas(Modifier.fillMaxSize()) { drawWelcomeAtmosphere(particles, moonPulse) }
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text("WELCOME", color = Crimson.copy(alpha = .78f), fontSize = 10.sp, letterSpacing = .42.em)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.width(286.dp).height(246.dp)) { drawAnimeGuardian(moonPulse) }
                Spacer(Modifier.height(18.dp))
                Text("WELCOME TO\nUCHIHA VPN", color = Color.White, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, letterSpacing = .04.em)
                Spacer(Modifier.height(12.dp))
                Text("SECURE. FAST. UNLIMITED.", color = Crimson, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = .25.em, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Text("Awaken the power of a private connection.", color = Mist.copy(alpha = .78f), fontSize = 14.sp, textAlign = TextAlign.Center)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(29.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF9B0E2A), Crimson, Color(0xFF9B0E2A))).let { it }).clickable { onLetsGo() }, contentAlignment = Alignment.Center) {
                    Text("LET'S GO", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = .28.em)
                }
                Spacer(Modifier.height(10.dp))
                Text("YOUR CONNECTION. AWAKENED.", color = Color.White.copy(alpha = .28f), fontSize = 9.sp, letterSpacing = .18.em)
            }
        }
    }
}

@Composable
private fun UchihaHomeDestination() {
    var selectedTab by remember { mutableStateOf(0) }
    val infinite = rememberInfiniteTransition(label = "home_motion")
    val moonPulse by infinite.animateFloat(.84f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "home_moon")

    Box(Modifier.fillMaxSize().background(Void)) {
        Canvas(Modifier.fillMaxSize()) { drawHomeAtmosphere(moonPulse) }
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Canvas(Modifier.width(25.dp).height(25.dp)) { drawMenuIcon() }
                Text("UCHIHA VPN", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .18.em)
                Canvas(Modifier.width(25.dp).height(25.dp)) { drawBellIcon() }
            }
            Spacer(Modifier.height(15.dp))
            Text("PRIVATE CONNECTION", color = Crimson.copy(alpha = .8f), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .24.em)
            Spacer(Modifier.height(4.dp))
            Text("Your connection is waiting to awaken.", color = Mist.copy(alpha = .7f), fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Canvas(Modifier.fillMaxWidth().height(188.dp)) { drawHomeGuardian(moonPulse) }
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier.align(Alignment.CenterHorizontally).width(190.dp).height(190.dp)
                    .clip(RoundedCornerShape(95.dp))
                    .background(Brush.radialGradient(listOf(Color(0xFFEF2946), Color(0xFF940D28), Color(0xFF320612))))
                    .clickable(enabled = false) { },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("DISCONNECTED", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = .13.em)
                    Spacer(Modifier.height(8.dp))
                    Text("CONNECT", color = Color.White.copy(alpha = .7f), fontSize = 10.sp, letterSpacing = .25.em)
                }
            }
            Spacer(Modifier.height(12.dp))
            ApprovalCard()
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusCard(Modifier.weight(1f), title = "SERVER STATUS", value = "UNAVAILABLE", detail = "Awaiting approval")
                StatusCard(Modifier.weight(1f), title = "DATA USAGE", value = "—", detail = "No active session")
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusCard(Modifier.weight(1f), title = "DOWNLOAD", value = "—", detail = "Not connected")
                StatusCard(Modifier.weight(1f), title = "UPLOAD", value = "—", detail = "Not connected")
            }
            Spacer(Modifier.weight(1f))
            HomeBottomNavigation(selectedTab) { selectedTab = it }
        }
    }
}

@Composable
private fun ApprovalCard() {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF111113).copy(alpha = .94f)).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("ACTIVE CONFIGURATION", color = Mist.copy(alpha = .62f), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .16.em)
            Text("PENDING", color = Crimson, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .12.em)
        }
        Spacer(Modifier.height(12.dp))
        Text("WAITING FOR ADMIN APPROVAL", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .04.em)
        Spacer(Modifier.height(6.dp))
        Text("Connection becomes available after an administrator publishes a configuration.", color = Mist.copy(alpha = .56f), fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun StatusCard(modifier: Modifier, title: String, value: String, detail: String) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF0D0D0F).copy(alpha = .92f)).padding(13.dp)) {
        Text(title, color = Mist.copy(alpha = .5f), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = .12.em)
        Spacer(Modifier.height(9.dp))
        Text(value, color = if (value == "—") Mist.copy(alpha = .42f) else Crimson, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .04.em)
        Spacer(Modifier.height(4.dp))
        Text(detail, color = Mist.copy(alpha = .45f), fontSize = 9.sp)
    }
}

@Composable
private fun HomeBottomNavigation(selected: Int, onSelected: (Int) -> Unit) {
    val labels = listOf("HOME", "CONFIGS", "USAGE", "PROFILE")
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEachIndexed { index, label ->
            Column(Modifier.clickable { onSelected(index) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (index == 0) "◉" else "○", color = if (selected == index) Crimson else Mist.copy(alpha = .42f), fontSize = 18.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(3.dp))
                Text(label, color = if (selected == index) Color.White else Mist.copy(alpha = .42f), fontSize = 8.sp, letterSpacing = .12.em)
            }
        }
    }
}

private fun DrawScope.drawHomeAtmosphere(pulse: Float) {
    drawRect(brush = Brush.radialGradient(listOf(Color(0xFF4B0816).copy(alpha = .28f), Color.Transparent), center = Offset(size.width * .52f, size.height * .25f), radius = size.minDimension * .73f))
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFF344E).copy(alpha = .22f * pulse), Color.Transparent)), radius = size.minDimension * .28f, center = Offset(size.width * .72f, size.height * .17f))
    repeat(13) { i ->
        val x = size.width * (.06f + ((i * .17f) % .88f))
        val y = size.height * (.09f + ((i * .21f) % .72f))
        drawCircle(Color(0xFFE21D3F).copy(alpha = .08f + (i % 3) * .025f), 1.5f + i % 3, Offset(x, y))
    }
}

private fun DrawScope.drawHomeGuardian(pulse: Float) {
    val c = Offset(size.width * .72f, size.height * .43f)
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFF5267).copy(alpha = .23f * pulse), Color.Transparent)), radius = 72f, center = c)
    drawCircle(Color(0xFFE21D3F).copy(alpha = .82f), 48f, c)
    drawCircle(Void, 41f, Offset(c.x + 16f, c.y - 5f))
    drawPath(Path().apply { moveTo(c.x - 70f, c.y + 80f); cubicTo(c.x - 40f, c.y + 4f, c.x + 38f, c.y + 2f, c.x + 68f, c.y + 80f); close() }, color = Color(0xFF0D0D10))
    drawCircle(Color(0xFF190407), 10f, Offset(c.x - 18f, c.y + 2f))
    drawCircle(Color(0xFF190407), 10f, Offset(c.x + 18f, c.y + 2f))
    drawCircle(Color(0xFFFF304B), 5f, Offset(c.x - 18f, c.y + 2f))
    drawCircle(Color(0xFFFF304B), 5f, Offset(c.x + 18f, c.y + 2f))
}

private fun DrawScope.drawMenuIcon() {
    repeat(3) { drawLine(Mist.copy(alpha = .72f), Offset(2f, 6f + it * 7f), Offset(size.width - 2f, 6f + it * 7f), 1.6f, StrokeCap.Round) }
}

private fun DrawScope.drawBellIcon() {
    drawArc(Mist.copy(alpha = .72f), 180f, 180f, false, topLeft = Offset(4f, 3f), size = Size(size.width - 8f, size.height - 7f), style = Stroke(width = 1.6f))
    drawLine(Mist.copy(alpha = .72f), Offset(4f, size.height - 6f), Offset(size.width - 4f, size.height - 6f), 1.6f, StrokeCap.Round)
    drawCircle(Crimson, 1.7f, Offset(size.width / 2f, size.height - 2f))
}

private fun DrawScope.drawWelcomeAtmosphere(phase: Float, pulse: Float) {
    drawRect(brush = Brush.radialGradient(listOf(Color(0xFF400A16).copy(alpha = .22f), Color.Transparent), center = Offset(size.width * .5f, size.height * .34f), radius = size.minDimension * .7f))
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFF4358).copy(alpha = .18f * pulse), Color.Transparent)), radius = size.minDimension * .24f, center = Offset(size.width * .5f, size.height * .28f))
    repeat(14) { i ->
        val drift = (phase + i * .073f) % 1f
        val x = size.width * (.08f + ((i * .137f + sin(drift * 6.28f)) % .84f))
        val y = size.height * (.12f + ((drift + i * .06f) % .76f))
        drawCircle(Color(0xFFE21D3F).copy(alpha = .09f + (i % 3) * .025f), radius = 1.5f + i % 3, center = Offset(x, y))
    }
}

private fun DrawScope.drawAnimeGuardian(pulse: Float) {
    val c = Offset(size.width / 2f, size.height * .48f)
    drawCircle(Color(0xFF09090B), size.minDimension * .29f, Offset(c.x, c.y + 12f))
    drawPath(Path().apply { moveTo(c.x - 84f, c.y + 102f); cubicTo(c.x - 72f, c.y + 35f, c.x - 45f, c.y + 18f, c.x, c.y + 24f); cubicTo(c.x + 45f, c.y + 18f, c.x + 72f, c.y + 35f, c.x + 84f, c.y + 102f); close() }, color = Color(0xFF0F1014))
    drawPath(Path().apply { moveTo(c.x - 64f, c.y - 8f); cubicTo(c.x - 48f, c.y - 80f, c.x + 58f, c.y - 80f, c.x + 70f, c.y - 2f); cubicTo(c.x + 35f, c.y - 40f, c.x - 35f, c.y - 40f, c.x - 64f, c.y - 8f); close() }, color = Color(0xFF19171C))
    drawLine(Crimson.copy(alpha = .65f), Offset(c.x - 46f, c.y - 7f), Offset(c.x - 12f, c.y - 12f), 3f, StrokeCap.Round)
    drawLine(Crimson.copy(alpha = .65f), Offset(c.x + 12f, c.y - 12f), Offset(c.x + 46f, c.y - 7f), 3f, StrokeCap.Round)
    drawCircle(Color(0xFFFF304B).copy(alpha = .32f * pulse), 55f, Offset(c.x, c.y - 5f))
    drawCircle(Color(0xFFE21D3F), 9f, Offset(c.x - 19f, c.y - 8f))
    drawCircle(Color(0xFFE21D3F), 9f, Offset(c.x + 19f, c.y - 8f))
    drawCircle(Color(0xFF070205), 3f, Offset(c.x - 19f, c.y - 8f))
    drawCircle(Color(0xFF070205), 3f, Offset(c.x + 19f, c.y - 8f))
    drawLine(Color(0xFFB71935).copy(alpha = .65f), Offset(c.x - 37f, c.y + 26f), Offset(c.x + 37f, c.y + 26f), 2f, StrokeCap.Round)
    drawCircle(Color(0xFFFF5C6E).copy(alpha = .7f), 2f, Offset(c.x - 56f, c.y - 122f))
    drawCircle(Color(0xFFFF5C6E).copy(alpha = .45f), 2f, Offset(c.x + 58f, c.y - 110f))
}

private fun DrawScope.drawAtmosphere(phase: Float) {
    drawRect(brush = Brush.radialGradient(listOf(Color(0xFF26070D).copy(alpha = .24f), Color.Transparent), center = Offset(size.width * .5f, size.height * .44f), radius = size.minDimension * .76f))
    val seed = floatArrayOf(.12f, .19f, .29f, .37f, .48f, .58f, .67f, .76f, .84f, .91f)
    seed.forEachIndexed { index, anchor ->
        val drift = (phase * (if (index % 2 == 0) 1f else -.7f) + index * .11f) % 1f
        drawCircle(Crimson.copy(alpha = .12f + (index % 4) * .035f), 1.2f + (index % 3) * .75f, Offset(size.width * (anchor + sin(drift * 6.283f + index) * .035f), size.height * (.18f + ((drift + 1f) % 1f) * .68f)))
    }
    drawCircle(brush = Brush.radialGradient(listOf(SoftCrimson.copy(alpha = .055f), Color.Transparent)), radius = size.minDimension * .22f, center = Offset(size.width * (.25f + phase * .12f), size.height * .38f))
    drawCircle(brush = Brush.radialGradient(listOf(SoftCrimson.copy(alpha = .045f), Color.Transparent)), radius = size.minDimension * .28f, center = Offset(size.width * (.78f - phase * .08f), size.height * .65f))
}

private fun DrawScope.drawAwakenedEye(openProgress: Float, pulse: Float) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val eyeWidth = size.width * .78f
    val eyeHeight = size.height * (.18f + .35f * openProgress)
    val left = center.x - eyeWidth / 2f
    val right = center.x + eyeWidth / 2f
    val top = center.y - eyeHeight / 2f
    val bottom = center.y + eyeHeight / 2f
    if (openProgress > .15f) drawCircle(brush = Brush.radialGradient(listOf(Crimson.copy(alpha = .18f * pulse), Color.Transparent)), radius = size.minDimension * .50f, center = center)
    val almond = Path().apply { moveTo(left, center.y); cubicTo(left + eyeWidth * .18f, top, right - eyeWidth * .18f, top, right, center.y); cubicTo(right - eyeWidth * .18f, bottom, left + eyeWidth * .18f, bottom, left, center.y); close() }
    drawPath(almond, color = Charcoal, style = Stroke(width = 2.2f))
    drawPath(almond, color = Crimson.copy(alpha = .82f), style = Stroke(width = 1.1f))
    val irisRadius = size.minDimension * (.105f + .018f * openProgress)
    drawCircle(Color(0xFF190407), irisRadius * 1.34f, center)
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFF3A50), Crimson, Color(0xFF4A0712))), radius = irisRadius, center = center)
    drawCircle(Color(0xFF080102), irisRadius * .34f, center)
    repeat(3) { index ->
        val angle = index * 2.094f - 1.15f
        val tomoeCenter = Offset(center.x + cos(angle) * irisRadius * .68f, center.y + sin(angle) * irisRadius * .68f)
        drawCircle(Color(0xFF120104), irisRadius * .19f, tomoeCenter)
    }
}

private fun DrawScope.drawLoadingTrack(phase: Float) {
    drawRoundRect(color = Color.White.copy(alpha = .10f), cornerRadius = CornerRadius(4f, 4f))
    val start = ((phase + 1f) / 2f) * size.width * 1.35f - size.width * .35f
    drawRoundRect(brush = Brush.horizontalGradient(listOf(Color.Transparent, Crimson.copy(alpha = .86f), Color.Transparent), startX = start - size.width * .35f, endX = start + size.width * .35f), size = Size(size.width, size.height), cornerRadius = CornerRadius(4f, 4f))
}
