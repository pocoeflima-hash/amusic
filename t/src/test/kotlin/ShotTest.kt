import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onRoot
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
@Config(sdk = [34], qualifiers = "w360dp-h760dp-xhdpi")
class ShotTest {
    @get:org.junit.Rule val rule = androidx.compose.ui.test.junit4.createComposeRule()

    private fun shot(p: P) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
        val accent = Color(0xFFFF2D55).value.toLong()
        Column(Modifier.fillMaxSize().background(Color(0xFF15131A)).padding(16.dp)) {
            Box(Modifier.fillMaxWidth().height(348.dp)) { Hero(p, Track(), true, 0f, 0f, 83000L, 225000L, null, accent, null) }
            Spacer(Modifier.height(16.dp))
            Controls(p, true, 83000L, 225000L, PlaybackMode.SHUFFLE, accent, null, {}, {}, {}, {}, {}, {})
        }
        }
        rule.mainClock.advanceTimeBy(1700)
        rule.onRoot().captureRoboImage("shot_${p.ordinal}.png")
    }
    private fun full(half: Boolean) {
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("brand", 0).edit().putBoolean("half_disc", half).commit()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            com.example.brand.XperiaScreen(Track(), true, 83000L, 225000L, PlaybackMode.SHUFFLE, P.XPERIA, true, {}, {}, {}, {}, {}, {}, {}, {})
        }
        rule.mainClock.advanceTimeBy(1700)
        rule.onRoot().captureRoboImage(if (half) "shot_6.png" else "shot_5.png")
    }
    @Test fun xperiaPenuh() = full(false)
    @Test fun xperiaSetengah() = full(true)
    @Test fun ios() = shot(P.IOS)
    @Test fun coloros() = shot(P.COLOROS)
    @Test fun nothing() = shot(P.NOTHING)
}
