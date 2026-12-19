package com.manuel.miturno

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color
import android.os.Build

/** Todo lo que se puede personalizar del widget. */
data class Ajustes(
    var tinte: Int = Color.WHITE,
    var opacidad: Int = 18,
    var radio: Int = 18,
    var letras: Int = 0,          // 0 automático, 1 claras, 2 oscuras
    var fuente: Int = 0,          // 0 moderna, 1 compacta, 2 clásica
    var escala: Int = 100,        // % del tamaño del texto
    var colorTu: Int = 0xFF2F7CF6.toInt(),
    var colorFalta: Int = 0xFF6EE1C8.toInt(),
    var verdeMenos: Int = 8,      // en medias horas: 8 = 4 h
    var rojoMas: Int = 12,        // en medias horas: 12 = 6 h
    var antes: Int = 120,         // minutos antes de entrar para el modo reloj
    var h24: Boolean = false,
    var lunes: Boolean = false,
    var horasDias: Boolean = true,
    var iconos: Boolean = true,
    var porcentaje: Boolean = true,
    var fondoVista: Int = 0xFF2F4A33.toInt(),
    var encendido: Boolean = true,
    var auto: Boolean = true,     // buscar horario nuevo en internet
    var url: String = Internet.URL_DEFECTO,
    var nombreHoja: String = "Manuel",
    var fotoAlfa: Int = 92        // % de la foto cuando el widget está apagado
) {
    fun guardar(ctx: Context) {
        Datos.prefs(ctx).edit()
            .putInt("tinte", tinte).putInt("opacidad", opacidad).putInt("radio", radio)
            .putInt("letras", letras).putInt("fuente", fuente).putInt("escala", escala)
            .putInt("colorTu", colorTu).putInt("colorFalta", colorFalta)
            .putInt("verdeMenos", verdeMenos).putInt("rojoMas", rojoMas).putInt("antes", antes)
            .putBoolean("h24", h24).putBoolean("lunes", lunes).putBoolean("horasDias", horasDias)
            .putBoolean("iconos", iconos).putBoolean("porcentaje", porcentaje)
            .putInt("fondoVista", fondoVista)
            .putBoolean("encendido", encendido).putBoolean("auto", auto)
            .putString("url", url).putString("nombreHoja", nombreHoja)
            .putInt("fotoAlfa", fotoAlfa)
            .apply()
    }

    /** Decide si las letras van oscuras. En automático lo decide según el fondo de pantalla. */
    fun letrasOscuras(ctx: Context): Boolean = when (letras) {
        1 -> false
        2 -> true
        else -> fondoClaro(ctx)
    }

    private fun fondoClaro(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return false
        return try {
            val wc: WallpaperColors = WallpaperManager.getInstance(ctx)
                .getWallpaperColors(WallpaperManager.FLAG_SYSTEM) ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (wc.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
            } else {
                Color.luminance(wc.primaryColor.toArgb()) > 0.6f
            }
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        fun cargar(ctx: Context): Ajustes {
            val p = Datos.prefs(ctx)
            val m = p.all
            // Lee cada valor solo si es del tipo correcto: un dato viejo de otro tipo ya no tumba la app
            fun i(k: String, def: Int) = (m[k] as? Int) ?: def
            fun b(k: String, def: Boolean) = (m[k] as? Boolean) ?: def
            fun s(k: String, def: String) = (m[k] as? String) ?: def
            // La versión anterior guardaba ahí un texto por error; se borra para que no estorbe
            if (m["fuente"] is String) p.edit().remove("fuente").apply()
            val d = Ajustes()
            return Ajustes(
                tinte = i("tinte", d.tinte),
                opacidad = i("opacidad", d.opacidad),
                radio = i("radio", d.radio),
                letras = i("letras", if (b("oscuro", false)) 2 else d.letras),
                fuente = i("fuente", d.fuente),
                escala = i("escala", d.escala),
                colorTu = i("colorTu", d.colorTu),
                colorFalta = i("colorFalta", d.colorFalta),
                verdeMenos = i("verdeMenos", d.verdeMenos),
                rojoMas = i("rojoMas", d.rojoMas),
                antes = i("antes", d.antes),
                h24 = b("h24", d.h24),
                lunes = b("lunes", d.lunes),
                horasDias = b("horasDias", d.horasDias),
                iconos = b("iconos", d.iconos),
                porcentaje = b("porcentaje", d.porcentaje),
                fondoVista = i("fondoVista", d.fondoVista),
                encendido = b("encendido", d.encendido),
                auto = b("auto", d.auto),
                url = s("url", d.url),
                nombreHoja = s("nombreHoja", d.nombreHoja),
                fotoAlfa = i("fotoAlfa", d.fotoAlfa)
            )
        }
    }
}
