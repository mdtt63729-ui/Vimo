package aos.vimo.ui.screens.player.stage

import com.google.common.truth.Truth.assertThat
import aos.vimo.data.local.PinchZoomMode
import aos.vimo.ui.screens.player.state.PlayerResizeMode
import org.junit.Test

class PinchZoomModeTest {
    @Test
    fun `off leaves the picture alone and the other modes transform it`() {
        assertThat(pinchTransforms(PinchZoomMode.OFF)).isFalse()
        assertThat(pinchTransforms(PinchZoomMode.ZOOM_IN)).isTrue()
        assertThat(pinchTransforms(PinchZoomMode.ZOOM_IN_OUT)).isTrue()
    }

    @Test
    fun `only zoom in and out shrinks a fitted flat picture`() {
        assertThat(pinchShrinks(PinchZoomMode.ZOOM_IN_OUT, spherical = false, PlayerResizeMode.FIT)).isTrue()
        assertThat(pinchShrinks(PinchZoomMode.ZOOM_IN, spherical = false, PlayerResizeMode.FIT)).isFalse()
        assertThat(pinchShrinks(PinchZoomMode.OFF, spherical = false, PlayerResizeMode.FIT)).isFalse()
    }

    @Test
    fun `a cropped or 360 picture never shrinks`() {
        assertThat(pinchShrinks(PinchZoomMode.ZOOM_IN_OUT, spherical = true, PlayerResizeMode.FIT)).isFalse()
        assertThat(pinchShrinks(PinchZoomMode.ZOOM_IN_OUT, spherical = false, PlayerResizeMode.FILL)).isFalse()
        assertThat(pinchShrinks(PinchZoomMode.ZOOM_IN_OUT, spherical = false, PlayerResizeMode.ZOOM)).isFalse()
    }
}
