package com.riftbound.vault.data.scan

import android.app.Application
import android.content.Context
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CardScanImageProcessorTest {

    private lateinit var context: Context
    private lateinit var processor: CardScanImageProcessor

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        processor = CardScanImageProcessor(context)
    }

    @Test
    fun `exif rotations are converted for OCR`() {
        assertEquals(90, processor.rotationDegrees(ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(180, processor.rotationDegrees(ExifInterface.ORIENTATION_ROTATE_180))
        assertEquals(270, processor.rotationDegrees(ExifInterface.ORIENTATION_ROTATE_270))
        assertEquals(0, processor.rotationDegrees(ExifInterface.ORIENTATION_NORMAL))
    }

    @Test
    fun `large images are downsampled to bounded dimensions`() {
        assertEquals(2, processor.calculateSampleSize(4000, 3000))
        assertEquals(1, processor.calculateSampleSize(1000, 1000))
    }
}
