package corsica.pianu.harmonia.anh.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object Mouvement {
    val entree = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val sortie = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    const val DUREE_ENTREE = 220
    const val DUREE_SORTIE = 90
}

@Composable
fun animationsReduites(): Boolean {
    val c = LocalContext.current
    return remember { Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

fun Modifier.squelette(forme: Shape = RoundedCornerShape(6.dp)): Modifier = composed {
    val base = DA.line.copy(alpha = 0.55f)
    val reflet = DA.line.copy(alpha = 0.95f)
    if (animationsReduites()) return@composed this.clip(forme).background(base)
    val t = rememberInfiniteTransition(label = "squelette")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "reflet")
    this.clip(forme).drawWithCache {
        val w = size.width
        onDrawBehind {
            drawRect(Brush.linearGradient(listOf(base, reflet, base), start = Offset(w * (x - 0.4f), 0f), end = Offset(w * x, 0f)))
        }
    }
}

@Composable
fun LigneSquelette(largeur: Float, hauteur: Dp = 13.dp) =
    Box(Modifier.fillMaxWidth(largeur).height(hauteur).squelette())

@Composable
fun CarteSquelette(lignes: Int = 3) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(DA.panel).padding(vertical = 4.dp)) {
        repeat(lignes) { i ->
            Row(Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).squelette(CircleShape))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    LigneSquelette(listOf(0.62f, 0.48f, 0.7f)[i % 3])
                    LigneSquelette(listOf(0.4f, 0.55f, 0.33f)[i % 3], 10.dp)
                }
            }
        }
    }
}

enum class Sens { Avant, Arriere, Onglet }

fun transitionEcran(sens: Sens, reduit: Boolean): ContentTransform {
    if (reduit) return fadeIn(tween(0)) togetherWith fadeOut(tween(0))
    val e = tween<Float>(Mouvement.DUREE_ENTREE, easing = Mouvement.entree)
    val s = tween<Float>(Mouvement.DUREE_SORTIE, easing = Mouvement.sortie)
    return when (sens) {
        Sens.Onglet -> fadeIn(tween(Mouvement.DUREE_ENTREE, 40, Mouvement.entree)) togetherWith fadeOut(s)
        Sens.Avant -> (slideInHorizontally(tween(Mouvement.DUREE_ENTREE, easing = Mouvement.entree)) { it / 8 } + fadeIn(e)) togetherWith fadeOut(s)
        Sens.Arriere -> (slideInHorizontally(tween(Mouvement.DUREE_ENTREE, easing = Mouvement.entree)) { -it / 8 } + fadeIn(e)) togetherWith fadeOut(s)
    }
}
