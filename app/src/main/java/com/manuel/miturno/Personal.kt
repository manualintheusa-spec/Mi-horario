package com.manuel.miturno

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

/** Una regla de insignia: su emoji sale en el widget cuando la regla se cumple. */
class Insignia(
    var emoji: String = "⭐",
    var tipo: Int = CON,
    var persona: String = "",
    var dias: Int = 0,      // un bit por día: 1 shl índice (0 = domingo)
    var numero: Int = 0     // medias horas, minutos del día o personas, según el tipo
) {
    fun copia() = Insignia(emoji, tipo, persona, dias, numero)

    fun descripcion(h24: Boolean): String = when (tipo) {
        CON -> "Trabajo con " + persona.ifBlank { "…" }
        DIA -> "Trabajo el " + diasTexto()
        CIERRO -> "Me toca cerrar"
        LARGO -> "Mi turno es de " + mediasHoras(numero) + " o más"
        TEMPRANO -> "Entro antes de las " + Horario.fmt(numero, h24)
        POCOS -> if (numero == 0) "Nadie más trabaja conmigo"
            else "Trabajo con $numero " + (if (numero == 1) "compañero" else "compañeros") + " o menos"
        MUCHOS -> "Trabajo con $numero " + (if (numero == 1) "compañero" else "compañeros") + " o más"
        FAVORITO -> "Trabajo con alguno de mis favoritos ★"
        DESCANSO -> "Hoy descanso"
        else -> ""
    }

    fun diasTexto(): String {
        val nombres = Horario.ORDEN_CORTO.filter { ((dias shr it) and 1) == 1 }.map { Horario.NOM[it].lowercase() }
        return when (nombres.size) {
            0 -> "…"
            1 -> nombres[0]
            else -> nombres.dropLast(1).joinToString(", ") + " o " + nombres.last()
        }
    }

    companion object {
        const val CON = 0
        const val DIA = 1
        const val CIERRO = 2
        const val LARGO = 3
        const val TEMPRANO = 4
        const val POCOS = 5
        const val MUCHOS = 6
        const val FAVORITO = 7
        const val DESCANSO = 8

        val TIPOS = listOf(
            "Trabajo con alguien",
            "Trabajo ciertos días",
            "Me toca cerrar",
            "Mi turno es largo",
            "Entro temprano",
            "Somos pocos",
            "Somos muchos",
            "Trabajo con un favorito ★",
            "Hoy descanso"
        )

        fun defecto(tipo: Int): Int = when (tipo) {
            LARGO -> 14
            TEMPRANO -> 12 * 60
            POCOS -> 3
            MUCHOS -> 6
            else -> 0
        }

        fun mediasHoras(v: Int): String = if (v % 2 == 0) "${v / 2} h" else "${v / 2}.5 h"
    }
}

/** Cómo quieres ver a tus compañeros: colores, favoritos, ocultos e insignias. */
class Personal(
    val colores: MutableMap<String, Int> = mutableMapOf(),
    val favoritos: MutableSet<String> = mutableSetOf(),
    val ocultos: MutableSet<String> = mutableSetOf(),
    val insignias: MutableList<Insignia> = mutableListOf()
) {
    fun esFavorito(n: String) = clave(n) in favoritos
    fun estaOculto(n: String) = clave(n) in ocultos
    fun colorElegido(n: String): Int? = colores[clave(n)]

    /** El color de alguien: el que escogiste, o uno fijo según su nombre. */
    fun color(n: String): Int = colores[clave(n)] ?: PALETA[Math.floorMod(clave(n).hashCode(), PALETA.size)]

    fun alternarFavorito(n: String) {
        val k = clave(n)
        if (!favoritos.remove(k)) favoritos.add(k)
    }

    fun alternarOculto(n: String) {
        val k = clave(n)
        if (!ocultos.remove(k)) ocultos.add(k)
    }

    /** Emojis de las reglas que se cumplen para el día que enseña el widget (máximo 4). */
    fun activas(semana: List<Dia>, idx: Int, hoy: Int): List<String> {
        val dia = semana[idx]
        val yo = dia.yo
        val con = if (yo == null) emptyList() else dia.gente.filter { Horario.seTraslapa(it, yo) }
        val salen = mutableListOf<String>()
        for (r in insignias) {
            val cumple = when (r.tipo) {
                Insignia.CON -> yo != null && con.any { clave(it.nombre) == clave(r.persona) }
                Insignia.DIA -> yo != null && ((r.dias shr idx) and 1) == 1
                Insignia.CIERRO -> yo != null && yo.e > dia.cierre
                Insignia.LARGO -> yo != null && yo.e - yo.s >= r.numero * 30
                Insignia.TEMPRANO -> yo != null && yo.s < r.numero
                Insignia.POCOS -> yo != null && con.size <= r.numero
                Insignia.MUCHOS -> yo != null && con.size >= r.numero
                Insignia.FAVORITO -> yo != null && con.any { esFavorito(it.nombre) }
                Insignia.DESCANSO -> semana[hoy].yo == null
                else -> false
            }
            if (cumple && r.emoji.isNotBlank() && r.emoji !in salen) salen.add(r.emoji)
            if (salen.size == 4) break
        }
        return salen
    }

    fun guardar(ctx: Context) {
        val o = JSONObject()
        val col = JSONObject()
        for ((k, v) in colores) col.put(k, v)
        o.put("colores", col)
        o.put("favoritos", JSONArray(favoritos.toList()))
        o.put("ocultos", JSONArray(ocultos.toList()))
        val lista = JSONArray()
        for (i in insignias) {
            val j = JSONObject()
            j.put("e", i.emoji)
            j.put("t", i.tipo)
            j.put("p", i.persona)
            j.put("d", i.dias)
            j.put("n", i.numero)
            lista.put(j)
        }
        o.put("insignias", lista)
        Datos.prefs(ctx).edit().putString("personal", o.toString()).apply()
    }

    companion object {
        fun clave(n: String) = n.trim().lowercase()

        val PALETA = intArrayOf(
            Color.rgb(167, 139, 250), Color.rgb(245, 166, 35), Color.rgb(255, 122, 89),
            Color.rgb(240, 111, 164), Color.rgb(79, 209, 197), Color.rgb(255, 209, 102),
            Color.rgb(142, 197, 255), Color.rgb(195, 232, 141), Color.rgb(250, 160, 200),
            Color.rgb(120, 220, 140)
        )

        /** Colores para escoger el de cada compañero. */
        val COLORES = listOf(
            Color.rgb(167, 139, 250), Color.rgb(124, 92, 255), Color.rgb(47, 124, 246), Color.rgb(142, 197, 255),
            Color.rgb(79, 209, 197), Color.rgb(20, 184, 166), Color.rgb(120, 220, 140), Color.rgb(195, 232, 141),
            Color.rgb(255, 209, 102), Color.rgb(245, 166, 35), Color.rgb(255, 122, 89), Color.rgb(255, 92, 92),
            Color.rgb(240, 111, 164), Color.rgb(250, 160, 200), Color.rgb(176, 184, 196), Color.WHITE
        )

        /** Emojis para las insignias: los tuyos primero. */
        val EMOJIS = listOf(
            "🥀", "🍄", "🫂", "⚠️", "🆘", "💀",
            "⭐", "🔥", "🔒", "🌙", "☕", "😴",
            "🎉", "💰", "🧹", "👑", "❤️", "😎",
            "👀", "🍕", "💪", "🤡", "😈", "🙏"
        )

        fun inicial() = mutableListOf(
            Insignia("🔒", Insignia.CIERRO),
            Insignia("🔥", Insignia.LARGO, numero = 14),
            Insignia("⚠️", Insignia.POCOS, numero = 3),
            Insignia("😴", Insignia.DESCANSO)
        )

        fun cargar(ctx: Context): Personal {
            val s = Datos.prefs(ctx).getString("personal", null) ?: return Personal(insignias = inicial())
            return try {
                val o = JSONObject(s)
                val p = Personal()
                o.optJSONObject("colores")?.let { c ->
                    val llaves = c.keys()
                    while (llaves.hasNext()) {
                        val k = llaves.next()
                        p.colores[k] = c.getInt(k)
                    }
                }
                o.optJSONArray("favoritos")?.let { a -> for (i in 0 until a.length()) p.favoritos.add(a.getString(i)) }
                o.optJSONArray("ocultos")?.let { a -> for (i in 0 until a.length()) p.ocultos.add(a.getString(i)) }
                o.optJSONArray("insignias")?.let { a ->
                    for (i in 0 until a.length()) {
                        val j = a.getJSONObject(i)
                        p.insignias.add(Insignia(j.optString("e", "⭐"), j.optInt("t"), j.optString("p"), j.optInt("d"), j.optInt("n")))
                    }
                }
                p
            } catch (e: Exception) {
                Personal(insignias = inicial())
            }
        }
    }
}
