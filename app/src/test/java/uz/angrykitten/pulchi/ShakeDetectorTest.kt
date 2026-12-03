package uz.angrykitten.pulchi

import android.hardware.SensorManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.security.ShakeDetector

class ShakeDetectorTest {

    @Test
    fun `resting gravity does not trigger shake`() {
        assertFalse(ShakeDetector.isShakeAcceleration(0f, 0f, SensorManager.GRAVITY_EARTH))
    }

    @Test
    fun `strong shake triggers threshold`() {
        assertTrue(ShakeDetector.isShakeAcceleration(25f, 15f, 10f))
    }
}
