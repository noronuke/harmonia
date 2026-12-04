package corsica.pianu.harmonia.anh.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class IssueQuarte { EnCours, Reussite, Echec }

private val PAL_CLAIR = listOf(0x7d2e3a, 0x1f3147, 0xa67c1e)
private val PAL_SOMBRE = listOf(0xd58b97, 0x8fb3d9, 0xd9ad48)
private const val ERR_CLAIR = 0x9b3b33
private const val ERR_SOMBRE = 0xe88a7c
private const val SEUIL_MS = 330L
private const val DUREE_OK = 650.0
private const val DUREE_ECHEC = 2600.0
private const val MESSAGE_ECHEC = 0.78

const val DELAI_ECHEC_QUARTE_MS = 10_000L

private fun rgb(h: Int) = doubleArrayOf(((h shr 16) and 255).toDouble(), ((h shr 8) and 255).toDouble(), (h and 255).toDouble())
private fun cl(x: Double) = max(0.0, min(1.0, x))
private fun ez(x: Double) = if (x < 0) 0.0 else if (x > 1) 1.0 else 1 - (1 - x).pow(3)
private fun io(x: Double) = when { x < 0 -> 0.0; x > 1 -> 1.0; x < 0.5 -> 4 * x * x * x; else -> 1 - (-2 * x + 2).pow(3) / 2 }

private val D0: Double by lazy {
    val n = 120; var best = -1.0; var d0 = 0.0
    for (k in 0 until 48) {
        val d = k / 48.0 * PI
        val px = DoubleArray(n) { sin(4 * (it.toDouble() / n * PI * 2) + d) }
        val py = DoubleArray(n) { sin(3 * (it.toDouble() / n * PI * 2)) }
        var s = 0.0
        for (i in 0 until n) {
            var m = 9.0
            for (j in 0 until n) { val g = min(abs(i - j), n - abs(i - j)); if (g < 12) continue; m = min(m, (px[i] - px[j]).pow(2) + (py[i] - py[j]).pow(2)) }
            s += sqrt(m)
        }
        if (s > best) { best = s; d0 = d }
    }
    d0
}

@Composable
fun rayonQuarte(): Dp { val c = LocalConfiguration.current; return (min(c.screenWidthDp, c.screenHeightDp) * 0.085f).dp }

private class MoteurQuarte(val immediat: Boolean) {
    var debut = -1L; var dernier = -1L; var maintenant = 0L
    var issue = IssueQuarte.EnCours; var quand = 0L
    var tau = 0.0; var fini = false; var messageDit = false

    fun etat(t: Long): DoubleArray? {
        if (debut < 0) return null
        val ms = (t - debut).toDouble()
        val a = if (immediat) 1.0 else ez((ms - SEUIL_MS) / 380.0)
        var e = 0.0; var r = 0.0; var k = 1.0
        when (issue) {
            IssueQuarte.Reussite -> { r = cl((t - quand) / DUREE_OK); if (r >= 1.0) return null }
            IssueQuarte.Echec -> { e = cl((t - quand) / DUREE_ECHEC); k = 1 - ez(e / 0.3) }
            else -> {}
        }
        return doubleArrayOf(a, e, r, k)
    }
}

@Composable
fun Quarte(
    issue: IssueQuarte,
    modifier: Modifier = Modifier,
    rayon: Dp = rayonQuarte(),
    cy: Float = 0.5f,
    immediat: Boolean = false,
    presence: () -> Float = { 1f },
    sombre: Boolean = DA.sombre,
    quandMessage: () -> Unit = {},
    quandFini: () -> Unit = {},
) {
    val reduit = animationsReduites()
    val m = remember { MoteurQuarte(immediat) }
    var image by remember { mutableLongStateOf(0L) }
    val msg by rememberUpdatedState(quandMessage)
    val fin by rememberUpdatedState(quandFini)
    val pal = remember(sombre) { (if (sombre) PAL_SOMBRE else PAL_CLAIR).map { rgb(it) } }
    val err = remember(sombre) { rgb(if (sombre) ERR_SOMBRE else ERR_CLAIR) }

    LaunchedEffect(issue) {
        if (issue == IssueQuarte.EnCours || m.issue != IssueQuarte.EnCours || m.fini) return@LaunchedEffect
        val t = m.maintenant

        if (issue == IssueQuarte.Reussite && (m.debut < 0 || (!m.immediat && t - m.debut < SEUIL_MS))) { m.fini = true; fin(); return@LaunchedEffect }
        m.issue = issue; m.quand = t
    }
    LaunchedEffect(Unit) {
        while (!m.fini) {
            val t = withFrameMillis { it }
            if (m.debut < 0) { m.debut = t; m.dernier = t; if (m.issue != IssueQuarte.EnCours) m.quand = t }
            m.maintenant = t
            if (m.fini) break
            val dt = min(50L, t - m.dernier) / 1000.0; m.dernier = t
            val s = m.etat(t)
            if (s == null) { m.fini = true; image = t; fin(); break }
            m.tau += dt * s[3] * (if (reduit) 0.3 else 1.0)
            if (m.issue == IssueQuarte.Echec && s[1] > MESSAGE_ECHEC && !m.messageDit) { m.messageDit = true; msg() }
            image = t

            if (m.issue == IssueQuarte.Echec && s[1] >= 1.0 && s[0] >= 1.0) break
        }
    }
    Canvas(modifier) {
        val t = image
        if (m.fini) return@Canvas
        val s = m.etat(t) ?: return@Canvas
        val a = (s[0] * presence().coerceIn(0f, 1f)).toFloat()
        if (a <= 0.003f) return@Canvas
        translate(size.width / 2f, size.height * cy) { dessinerQuarte(rayon.toPx(), a, s[1], s[2], m.tau, pal, err) }
    }
}

private fun DrawScope.dessinerQuarte(rR: Float, alphaG: Float, e: Double, r: Double, tau: Double, pal: List<DoubleArray>, err: DoubleArray) {
    val t1 = ez(e / 0.3); val m = io((e - 0.33) / 0.32)
    val sx = 1 - ez((r - 0.45) / 0.5); val sy = 1 - 0.97 * ez(r / 0.45)
    val flash = if (r > 0) sin(PI * cl(r / 0.9)) else 0.0
    val rr = rR * (1 - 0.38 * m); val ay = -tau * 0.7 * (1 - t1); val tilt = 0.45 * (1 - t1); val az = -tau * 0.25
    val n = 200

    val ep = rR / 25f
    val c = DoubleArray(3)
    withTransform({ scale(max(sx, 0.001).toFloat(), max(sy, 0.001).toFloat(), pivot = Offset.Zero) }) {
        var x0 = 0f; var y0 = 0f
        for (i in 0..n) {
            val t = i.toDouble() / n * PI * 2
            var x = sin(4 * t + D0); var y = sin(3 * t); val z = sin(5 * t + 0.7) * (1 - m)
            x = (1 - m) * x + m * cos(t); y = (1 - m) * y + m * sin(t)
            val x1 = x * cos(ay) + z * sin(ay); val z1 = -x * sin(ay) + z * cos(ay)
            val y1 = y * cos(tilt) - z1 * sin(tilt); val z2 = y * sin(tilt) + z1 * cos(tilt)
            val px = ((x1 * cos(az) - y1 * sin(az)) * rr).toFloat(); val py = ((x1 * sin(az) + y1 * cos(az)) * rr).toFloat()
            val p = (z2 + 1) / 2 * (1 - m) + m
            if (i > 0) {

                val u = i.toDouble() / n + tau * 0.1
                val kk = ((u % 1) + 1) % 1 * 3; val j = floor(kk).toInt() % 3; val f = kk - floor(kk)
                for (q in 0..2) { val v = pal[j][q] + (pal[(j + 1) % 3][q] - pal[j][q]) * f; c[q] = v + (err[q] - v) * t1 }
                if (flash > 0) for (q in 0..2) c[q] += (pal[0][q] - c[q]) * flash * 0.7
                drawLine(
                    Color((c[0] / 255).toFloat().coerceIn(0f, 1f), (c[1] / 255).toFloat().coerceIn(0f, 1f), (c[2] / 255).toFloat().coerceIn(0f, 1f), (alphaG * (0.3 + 0.7 * p)).toFloat().coerceIn(0f, 1f)),
                    Offset(x0, y0), Offset(px, py), strokeWidth = ((0.8 + 2.2 * p) * ep / max(0.3, min(sx, 1.0))).toFloat(), cap = StrokeCap.Round
                )
            }
            x0 = px; y0 = py
        }
    }
    if (e > 0.6) excl(rR, alphaG, ez((e - 0.68) / 0.2), ez((e - 0.8) / 0.2), rR * 0.11 * ez((e - 0.62) / 0.1), err)
}

private fun DrawScope.excl(rR: Float, alphaG: Float, f: Double, k: Double, ru: Double, err: DoubleArray) {
    val col = Color((err[0] / 255).toFloat(), (err[1] / 255).toFloat(), (err[2] / 255).toFloat(), alphaG)
    val y = rR * 0.3 * f; val r = ru * (1 - f) + rR * 0.075 * f
    if (r > 0.2) drawCircle(col, r.toFloat(), Offset(0f, y.toFloat()))
    if (k > 0) drawLine(col, Offset(0f, rR * 0.15f), Offset(0f, (rR * 0.15 - k * rR * 0.48).toFloat()), strokeWidth = rR * 0.12f, cap = StrokeCap.Round)
}

@Composable
fun VoileQuarte(
    enCours: Boolean,
    modifier: Modifier = Modifier.fillMaxSize(),
    erreur: String? = null,
    reessayer: (() -> Unit)? = null,
    cy: Float = 0.42f,
    texteDelai: String = "Ça ne répond pas",
) {
    var tour by remember { mutableIntStateOf(0) }
    var active by remember { mutableStateOf(enCours) }
    var delaiDepasse by remember { mutableStateOf(false) }
    var montrerMsg by remember { mutableStateOf(false) }
    LaunchedEffect(enCours) { if (enCours && !active) { tour++; active = true; delaiDepasse = false; montrerMsg = false } }
    LaunchedEffect(tour, enCours) { if (enCours) { delay(DELAI_ECHEC_QUARTE_MS); delaiDepasse = true } }
    if (!active) return
    val issue = when { erreur != null || delaiDepasse -> IssueQuarte.Echec; enCours -> IssueQuarte.EnCours; else -> IssueQuarte.Reussite }
    val rayon = rayonQuarte()
    BoxWithConstraints(modifier) {
        key(tour) {
            Quarte(issue, Modifier.fillMaxSize(), rayon = rayon, cy = cy, sombre = DA.sombre, quandMessage = { montrerMsg = true }, quandFini = { active = false })
        }
        AnimatedVisibility(
            montrerMsg,
            modifier = Modifier.fillMaxWidth().offset(y = maxHeight * cy + rayon * 1.35f),
            enter = fadeIn(tween(500)) + slideInVertically(tween(600, easing = CubicBezierEasing(.2f, .8f, .2f, 1f))) { it / 4 }
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(erreur ?: texteDelai, style = DA.corps.copy(color = DA.ink2, textAlign = TextAlign.Center))
                if (reessayer != null) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(DA.gold)
                            .clickable { montrerMsg = false; delaiDepasse = false; active = false; reessayer(); if (enCours) { tour++; active = true } }
                            .padding(horizontal = 20.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("Réessayer", style = DA.corps.copy(color = DA.surAccent)) }
                }
            }
        }
    }
}
