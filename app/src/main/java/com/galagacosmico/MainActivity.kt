package com.galagacosmico

import android.os.Bundle
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.isActive
import kotlin.math.*
import kotlin.random.Random

private val SPACE = Color(0xFF07061A)
private val CYAN = Color(0xFF4DE8FF)
private val PINK = Color(0xFFFF5CC8)
private val GOLD = Color(0xFFFFD23F)
private val RED = Color(0xFFFF4D6D)
private val GREEN = Color(0xFF3DFF9A)
private val ORANGE = Color(0xFFFF8A3D)
private val PURPLE = Color(0xFFB06BFF)

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val prefs = getSharedPreferences("galaga_cosmico", MODE_PRIVATE)
  window.statusBarColor = android.graphics.Color.rgb(7, 6, 26)
  window.navigationBarColor = android.graphics.Color.rgb(7, 6, 26)
  setContent {
   MaterialTheme(colorScheme = darkColorScheme(background = SPACE, surface = Color(0xFF11102B), primary = CYAN)) {
    GalagaApp(prefs.getInt("best", 0)) { prefs.edit().putInt("best", it).apply() }
   }
  }
 }
}

@Composable
private fun GalagaApp(initialBest: Int, saveBest: (Int) -> Unit) {
 val game = remember { ArcadeGame(initialBest) }
 var page by remember { mutableStateOf("home") }
 var sfx by remember { mutableStateOf(true) }
 val tone = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 65) }
 DisposableEffect(Unit) { onDispose { tone.release() } }
 var speed by remember { mutableFloatStateOf(440f) }
 var refresh by remember { mutableIntStateOf(0) }

 LaunchedEffect(Unit) {
  var previous = withFrameNanos { it }
  while (isActive) {
   val now = withFrameNanos { it }
   game.update(((now - previous) / 1_000_000_000f).coerceIn(0f, .05f))
   previous = now
   if (game.best > initialBest) saveBest(game.best)
   refresh++
  }
 }

 Box(Modifier.fillMaxSize().background(SPACE), contentAlignment = Alignment.Center) {
  if (refresh == Int.MIN_VALUE) Spacer(Modifier.size(0.dp))
  Canvas(Modifier.fillMaxSize()
   .pointerInput(game.status) { detectTapGestures { if (game.status == "PLAYING") { game.fire(); if (sfx) tone.startTone(ToneGenerator.TONE_PROP_BEEP, 70) } } }
   .pointerInput(game.status) {
    detectDragGestures { change, drag ->
     change.consume()
     if (game.status == "PLAYING") game.move(drag.x / size.width * 360f, drag.y / size.width * 360f)
    }
   }
  ) {
   val scale = size.width / 360f
   game.draw(this, scale, size.height / scale)
  }

  when (game.status) {
   "MENU" -> when (page) {
    "home" -> ArcadePanel("ASALTO\nESTELAR", "50 niveles, un jefe cada 10 y una sola nave.",
     listOf("JUGAR", "INSTRUCCIONES", "CONFIGURACIÓN", "RÉCORDS"), { choice ->
      when (choice) {
       "JUGAR" -> { game.start(); page = "home" }
       "INSTRUCCIONES" -> page = "instructions"
       "CONFIGURACIÓN" -> page = "settings"
       else -> page = "records"
      }
     }, "RÉCORD " + "%06d".format(game.best))
    "instructions" -> InfoPanel("INSTRUCCIONES",
     "CONTROLES\nArrastra para mover la nave. Toca la pantalla o FUEGO para disparar.\n\nENEMIGOS\nBásico: 10 pts · Rápido: 20 pts\nZigzag: 25 pts · Cazador: 40 pts\nAcorazado: 50 pts\n\nMEJORAS\nTriple disparo, ráfaga, escudo y vida extra.\n\nJEFES\nAparece uno cada 10 niveles.\n\nNIVELES\n50 niveles con dificultad progresiva.") { page = "home" }
    "settings" -> Column(Modifier.fillMaxWidth().padding(28.dp).background(Color(0xEE090821)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
     NeonTitle("CONFIGURACIÓN")
     SettingSwitch("Sonido de disparo", sfx) { sfx = it }
     Text("Velocidad de proyectiles", color = Color.White)
     Row {
      listOf("Lenta" to 300f, "Normal" to 440f, "Rápida" to 600f).forEach { pair ->
       TextButton(onClick = { speed = pair.second; game.bulletSpeed = pair.second }) {
        Text(pair.first, color = if (speed == pair.second) CYAN else Color.White)
       }
      }
     }
     NeonButton("VOLVER", Modifier.fillMaxWidth()) { page = "home" }
    }
    else -> InfoPanel("RÉCORDS", "MEJOR PUNTUACIÓN\n" + "%06d".format(game.best)) { page = "home" }
   }
   "PAUSED" -> ArcadePanel("PAUSA", "", listOf("REANUDAR", "REINICIAR", "SALIR AL MENÚ"), {
    when (it) { "REANUDAR" -> game.resume(); "REINICIAR" -> game.start(); else -> { game.toMenu(); page = "home" } }
   })
   "GAME_OVER", "VICTORY" -> ArcadePanel(if (game.status == "VICTORY") "¡VICTORIA!" else "FIN DEL JUEGO",
    "PUNTOS " + "%06d".format(game.score) + "\nNIVEL " + game.level + "\nBAJAS " + game.kills,
    listOf("VOLVER A JUGAR", "MENÚ PRINCIPAL"), {
     if (it == "VOLVER A JUGAR") game.start() else { game.toMenu(); page = "home" }
    })
  }

  if (game.status == "PLAYING") {
   Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
     HudValue("PUNTOS", "%06d".format(game.score), CYAN)
     HudValue("NIVEL", game.level.toString() + "/50", GOLD)
     HudValue("VIDAS", "♥".repeat(game.lives.coerceAtLeast(0)), PINK)
     TextButton(onClick = { game.status = "PAUSED" }) { Text("Ⅱ", color = Color.White, fontSize = 22.sp) }
    }
    Text("RÉCORD " + "%06d".format(game.best) + "     BALAS ×" + (1 + (game.level - 1) / 5), color = Color.LightGray, fontSize = 11.sp)
    val active = listOf(if (game.triple > 0) "TRIPLE" else "", if (game.rapid > 0) "RÁFAGA" else "", if (game.shield) "ESCUDO" else "").filter { it.isNotEmpty() }.joinToString("   ")
    Text(active, color = GOLD, fontSize = 11.sp)
   }
   NeonButton("FUEGO", Modifier.align(Alignment.BottomEnd).padding(16.dp)) { game.fire(); if (sfx) tone.startTone(ToneGenerator.TONE_PROP_BEEP, 70) }
  }
 }
}

@Composable private fun ArcadePanel(title: String, subtitle: String, choices: List<String>, action: (String) -> Unit, footer: String = "") {
 Column(Modifier.fillMaxWidth().padding(30.dp).background(Color(0xE6090821)).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
  Text("★ ARCADE ★", color = GOLD, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
  Spacer(Modifier.height(16.dp))
  Text(title, color = CYAN, fontSize = 38.sp, lineHeight = 42.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
  if (subtitle.isNotBlank()) Text(subtitle, color = Color.LightGray, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
  Spacer(Modifier.height(20.dp))
  choices.forEach { label -> NeonButton(label, Modifier.fillMaxWidth()) { action(label) } }
  if (footer.isNotBlank()) Text(footer, color = Color.LightGray, modifier = Modifier.padding(top = 14.dp), fontWeight = FontWeight.Bold)
 }
}
@Composable private fun InfoPanel(title: String, body: String, back: () -> Unit) {
 Column(Modifier.fillMaxWidth().padding(24.dp).background(Color(0xEE090821)).padding(22.dp)) {
  NeonTitle(title)
  Text(body, color = Color.White, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(vertical = 18.dp))
  NeonButton("VOLVER", Modifier.fillMaxWidth(), back)
 }
}
@Composable private fun NeonTitle(text: String) { Text(text, color = CYAN, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp) }
@Composable private fun NeonButton(text: String, modifier: Modifier = Modifier, action: () -> Unit) {
 TextButton(onClick = action, modifier = modifier.padding(vertical = 2.dp)) { Text("▸ " + text, color = CYAN, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
}
@Composable private fun SettingSwitch(label: String, checked: Boolean, change: (Boolean) -> Unit) {
 Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
  Text(label, color = Color.White); Spacer(Modifier.weight(1f)); Switch(checked, change)
 }
}
@Composable private fun HudValue(label: String, value: String, tint: Color) {
 Column { Text(label, color = Color.LightGray, fontSize = 10.sp); Text(value, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Black) }
}

private data class Projectile(var x: Float, var y: Float, var vy: Float, var damage: Int = 1, var enemy: Boolean = false)
private data class Alien(var x: Float, var y: Float, val kind: Int, var hp: Int, val speed: Float, var vx: Float, val points: Int)
private data class Power(var x: Float, var y: Float, val kind: Int)
private data class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val color: Color)

private class ArcadeGame(var best: Int) {
 var status = "MENU"
 var score = 0; private set
 var level = 1; private set
 var kills = 0; private set
 var lives = 3; private set
 var bulletSpeed = 440f
 var triple = 0f; private set
 var rapid = 0f; private set
 var shield = false; private set
 private var px = 180f; private var py = 555f
 private var cooldown = 0f; private var invulnerable = 0f
 private var spawnTimer = 1f; private var levelKills = 0
 private var phase = 0
 private var bossHp = 0f; private var bossMax = 1f; private var bossX = 120f; private var bossY = 78f; private var bossDir = 1f
 private val shots = mutableListOf<Projectile>()
 private val aliens = mutableListOf<Alien>()
 private val powers = mutableListOf<Power>()
 private val particles = mutableListOf<Particle>()
 private val stars = List(90) { Offset(Random.nextFloat() * 360f, Random.nextFloat() * 720f) to Random.nextFloat() }

 fun start() {
  score = 0; level = 1; kills = 0; lives = 3; px = 180f; py = 555f
  triple = 0f; rapid = 0f; shield = false; invulnerable = 0f; cooldown = 0f
  spawnTimer = 1f; levelKills = 0; phase = 0
  shots.clear(); aliens.clear(); powers.clear(); particles.clear(); status = "PLAYING"
 }
 fun resume() { if (status == "PAUSED") status = "PLAYING" }
 fun toMenu() { status = "MENU"; shots.clear(); aliens.clear(); powers.clear() }
 fun move(dx: Float, dy: Float) { px = (px + dx).coerceIn(18f, 342f); py = (py + dy).coerceIn(75f, 610f) }
 fun fire() {
  if (status != "PLAYING" || cooldown > 0f) return
  val damage = 1 + (level - 1) / 5
  val offsets = if (triple > 0f) listOf(-10f, 0f, 10f) else listOf(0f)
  offsets.forEach { shots.add(Projectile(px + it, py - 20f, -bulletSpeed, damage)) }
  cooldown = if (rapid > 0f) .12f else .24f
 }
 fun update(dt: Float) {
  if (status != "PLAYING") return
  cooldown = (cooldown - dt).coerceAtLeast(0f); invulnerable = (invulnerable - dt).coerceAtLeast(0f)
  triple = (triple - dt).coerceAtLeast(0f); rapid = (rapid - dt).coerceAtLeast(0f)
  spawnTimer -= dt
  if (phase == 0 && spawnTimer <= 0f && levelKills < 10 + level / 2) {
   spawnAlien()
   spawnTimer = max(.32f, 1.1f - (level - 1) * .016f) * (.7f + Random.nextFloat() * .6f)
  }
  if (phase == 0 && levelKills >= 10 + level / 2 && aliens.isEmpty()) {
   if (level % 10 == 0) { phase = 1; spawnTimer = 2.5f }
   else nextLevel()
  } else if (phase == 1) {
   spawnTimer -= dt
   if (spawnTimer <= 0f) { phase = 2; bossHp = (40f + level / 10 * 15f) * (1 + (level - 1) / 5); bossMax = bossHp; bossX = 120f }
  } else if (phase == 2 && bossHp <= 0f) {
   score += level / 10 * 500; best = max(best, score); phase = 3; spawnTimer = 1.6f; powers.add(Power(bossX + 60f, bossY + 60f, 3))
  } else if (phase == 3) { spawnTimer -= dt; if (spawnTimer <= 0f) nextLevel() }

  aliens.forEach { alien ->
   alien.y += alien.speed * dt
   alien.x += alien.vx * dt
   if (alien.kind == 1 || alien.kind == 2 || alien.kind == 3) {
    if (alien.x < 0f || alien.x > 330f) alien.vx = -alien.vx
   }
   if (alien.kind == 3) alien.x += (px - alien.x - 10f) * .25f * dt
   if (alien.kind == 4 && Random.nextFloat() < dt * .5f) shots.add(Projectile(alien.x + 19f, alien.y + 25f, 210f, enemy = true))
  }
  aliens.removeAll { it.y > 740f }
  if (phase == 2) {
   bossX += bossDir * (47f + level / 10 * 8f) * dt
   if (bossX < 0f || bossX > 240f) bossDir = -bossDir
  }
  shots.forEach { it.y += it.vy * dt }
  shots.removeAll { it.y < -20f || it.y > 740f }
  powers.forEach { it.y += 80f * dt }; powers.removeAll { it.y > 740f }
  particles.forEach { it.x += it.vx * dt; it.y += it.vy * dt; it.life -= dt }; particles.removeAll { it.life <= 0f }
  collide()
 }
 private fun spawnAlien() {
  val kinds = mutableListOf(0, 0)
  if (level >= 2) kinds.add(2)
  if (level >= 3) kinds.add(1)
  if (level >= 5) kinds.add(4)
  if (level >= 7) kinds.add(3)
  val kind = kinds.random()
  val hp = when (kind) { 2, 3 -> 2; 4 -> 4; else -> 1 }
  val points = listOf(10, 20, 25, 40, 50)[kind]
  val baseSpeed = listOf(70f, 130f, 34f, 95f, 40f)[kind]
  val vx = if (kind in 1..3) if (Random.nextBoolean()) 90f else -90f else 0f
  aliens.add(Alien(Random.nextFloat() * 320f, -30f, kind, hp, baseSpeed * (1f + (level - 1) * .02f), vx, points))
 }
 private fun collide() {
  val iterator = shots.iterator()
  while (iterator.hasNext()) {
   val shot = iterator.next()
   if (shot.enemy) {
    if (abs(shot.x - px) < 14f && abs(shot.y - py) < 20f && invulnerable <= 0f) { iterator.remove(); hitPlayer() }
   } else {
    val alien = aliens.firstOrNull { abs(shot.x - it.x - 14f) < 18f && abs(shot.y - it.y - 12f) < 18f }
    if (alien != null) {
     iterator.remove(); alien.hp -= shot.damage
     if (alien.hp <= 0) {
      score += alien.points; kills++; levelKills++; best = max(best, score)
      explode(alien.x, alien.y, enemyColor(alien.kind)); aliens.remove(alien)
      if (Random.nextFloat() < .12f) powers.add(Power(alien.x, alien.y, Random.nextInt(4)))
     }
    } else if (phase == 2 && abs(shot.x - bossX - 60f) < 60f && abs(shot.y - bossY - 30f) < 35f) {
     iterator.remove(); bossHp -= shot.damage
    }
   }
  }
  val contact = aliens.firstOrNull { abs(it.x + 14f - px) < 20f && abs(it.y + 12f - py) < 22f }
  if (contact != null && invulnerable <= 0f) { aliens.remove(contact); hitPlayer() }
  val power = powers.firstOrNull { abs(it.x - px) < 20f && abs(it.y - py) < 24f }
  if (power != null) {
   powers.remove(power)
   when (power.kind) { 0 -> triple = 8f; 1 -> rapid = 8f; 2 -> shield = true; 3 -> lives = min(5, lives + 1) }
  }
  if (lives <= 0) status = "GAME_OVER"
 }
 private fun hitPlayer() {
  if (shield) shield = false else lives--
  invulnerable = 1.5f
  explode(px, py, CYAN)
 }
 private fun nextLevel() {
  if (level >= 50) status = "VICTORY"
  else { level++; levelKills = 0; phase = 0; spawnTimer = 1.5f }
 }
 private fun enemyColor(kind: Int) = when (kind) { 1 -> GOLD; 2 -> GREEN; 3 -> ORANGE; 4 -> PURPLE; else -> RED }
 private fun explode(x: Float, y: Float, color: Color) {
  repeat(14) {
   val angle = Random.nextFloat() * 2f * PI.toFloat()
   val velocity = 40f + Random.nextFloat() * 160f
   particles.add(Particle(x, y, cos(angle) * velocity, sin(angle) * velocity, .6f, color))
  }
 }
 fun draw(scope: DrawScope, scale: Float, height: Float) = with(scope) {
  drawRect(SPACE)
  stars.forEach { (star, depth) ->
   val y = (star.y % height) * scale
   drawCircle(Color(0xFFCFD8FF).copy(alpha = .25f + depth * .7f), (1f + depth) * scale, Offset(star.x * scale, y))
  }
  particles.forEach { drawCircle(it.color.copy(alpha = (it.life / .6f).coerceIn(0f, 1f)), 2.5f * scale, Offset(it.x * scale, it.y * scale)) }
  aliens.forEach { alien ->
   val color = enemyColor(alien.kind)
   val center = Offset((alien.x + 14f) * scale, (alien.y + 12f) * scale)
   drawCircle(color, 12f * scale, center)
   drawCircle(GOLD, 3f * scale, Offset(center.x - 4f * scale, center.y - 2f * scale))
   drawCircle(GOLD, 3f * scale, Offset(center.x + 4f * scale, center.y - 2f * scale))
   if (alien.hp > 1) drawRect(GREEN, Offset(alien.x * scale, (alien.y - 5f) * scale), Size(28f * scale, 2f * scale))
  }
  shots.forEach { shot ->
   drawRoundRect(if (shot.enemy) PINK else CYAN, Offset(shot.x * scale, shot.y * scale), Size(4f * scale, 12f * scale), CornerRadius(3f * scale))
  }
  powers.forEach { power ->
   val color = listOf(GOLD, ORANGE, CYAN, RED)[power.kind]
   drawCircle(color, 10f * scale, Offset(power.x * scale, power.y * scale), style = Stroke(2f * scale))
  }
  if (phase == 2) {
   drawRoundRect(PURPLE, Offset(bossX * scale, bossY * scale), Size(120f * scale, 58f * scale), CornerRadius(10f * scale))
   drawRect(Color.White.copy(alpha = .2f), Offset(40f * scale, 58f * scale), Size(280f * scale, 6f * scale))
   drawRect(RED, Offset(40f * scale, 58f * scale), Size(280f * scale * (bossHp / bossMax).coerceIn(0f, 1f), 6f * scale))
  }
  if (status == "PLAYING" || status == "PAUSED") {
   val center = Offset(px * scale, py * scale)
   if (shield) drawCircle(CYAN, 25f * scale, center, style = Stroke(2f * scale))
   val ship = Path().apply {
    moveTo(px * scale, (py - 22f) * scale)
    lineTo((px + 21f) * scale, (py + 18f) * scale)
    lineTo(px * scale, (py + 10f) * scale)
    lineTo((px - 21f) * scale, (py + 18f) * scale)
    close()
   }
   drawPath(ship, CYAN)
   drawCircle(Color.White, 4f * scale, Offset(px * scale, (py - 5f) * scale))
   drawCircle(GOLD, 5f * scale, Offset((px - 7f) * scale, (py + 23f) * scale))
   drawCircle(GOLD, 5f * scale, Offset((px + 7f) * scale, (py + 23f) * scale))
  }
 }
}
