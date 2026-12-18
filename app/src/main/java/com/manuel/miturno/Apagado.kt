package com.manuel.miturno

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min

/**
 * El widget apagado: tu foto con los bordes difuminados, un reflejo de cristal
 * y burbujas, estilo Frutiger Aero. Si no hay foto, dibuja un cielo con colinas.
 */
object Apagado {

    fun dibujar(W: Int, H: Int, d: Float, foto: Bitmap?, alfaFoto: Int): Bitmap {
        val w = max(W, 1)
        val h = max(H, 1)
        val salida = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pad = 4f * d
        val r = RectF(pad, pad, w - pad, h - pad)
        if (r.width() < 8f || r.height() < 8f) return salida
        val c = Canvas(salida)
        val radio = min(28f * d, min(r.width(), r.height()) / 2f)
        val pluma = max(1f, min(r.width(), r.height()) * 0.085f)

        // 1) La foto (cubre todo el cuadro, recortada al centro) o la escena de cielo
        val capa = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cc = Canvas(capa)
        if (foto != null && foto.width > 0 && foto.height > 0) {
            val k = max(r.width() / foto.width, r.height() / foto.height)
            val fw = foto.width * k
            val fh = foto.height * k
            val dst = RectF(r.centerX() - fw / 2f, r.centerY() - fh / 2f, r.centerX() + fw / 2f, r.centerY() + fh / 2f)
            cc.drawBitmap(foto, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        } else {
            escena(cc, r, d)
        }
        val dentro = RectF(r.left + pluma, r.top + pluma, r.right - pluma, r.bottom - pluma)
        // El reflejo va pegado a la foto, para que también se difumine en las orillas
        brillo(cc, r)

        // 2) Bordes que se difuminan
        val mascara = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val mc = Canvas(mascara)
        val mp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            maskFilter = BlurMaskFilter(pluma, BlurMaskFilter.Blur.NORMAL)
        }
        mc.drawRoundRect(dentro, radio, radio, mp)
        cc.drawBitmap(mascara, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        mascara.recycle()

        val alfa = (alfaFoto * 2.55f).toInt().coerceIn(30, 255)
        c.drawBitmap(capa, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alfa })
        capa.recycle()

        // 3) Cristal: burbujas y destellos encima
        burbujas(c, r)
        destellos(c, r, d)
        return salida
    }

    /** Reflejo curvo de cristal en la parte de arriba, estilo Frutiger Aero. */
    private fun brillo(c: Canvas, r: RectF) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.save()
        c.clipRect(r)
        p.shader = LinearGradient(0f, r.top, 0f, r.top + r.height() * 0.48f,
            Color.argb(100, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
        c.drawOval(RectF(r.left - r.width() * 0.25f, r.top - r.height() * 0.55f,
            r.right + r.width() * 0.25f, r.top + r.height() * 0.44f), p)
        c.restore()
    }

    private fun burbujas(c: Canvas, r: RectF) {
        // x, y y tamaño de cada burbuja, en proporción al cuadro
        val lista = arrayOf(
            floatArrayOf(0.92f, 0.14f, 0.07f), floatArrayOf(0.975f, 0.34f, 0.03f), floatArrayOf(0.84f, 0.05f, 0.025f),
            floatArrayOf(0.07f, 0.82f, 0.065f), floatArrayOf(0.17f, 0.94f, 0.03f), floatArrayOf(0.03f, 0.62f, 0.022f)
        )
        val m = min(r.width(), r.height())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (b in lista) {
            val cx = r.left + r.width() * b[0]
            val cy = r.top + r.height() * b[1]
            val rad = max(1f, m * b[2])
            p.shader = RadialGradient(cx, cy, rad,
                intArrayOf(Color.argb(12, 255, 255, 255), Color.argb(35, 190, 235, 255), Color.argb(170, 255, 255, 255)),
                floatArrayOf(0f, 0.78f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, rad, p)
            val rx = cx - rad * 0.35f
            val ry = cy - rad * 0.4f
            p.shader = RadialGradient(rx, ry, rad * 0.38f,
                Color.argb(230, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
            c.drawCircle(rx, ry, rad * 0.38f, p)
        }
    }

    private fun destellos(c: Canvas, r: RectF, d: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210, 255, 255, 255) }
        val lista = arrayOf(floatArrayOf(0.72f, 0.12f, 1f), floatArrayOf(0.15f, 0.22f, 0.7f), floatArrayOf(0.86f, 0.78f, 0.8f))
        for (s in lista) {
            val cx = r.left + r.width() * s[0]
            val cy = r.top + r.height() * s[1]
            val largo = 9f * d * s[2]
            val ancho = 1.6f * d * s[2]
            val estrella = Path().apply {
                moveTo(cx, cy - largo)
                quadTo(cx, cy, cx + ancho, cy)
                quadTo(cx, cy, cx, cy + largo)
                quadTo(cx, cy, cx - ancho, cy)
                quadTo(cx, cy, cx, cy - largo)
                moveTo(cx - largo, cy)
                quadTo(cx, cy, cx, cy - ancho)
                quadTo(cx, cy, cx + largo, cy)
                quadTo(cx, cy, cx, cy + ancho)
                quadTo(cx, cy, cx - largo, cy)
            }
            c.drawPath(estrella, p)
        }
    }

    /** Cielo azul con sol y colinas verdes, para cuando todavía no escoges foto. */
    private fun escena(c: Canvas, r: RectF, d: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, r.top, 0f, r.bottom,
            intArrayOf(Color.rgb(25, 118, 210), Color.rgb(79, 195, 247), Color.rgb(225, 245, 254)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(r, p)
        p.shader = RadialGradient(r.left + r.width() * 0.8f, r.top + r.height() * 0.18f, max(1f, r.height() * 0.6f),
            Color.argb(210, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
        c.drawRect(r, p)
        val colina = Path().apply {
            moveTo(r.left, r.bottom - r.height() * 0.24f)
            quadTo(r.left + r.width() * 0.35f, r.bottom - r.height() * 0.46f, r.left + r.width() * 0.68f, r.bottom - r.height() * 0.27f)
            quadTo(r.left + r.width() * 0.86f, r.bottom - r.height() * 0.18f, r.right, r.bottom - r.height() * 0.3f)
            lineTo(r.right, r.bottom)
            lineTo(r.left, r.bottom)
            close()
        }
        p.shader = LinearGradient(0f, r.bottom - r.height() * 0.46f, 0f, r.bottom,
            Color.rgb(150, 222, 98), Color.rgb(38, 132, 80), Shader.TileMode.CLAMP)
        c.drawPath(colina, p)

        p.shader = null
        p.color = Color.WHITE
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.textSize = max(1f, min(r.height() * 0.14f, r.width() * 0.09f))
        p.setShadowLayer(4f * d, 0f, 1.5f * d, Color.argb(120, 0, 40, 90))
        c.drawText("Mi turno", r.centerX(), r.centerY() - p.textSize * 0.25f, p)
        p.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        p.textSize *= 0.4f
        c.drawText("Widget apagado · escoge tu foto en la app", r.centerX(), r.centerY() + p.textSize * 1.7f, p)
    }
}
