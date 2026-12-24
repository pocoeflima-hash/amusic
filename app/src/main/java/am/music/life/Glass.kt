package am.music.life

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

private val Sheen = Brush.verticalGradient(listOf(Color(0x24FFFFFF), Color(0x0DFFFFFF)))
private val Rim = Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x0FFFFFFF), Color(0x2EFFFFFF)))

/** Kaca murah untuk baris daftar: tanpa blur, jadi aman saat scroll. */
fun Modifier.glass(radius: Dp = 20.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return clip(shape).background(Sheen).border(1.dp, Rim, shape)
}

/** Kaca buram asli, hanya untuk panel yang mengambang. */
fun Modifier.frosted(state: HazeState, radius: Dp = 30.dp): Modifier =
    clip(RoundedCornerShape(radius))
        .hazeChild(state, style = HazeStyle(
            backgroundColor = Color(0xFF0B0D12),
            tint = HazeTint(Color(0x73151820)),
            blurRadius = 28.dp,
        ))
        .glass(radius)

/** Latar dari cover yang dimuat sangat kecil lalu dibesarkan: tampak buram tanpa biaya blur. */
@Composable
fun Backdrop(art: Any?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val request = remember(art, Store.background, Store.customImage) {
        ImageRequest.Builder(context)
            .data(if (Store.background == "image") Store.customImage else art ?: R.drawable.default_album_art)
            .error(R.drawable.default_album_art)
            .size(if (Store.background == "image") 1080 else 24)
            .crossfade(400)
            .build()
    }
    Box(modifier.fillMaxSize().background(Store.baseColor)) {
        if (Store.background != "none") AsyncImage(request, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.7f)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66000000), Color(0xCC07080C)))))
    }
}
