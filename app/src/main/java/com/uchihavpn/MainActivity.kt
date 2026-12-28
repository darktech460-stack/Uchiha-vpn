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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
    var welcomeCompleted by remember { mutableStateOf<Boolean?>(null) }
    var splashFinished by remember { mutableStateOf(false) }
    var completingWelcome by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        welcomeCompleted = preferences.appPreferences.data
            .catch { error ->
                if (error is IOException) emit(emptyPreferences()) else throw error
            }
            .first()[WelcomeCompleted] == true
    }

    LaunchedEffect(splashFinished, welcomeCompleted) {
        val savedStatus = welcomeCompleted
        if (splashFinished && savedStatus != null && stage == AppStage.Splash) {
            stage = if (savedStatus) AppStage.Home else AppStage.Welcome
        }
    }

    when (stage) {
        AppStage.Splash -> UchihaSplashScreen { splashFinished = true }
        AppStage.Welcome -> UchihaWelcomeScreen {
            if (!completingWelcome) {
                completingWelcome = true
                scope.launch {
                    preferences.appPreferences.edit { it[WelcomeCompleted] = true }
                    stage = AppStage.Home
                }
            }
        }
        AppStage.Home -> UchihaHomeDestination()
    }
}

@Composable
private fun UchihaSplashScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        onFinished()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Image(
            painter = painterResource(id = R.drawable.uchiha_splash_reference),
            contentDescription = "UCHIHA VPN splash screen",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
private fun UchihaWelcomeScreen(onLetsGo: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Image(
            painter = painterResource(id = R.drawable.uchiha_welcome_reference),
            contentDescription = "Welcome to UCHIHA VPN",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )

        // Transparent hit areas preserve the real app actions without altering the supplied artwork.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 6.dp)
                .width(96.dp)
                .height(72.dp)
                .clickable { onLetsGo() }
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 38.dp, end = 38.dp, bottom = 112.dp)
                .fillMaxWidth()
                .height(96.dp)
                .clickable { onLetsGo() }
        )
    }
}

@Composable
private fun UchihaHomeDestination() {
    var selectedTab by remember { mutableStateOf(0) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Image(
            painter = painterResource(id = R.drawable.uchiha_home_reference),
            contentDescription = "UCHIHA VPN Home",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )

        // Invisible hit regions keep the reference artwork unchanged while preserving real app controls.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-92).dp)
                .fillMaxWidth(.52f)
                .aspectRatio(1f)
                .clickable(enabled = false) { }
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 18.dp, end = 18.dp, bottom = 4.dp)
                .fillMaxWidth()
                .height(92.dp)
        ) {
            Row(Modifier.fillMaxSize()) {
                repeat(4) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { selectedTab = index }
                    )
                }
            }
        }
    }
}

@Composable
private fun ApprovalCard() {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).border(1.dp, Crimson.copy(alpha = .48f), RoundedCornerShape(22.dp)).background(Color(0xFF111113).copy(alpha = .96f)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("✓", color = Crimson, fontSize = 38.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("ACTIVE CONFIGURATION", color = Mist.copy(alpha = .62f), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .16.em)
        }
        Spacer(Modifier.height(5.dp))
        Text("WAITING FOR ADMIN APPROVAL", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text("You’ll be notified once approved.", color = Mist.copy(alpha = .62f), fontSize = 11.sp)
        }
        Text("◷\nPENDING", color = Color(0xFFFFB229), fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ServerCard() {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).border(1.dp, Crimson.copy(alpha = .52f), RoundedCornerShape(22.dp)).background(Charcoal.copy(alpha = .82f)).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(42.dp).height(42.dp).clip(RoundedCornerShape(13.dp)).background(Crimson.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
            Text("◉", color = Crimson, fontSize = 23.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("SERVER", color = Mist.copy(alpha = .5f), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = .18.em)
            Spacer(Modifier.height(4.dp))
            Text("SERVER NOT PUBLISHED", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text("VLESS + TLS  •  UNAVAILABLE", color = Mist.copy(alpha = .58f), fontSize = 10.sp)
        }
        Text("›", color = Color.White, fontSize = 28.sp)
    }
}

@Composable
private fun StatusCard(modifier: Modifier, title: String, value: String, detail: String, icon: String) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFF0D0D0F).copy(alpha = .94f)).padding(13.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Mist.copy(alpha = .5f), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = .12.em)
            Text(icon, color = Crimson.copy(alpha = .82f), fontSize = 18.sp)
        }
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

private fun DrawScope.drawReferenceHero(pulse: Float) {
    val moon = Offset(size.width * .73f, size.height * .43f)
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFF1D38).copy(alpha = .78f * pulse), Color(0xFF8F071C).copy(alpha = .48f), Color.Transparent)), radius = size.height * .46f, center = moon)
    drawCircle(Color(0xFF650615).copy(alpha = .42f), size.height * .34f, moon)
    repeat(16) { index ->
        val angle = index * .74f
        val radius = size.height * (.20f + (index % 4) * .04f)
        drawCircle(Color(0xFFFF5462).copy(alpha = .12f), 1.4f + index % 3, Offset(moon.x + cos(angle) * radius, moon.y + sin(angle) * radius))
    }
    val shoulder = Path().apply {
        moveTo(size.width * .47f, size.height)
        cubicTo(size.width * .48f, size.height * .63f, size.width * .60f, size.height * .44f, size.width * .78f, size.height * .47f)
        cubicTo(size.width * .92f, size.height * .52f, size.width * .96f, size.height * .78f, size.width, size.height)
        close()
    }
    drawPath(shoulder, color = Color(0xFF070609))
    drawPath(Path().apply {
        moveTo(size.width * .58f, size.height * .48f)
        cubicTo(size.width * .63f, size.height * .20f, size.width * .82f, size.height * .18f, size.width * .85f, size.height * .50f)
        cubicTo(size.width * .76f, size.height * .37f, size.width * .66f, size.height * .38f, size.width * .58f, size.height * .48f)
        close()
    }, color = Color(0xFF111014))
    drawCircle(Color(0xFFFF304B).copy(alpha = .86f), 3f, Offset(size.width * .72f, size.height * .38f))
    drawCircle(Color(0xFFFF304B).copy(alpha = .62f), 2.2f, Offset(size.width * .78f, size.height * .39f))
    drawLine(Crimson.copy(alpha = .44f), Offset(size.width * .04f, size.height * .75f), Offset(size.width * .28f, size.height * .66f), 2f, StrokeCap.Round)
    drawLine(Crimson.copy(alpha = .28f), Offset(size.width * .03f, size.height * .79f), Offset(size.width * .22f, size.height * .73f), 1.2f, StrokeCap.Round)
}

private fun DrawScope.drawUchihaCrest() {
    drawArc(Crimson, 180f, 180f, true, topLeft = Offset(size.width * .10f, size.height * .04f), size = Size(size.width * .80f, size.height * .58f))
    drawPath(Path().apply {
        moveTo(size.width * .27f, size.height * .48f)
        lineTo(size.width * .73f, size.height * .48f)
        lineTo(size.width * .62f, size.height * .82f)
        cubicTo(size.width * .50f, size.height * .98f, size.width * .38f, size.height * .98f, size.width * .27f, size.height * .82f)
        close()
    }, color = Mist)
}

private fun DrawScope.drawSettingsIcon() {
    drawCircle(Mist, size.minDimension * .28f, Offset(size.width / 2f, size.height / 2f), style = Stroke(width = 2f))
    repeat(8) { index ->
        val angle = index * .785f
        val inner = Offset(size.width / 2f + cos(angle) * size.minDimension * .29f, size.height / 2f + sin(angle) * size.minDimension * .29f)
        val outer = Offset(size.width / 2f + cos(angle) * size.minDimension * .43f, size.height / 2f + sin(angle) * size.minDimension * .43f)
        drawLine(Mist, inner, outer, 2f, StrokeCap.Round)
    }
    drawCircle(Mist, size.minDimension * .08f, Offset(size.width / 2f, size.height / 2f))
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
