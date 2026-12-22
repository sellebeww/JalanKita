package org.umn.jalankita

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.umn.jalankita.data.media.PhotoStorage
import java.io.File

/** The stored file is what gets uploaded, so it must not carry the camera's metadata. */
@RunWith(AndroidJUnit4::class)
class PhotoStorageTest {

    @Test
    fun savedPhotoHasNoExifAndIsDownscaled() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = File(context.cacheDir, "exif-source.jpg")
        source.outputStream().use {
            Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888)
                .compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        ExifInterface(source.path).apply {
            setAttribute(ExifInterface.TAG_GPS_LATITUDE, "6/1,12/1,0/1")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "S")
            setAttribute(ExifInterface.TAG_MODEL, "TestPhone")
            saveAttributes()
        }
        assertNotNull(ExifInterface(source.path).getAttribute(ExifInterface.TAG_GPS_LATITUDE))

        val saved = PhotoStorage(context).saveCompressed(source.readBytes(), 0, "exif-test").getOrThrow()
        try {
            val exif = ExifInterface(saved.path)
            assertNull(exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
            assertNull(exif.getAttribute(ExifInterface.TAG_MODEL))
            assertEquals(1280, BitmapFactory.decodeFile(saved.path).width)
        } finally {
            saved.delete()
            source.delete()
        }
    }
}
