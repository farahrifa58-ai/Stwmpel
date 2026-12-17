package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object ImageExportHelper {

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap, fileNamePrefix: String): Result<String> {
        val filename = "${fileNamePrefix}_${System.currentTimeMillis()}.png"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/StempelKu"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Gagal membuat file gambar di Galeri."))

                resolver.openOutputStream(uri)?.use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                } ?: return Result.failure(IllegalStateException("Gagal menulis gambar ke Galeri."))

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success("Gambar tersimpan di Pictures/StempelKu/$filename")
            } else {
                // Zero-permission fallback on API < 29: share via FileProvider
                shareBitmap(context, bitmap, fileNamePrefix, "Simpan / Bagikan Gambar")
                Result.success("Membuka menu bagikan untuk menyimpan gambar")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareBitmap(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String,
        chooserTitle: String
    ): Result<Unit> {
        return try {
            val cacheDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
            val imageFile = File(cacheDir, "${fileNamePrefix}_${System.currentTimeMillis()}.png")
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
