package com.wtiaw.looplog.data.uhabits

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.IOException
import org.isoron.platform.gui.Color
import org.isoron.platform.gui.Image
import org.isoron.platform.io.FileOpener
import org.isoron.platform.io.JavaUserFile
import org.isoron.platform.io.ResourceFile
import org.isoron.platform.io.UserFile
import kotlin.math.roundToInt

class LoopAndroidFileOpener(
    private val assets: AssetManager,
    private val filesDir: File,
) : FileOpener {
    override fun openUserFile(path: String): UserFile = JavaUserFile(File(filesDir, path).toPath())

    override fun openResourceFile(path: String): ResourceFile = object : ResourceFile {
        override suspend fun lines(): List<String> =
            assets.open(path).bufferedReader().use { it.readLines() }

        override suspend fun exists(): Boolean = try {
            assets.open(path).use { true }
        } catch (_: IOException) {
            false
        }

        override suspend fun copyTo(dest: UserFile) {
            dest.writeBytes(assets.open(path).use { it.readBytes() })
        }

        override suspend fun toImage(): Image = assets.open(path).use {
            val bitmap = checkNotNull(BitmapFactory.decodeStream(it)) { "Invalid image asset: $path" }
            BitmapImage(bitmap.copy(Bitmap.Config.ARGB_8888, true))
        }
    }
}

private class BitmapImage(private val bitmap: Bitmap) : Image {
    override val width: Int get() = bitmap.width
    override val height: Int get() = bitmap.height

    override fun getPixel(x: Int, y: Int) = Color(bitmap.getPixel(x, y))

    override fun setPixel(x: Int, y: Int, color: Color) {
        bitmap.setPixel(
            x,
            y,
            android.graphics.Color.argb(
                (255 * color.alpha).roundToInt(),
                (255 * color.red).roundToInt(),
                (255 * color.green).roundToInt(),
                (255 * color.blue).roundToInt(),
            ),
        )
    }

    override suspend fun export(path: String) {
        File(path).outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "Unable to write $path" }
        }
    }
}
