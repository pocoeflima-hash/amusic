import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.brand.Visualizer
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

enum class V { BARS, RING, FLUID, VU, PULSE, MATRIX, STAR }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h600dp-xhdpi")
class VisTest {
    @get:org.junit.Rule val rule = androidx.compose.ui.test.junit4.createComposeRule()

    @Test fun semua() {
        val beat = mutableFloatStateOf(0.1f)
        val bands = listOf(.95f, .9f, .8f, .7f, .75f, .6f, .55f, .65f, .5f, .45f, .55f, .4f, .35f, .45f, .3f, .2f)
        val accent = Color(0xFF5B3BFF).value.toLong()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Column(Modifier.fillMaxSize().background(Color(0xFF17151C)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (v in V.values()) {
                    Visualizer(bands, beat.floatValue, v, accent, true, Modifier.fillMaxWidth().height(70.dp).background(Color(0x14FFFFFF)))
                }
            }
        }
        rule.mainClock.advanceTimeBy(200)
        beat.floatValue = 0.95f
        rule.mainClock.advanceTimeBy(96)
        beat.floatValue = 0.2f
        rule.mainClock.advanceTimeBy(64)
        rule.onRoot().captureRoboImage("shot_vis.png")
    }
}
