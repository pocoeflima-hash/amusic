import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.brand.Controls
import com.example.brand.Hero
import com.example.music.model.PlaybackMode
import com.example.music.model.Track
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

enum class P { APPLE, XPERIA, IOS, COLOROS, NOTHING }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w380dp-h620dp-xhdpi")
class ShotTest {
    private fun shot(p: P) = captureRoboImage("shot_${p.ordinal}.png") {
        val accent = Color(0xFFFF2D55).value.toLong()
        Column(Modifier.fillMaxSize().background(Color(0xFF15131A)).padding(16.dp)) {
            Box(Modifier.fillMaxWidth().height(348.dp)) { Hero(p, Track(), false, 0f, 0f, 83000L, 225000L, null, accent, null) }
            Spacer(Modifier.height(16.dp))
            Controls(p, false, 83000L, 225000L, PlaybackMode.SHUFFLE, accent, null, {}, {}, {}, {}, {}, {})
        }
    }
    @Test fun xperia() = shot(P.XPERIA)
    @Test fun ios() = shot(P.IOS)
    @Test fun coloros() = shot(P.COLOROS)
    @Test fun nothing() = shot(P.NOTHING)
}
