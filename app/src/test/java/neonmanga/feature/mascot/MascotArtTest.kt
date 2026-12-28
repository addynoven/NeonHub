package neonmanga.feature.mascot

import androidx.compose.ui.graphics.vector.PathParser
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MascotArtTest {

    @Test
    fun `every generated path is one Compose can read`() {
        MascotPart.entries.forEach { part ->
            part.shapes.forEach { shape ->
                val nodes = PathParser().parsePathString(shape.path).toNodes()
                assertTrue(nodes.isNotEmpty(), "$part: ${shape.path}")
            }
        }
    }

    @Test
    fun `eyes that can blink come with the lids they need`() {
        MascotPose.entries.filter { MascotPart.PupilRight in it.parts }.forEach { pose ->
            assertTrue(MascotPart.EyeLeft in pose.parts && MascotPart.EyeRight in pose.parts, pose.name)
        }
        assertTrue(MascotPart.Eyelids.shapes.isNotEmpty())
    }
}
