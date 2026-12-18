package com.manuel.miturno

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL

/** Resultado de buscar el horario en internet. */
class Descarga(val cambio: Boolean, val error: Boolean, val mensaje: String)

/**
 * Baja el horario de un archivo de texto en internet (tu proyecto de GitHub).
 * Solo cambia el horario de la app cuando el archivo de internet cambió,
 * así que si pegas uno a mano no se borra hasta que haya uno nuevo en internet.
 */
object Internet {
    const val URL_DEFECTO = "https://raw.githubusercontent.com/manualintheusa-spec/Mi-horario/main/horario.txt"

    /** Cada cuánto revisa el widget por su cuenta: 3 horas. */
    const val CADA = 3 * 60 * 60 * 1000L

    fun toca(ctx: Context, cada: Long): Boolean =
        System.currentTimeMillis() - Datos.prefs(ctx).getLong("ultimaRevision", 0L) > cada

    /** Bloquea mientras descarga: llámalo fuera del hilo principal. */
    fun descargar(ctx: Context): Descarga {
        val p = Datos.prefs(ctx)
        val ahora = System.currentTimeMillis()
        p.edit().putLong("ultimaRevision", ahora).apply()
        val base = Ajustes.cargar(ctx).url.trim().ifBlank { URL_DEFECTO }
        var con: HttpURLConnection? = null
        return try {
            val direccion = base + (if (base.contains('?')) "&" else "?") + "t=" + (ahora / 60000)
            con = URL(direccion).openConnection() as HttpURLConnection
            con.connectTimeout = 5000
            con.readTimeout = 5000
            con.useCaches = false
            val codigo = con.responseCode
            if (codigo != 200) {
                Descarga(false, true, "No encontré el horario en internet (error $codigo).")
            } else {
                val texto = con.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    .replace("\r", "").trim()
                val r = Horario.parse(texto)
                when {
                    texto == p.getString("remoto", null) ->
                        Descarga(false, false, "Ya tienes el horario más nuevo.")
                    r.errores.isNotEmpty() || r.semana.none { it.yo != null } ->
                        Descarga(false, true, "El horario de internet tiene un error; no lo cambié.")
                    else -> {
                        p.edit().putString("remoto", texto).apply()
                        Datos.guardarTexto(ctx, texto, "internet")
                        Descarga(true, false, "Listo: bajé el horario nuevo.")
                    }
                }
            }
        } catch (e: Exception) {
            Descarga(false, true, "Sin conexión. Lo vuelvo a intentar más tarde.")
        } finally {
            con?.disconnect()
        }
    }
}
