package com.example.code

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

// see [32.a] in Citation.md
/**
 * stands in for androids photo picker so a test can pick a photo without tapping through the system screen
 *
 * the app opens the picker with PickVisualMedia which uses a different intent depending on the phone
 * this answers any of them straight away with a small png in the apps cache instead
 * close it once the app has uploaded the picture so the picker works normally again and the file goes
 */
class PhotoPickerStub : AutoCloseable {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    /** the picture the picker hands back */
    val file: File = File(instrumentation.targetContext.cacheDir, "us-photo-${System.nanoTime()}.png")

    /** how many times the app opened the picker */
    @Volatile
    var opened = 0
        private set

    // every intent PickVisualMedia might open the picker with
    private val pickerActions = setOf(
        MediaStore.ACTION_PICK_IMAGES,
        Intent.ACTION_OPEN_DOCUMENT,
        Intent.ACTION_GET_CONTENT,
        "com.google.android.gms.provider.action.PICK_IMAGES",
    )

    // the no argument monitor lets us look at each intent and only answer the picker
    private val monitor = object : Instrumentation.ActivityMonitor() {
        override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
            if (intent.action !in pickerActions) return null
            opened++
            return Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        }
    }

    init {
        // a plain green square is enough to upload and show
        val bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(0xff4f9a5e.toInt())
        Canvas(bitmap).drawCircle(100f, 80f, 40f, Paint().apply { color = 0xfffff3b0.toInt() })
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        instrumentation.addMonitor(monitor)
    }

    /** lets the real picker open again but keeps the picture so the app can still upload it */
    fun stopAnswering() {
        instrumentation.removeMonitor(monitor)
    }

    override fun close() {
        stopAnswering()
        file.delete()
    }
}
