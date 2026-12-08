package ir.azan.watch

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Text

val Gold = Color(0xFFF1CB43)
val Navy = Color(0xFF0A1424)
val BlueBtn = Color(0xFF1D5FA8)
val PassedNight = Color(0xFFC5CDDA)

// shortcut: only Regular and ExtraBold are bundled; Bold (700) resolves to the nearest of the two
val Vazir = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_extrabold, FontWeight.ExtraBold),
)

/** Full-screen background plus a 450x450 design grid scaled to the real screen width. */
@Composable
fun Screen(@DrawableRes bg: Int, content: @Composable Grid.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        Image(painterResource(bg), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        // the layout is a fixed 450 grid: ignore the watch's font-size setting so text never outgrows its box
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 1f)) {
            Grid(maxWidth.value / 450f).content()
        }
    }
}

@Immutable
class Grid(val k: Float) {
    fun Modifier.at(x: Float, y: Float, w: Float, h: Float) =
        offset((x * k).dp, (y * k).dp).size((w * k).dp, (h * k).dp)

    @Composable
    fun Label(
        text: String, x: Float, y: Float, w: Float, h: Float, size: Float,
        weight: FontWeight = FontWeight.ExtraBold, color: Color = Color.White,
    ) = Box(Modifier.at(x, y, w, h), contentAlignment = Alignment.Center) {
        Text(
            text, color = color, fontSize = (size * k).sp, fontWeight = weight,
            fontFamily = Vazir, textAlign = TextAlign.Center, maxLines = 2,
        )
    }

    /** Rounded filled box with centered content. */
    @Composable
    fun Pill(
        x: Float, y: Float, w: Float, h: Float, radius: Float, fill: Color,
        modifier: Modifier = Modifier, content: @Composable () -> Unit,
    ) = Box(
        Modifier.at(x, y, w, h).clip(RoundedCornerShape((radius * k).dp)).background(fill).then(modifier),
        contentAlignment = Alignment.Center,
    ) { content() }
}
