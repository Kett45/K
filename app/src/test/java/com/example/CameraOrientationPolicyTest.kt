package com.example

import android.media.ExifInterface
import com.example.ui.components.CameraOrientationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraOrientationPolicyTest {

    @Test
    fun backCamera_standardRotations_neverMirror() {
        val normal = CameraOrientationPolicy.resolveTransform(ExifInterface.ORIENTATION_NORMAL, isFrontCamera = false)
        assertEquals(0f, normal.rotationDegrees, 0.01f)
        assertFalse(normal.flipHorizontalAfterRotate)

        val r90 = CameraOrientationPolicy.resolveTransform(ExifInterface.ORIENTATION_ROTATE_90, isFrontCamera = false)
        assertEquals(90f, r90.rotationDegrees, 0.01f)
        assertFalse(r90.flipHorizontalAfterRotate)

        val r180 = CameraOrientationPolicy.resolveTransform(ExifInterface.ORIENTATION_ROTATE_180, isFrontCamera = false)
        assertEquals(180f, r180.rotationDegrees, 0.01f)
        assertFalse(r180.flipHorizontalAfterRotate)

        val r270 = CameraOrientationPolicy.resolveTransform(ExifInterface.ORIENTATION_ROTATE_270, isFrontCamera = false)
        assertEquals(270f, r270.rotationDegrees, 0.01f)
        assertFalse(r270.flipHorizontalAfterRotate)
    }

    @Test
    fun backCamera_exifMirroredCases_preserveExactExifTransform() {
        val fh = CameraOrientationPolicy.resolveTransform(ExifInterface.ORIENTATION_FLIP_HORIZONTAL, isFrontCamera = false)
        assertEquals(0f, fh.rotationDegrees, 0.01f)
        assertTrue(fh.flipHorizontalAfterRotate)

        val fv = CameraOrientationPolicy.resolveTransform(ExifInterface.ORIENTATION_FLIP_VERTICAL, isFrontCamera = false)
        assertEquals(180f, fv.rotationDegrees, 0.01f)
        assertTrue(fv.flipHorizontalAfterRotate)

        val tr = CameraOrientationPolicy.resolveTransform(ExifInterface.ORIENTATION_TRANSPOSE, isFrontCamera = false)
        assertEquals(90f, tr.rotationDegrees, 0.01f)
        assertTrue(tr.flipHorizontalAfterRotate)

        val tv = CameraOrientationPolicy.resolveTransform(ExifInterface.ORIENTATION_TRANSVERSE, isFrontCamera = false)
        assertEquals(270f, tv.rotationDegrees, 0.01f)
        assertTrue(tv.flipHorizontalAfterRotate)
    }

    @Test
    fun frontCamera_allEightExifCases_mirrorExactlyOnceToMatchPreview() {
        val cases = listOf(
            ExifInterface.ORIENTATION_NORMAL to 0f,
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL to 0f,
            ExifInterface.ORIENTATION_ROTATE_180 to 180f,
            ExifInterface.ORIENTATION_FLIP_VERTICAL to 180f,
            ExifInterface.ORIENTATION_TRANSPOSE to 90f,
            ExifInterface.ORIENTATION_ROTATE_90 to 90f,
            ExifInterface.ORIENTATION_TRANSVERSE to 270f,
            ExifInterface.ORIENTATION_ROTATE_270 to 270f
        )
        for ((exif, expectedRotation) in cases) {
            val spec = CameraOrientationPolicy.resolveTransform(exif, isFrontCamera = true)
            assertEquals("rotation mismatch for exif=$exif", expectedRotation, spec.rotationDegrees, 0.01f)
            assertTrue("front camera must mirror once for exif=$exif", spec.flipHorizontalAfterRotate)
        }
    }
}
