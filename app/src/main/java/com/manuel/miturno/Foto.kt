package com.manuel.miturno

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/** La foto que sale cuando apagas el widget. Se guarda dentro de la app. */
object Foto {
    private const val MAXIMO = 1400

    fun archivo(ctx: Context) = File(ctx.filesDir, "foto_apagado.jpg")
    fun hay(ctx: Context) = archivo(ctx).exists()
    fun borrar(ctx: Context) {
        archivo(ctx).delete()
    }

    fun cargar(ctx: Context, maxLado: Int): Bitmap? {
        val f = archivo(ctx)
        if (!f.exists()) return null
        return try {
            val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, op)
            var s = 1
            while (max(op.outWidth, op.outHeight) / (s * 2) >= max(1, maxLado)) s *= 2
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })
        } catch (e: Exception) {
            null
        }
    }

    /** Copia la foto elegida en la galería, más chica, para que no ocupe mucho. */
    fun guardarDesde(ctx: Context, uri: Uri): Boolean = try {
        val bmp: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { dec, info, _ ->
                val w = info.size.width
                val h = info.size.height
                val k = minOf(1f, MAXIMO.toFloat() / max(1, max(w, h)))
                dec.setTargetSize(max(1, (w * k).toInt()), max(1, (h * k).toInt()))
                dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, op) }
            var s = 1
            while (max(op.outWidth, op.outHeight) / (s * 2) >= MAXIMO) s *= 2
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s })
            }
        }
        if (bmp == null) {
            false
        } else {
            FileOutputStream(archivo(ctx)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            true
        }
    } catch (e: Exception) {
        false
    }
}
