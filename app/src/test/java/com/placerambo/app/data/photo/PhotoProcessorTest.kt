package com.placerambo.app.data.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoProcessorTest {
    @Test fun sizesFollowTheWebsite() {
        assertEquals(1400 to 933, PhotoProcessor.targetSize(3000, 2000, 1400))
        assertEquals(800 to 600, PhotoProcessor.targetSize(800, 600, 1400))
        assertEquals(933 to 1400, PhotoProcessor.targetSize(2000, 3000, 1400))
        assertEquals(1, PhotoProcessor.sampleSize(2000, 1500, 1400))
        assertEquals(2, PhotoProcessor.sampleSize(4000, 3000, 1400))
        assertEquals(4, PhotoProcessor.sampleSize(6000, 4000, 1400))
    }

    @Test fun bigPhotoBecomesASmallJpeg() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val src = File(context.cacheDir, "big.png")
        src.outputStream().use { Bitmap.createBitmap(3000, 2000, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = Uri.parse("content://test/big.png")
        // Robolectric has no real content provider: hand it the file for this Uri (a new stream each time).
        org.robolectric.Shadows.shadowOf(context.contentResolver).registerInputStreamSupplier(uri) { src.inputStream() }
        val p = PhotoProcessor(context)
        val out = File(p.prepare(uri))
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(out.path, o)
        assertEquals(1400 to 933, o.outWidth to o.outHeight)
        assertEquals("image/jpeg", o.outMimeType)
        p.discard(out.path)
        assertTrue(!out.exists())
    }
}
