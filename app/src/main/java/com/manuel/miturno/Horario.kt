package com.manuel.miturno

import android.content.Context

data class Turno(val nombre: String, val s: Int, val e: Int)

class Dia {
    var yo: Turno? = null
    val gente = mutableListOf<Turno>()
    var cierre: Int = -1
}

class Resultado(val semana: List<Dia>, val errores: List<Int>)

object Horario {
    val COD = listOf("D", "L", "M", "X", "J", "V", "S")
    val LET = listOf("D", "L", "M", "Mi", "J", "V", "S")
    val NOM = listOf("Domingo", "Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado")

    /** Orden de las 7 casillas del formato corto: de lunes a domingo. */
    val ORDEN_CORTO = intArrayOf(1, 2, 3, 4, 5, 6, 0)

    val EJEMPLO = listOf(
        "# Horario de ejemplo",
        "# Una línea por persona, de lunes a domingo. Un guion (-) es día libre.",
        "CIERRE 21",
        "TU 10-17:30 - 17-22 11-14:30 15-22 12-18 -",
        "Ana 9-15 - 15-21 - 11-17 - -",
        "Luis 11-18 - 12-17:30 - - 12-20 -",
        "Carlos - - 16-22 - 16-22 - -",
        "Rosa - - 18-22 11-16 - - -",
        "Beto - - - 10-15 - 14-22 -"
    ).joinToString("\n")

    private val reHora = Regex("^(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a|p)?$", RegexOption.IGNORE_CASE)
    private val reTu = Regex("^t[uú]$", RegexOption.IGNORE_CASE)
    private val libres = setOf("-", "–", "—", "off", "roff", "x", "libre", "prep", "bake", "pizzas", "prep/lines", "lines")

    fun hm(t: String): Int? {
        val m = reHora.find(t.trim()) ?: return null
        var h = m.groupValues[1].toInt()
        val mi = m.groupValues[2].ifEmpty { "0" }.toInt()
        val ap = m.groupValues[3].lowercase()
        if (ap.startsWith("p") && h < 12) h += 12
        if (ap.startsWith("a") && h == 12) h = 0
        if (h > 24 || mi > 59) return null
        return h * 60 + mi
    }

    /** Lee "17-22" o "8:30-15". Devuelve entrada y salida en minutos, o null si no se entiende. */
    private fun rango(tok: String): Pair<Int, Int>? {
        val partes = tok.replace('–', '-').split("-")
        if (partes.size != 2) return null
        val s = hm(partes[0]) ?: return null
        var e = hm(partes[1]) ?: return null
        if (e <= s) e += 1440
        return Pair(s, e)
    }

    private fun esLibre(tok: String) = tok.lowercase() in libres
    private fun esCasilla(tok: String) = esLibre(tok) || rango(tok) != null

    /**
     * Lee el horario. Acepta dos formatos:
     * corto: "Ana 8-15 8-15 - - 17-22 - -" (nombre y 7 casillas de lunes a domingo)
     * largo: "L Ana 8:00-15:00" (día, nombre y horas)
     */
    fun parse(texto: String): Resultado {
        val semana = List(7) { Dia() }
        val errores = mutableListOf<Int>()
        var cierreGeneral = 21 * 60
        val cierreDia = IntArray(7) { -1 }
        texto.replace("\r", "").split("\n").forEachIndexed { n, raw ->
            val linea = raw.trim()
            if (linea.isEmpty() || linea.startsWith("#") || linea.startsWith("```")) return@forEachIndexed
            val t = linea.split(Regex("\\s+"))
            val c0 = t[0].uppercase()

            // Cierre: "CIERRE 21" o "CIERRE 21 21 21 21 22 22 21"
            if (c0 == "CIERRE") {
                when (t.size) {
                    2 -> {
                        val v = hm(t[1])
                        if (v == null) errores.add(n + 1) else cierreGeneral = v
                    }
                    8 -> for (k in 0..6) {
                        if (esLibre(t[k + 1])) continue
                        val v = hm(t[k + 1])
                        if (v == null) {
                            errores.add(n + 1)
                            break
                        }
                        cierreDia[ORDEN_CORTO[k]] = v
                    }
                    else -> errores.add(n + 1)
                }
                return@forEachIndexed
            }

            // Formato corto: nombre y 7 casillas
            if (t.size >= 8 && t.takeLast(7).all { esCasilla(it) }) {
                val nombre = t.subList(0, t.size - 7).joinToString(" ")
                val casillas = t.takeLast(7)
                for (k in 0..6) {
                    if (esLibre(casillas[k])) continue
                    val r = rango(casillas[k]) ?: continue
                    agrega(semana[ORDEN_CORTO[k]], nombre, r.first, r.second)
                }
                return@forEachIndexed
            }

            // Formato largo: "L Ana 16:00-21:00"
            var c = c0
            if (c == "MI") c = "X"
            val i = COD.indexOf(c)
            if (i < 0 || t.size < 3) {
                errores.add(n + 1)
                return@forEachIndexed
            }
            if (t[1].uppercase() == "CIERRE") {
                val v = hm(t[2])
                if (v == null) errores.add(n + 1) else cierreDia[i] = v
                return@forEachIndexed
            }
            val r = rango(t.last())
            if (r == null) {
                errores.add(n + 1)
                return@forEachIndexed
            }
            agrega(semana[i], t.subList(1, t.size - 1).joinToString(" "), r.first, r.second)
        }
        for (k in 0..6) semana[k].cierre = if (cierreDia[k] >= 0) cierreDia[k] else cierreGeneral
        return Resultado(semana, errores)
    }

    private fun agrega(dia: Dia, nombre: String, s: Int, e: Int) {
        val limpio = nombre.replace(".", "").trim()
        if (reTu.matches(limpio)) dia.yo = Turno("TÚ", s, e) else dia.gente.add(Turno(limpio, s, e))
    }

    /** Saca el horario de un texto copiado: si viene dentro de un bloque ``` usa solo lo de adentro. */
    fun extraer(copiado: String): String {
        val s = copiado.replace("\r", "")
        val a = s.indexOf("```")
        if (a < 0) return s.trim()
        val salto = s.indexOf('\n', a)
        val inicio = if (salto < 0) a + 3 else salto + 1
        val b = s.indexOf("```", inicio)
        return (if (b >= 0) s.substring(inicio, b) else s.substring(inicio)).trim()
    }

    /** Todos los compañeros del horario, sin repetir, en orden alfabético. */
    fun nombres(semana: List<Dia>): List<String> =
        semana.flatMap { d -> d.gente.map { it.nombre } }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }

    fun fmt(m0: Int, h24: Boolean = false): String {
        val m = ((m0 % 1440) + 1440) % 1440
        var h = m / 60
        val mi = m % 60
        if (h24) return "$h:${mi.toString().padStart(2, '0')}"
        val ap = if (h >= 12) "pm" else "am"
        h = if (h % 12 == 0) 12 else h % 12
        return "$h:${mi.toString().padStart(2, '0')} $ap"
    }

    fun corta(m0: Int, h24: Boolean = false): String {
        val m = ((m0 % 1440) + 1440) % 1440
        val h = if (h24) m / 60 else if ((m / 60) % 12 == 0) 12 else (m / 60) % 12
        val mi = m % 60
        return if (mi != 0) "$h:${mi.toString().padStart(2, '0')}" else "$h"
    }

    fun dur(m0: Int): String {
        val m = maxOf(0, m0)
        val h = m / 60
        val mi = m % 60
        return when {
            h > 0 && mi > 0 -> "$h h $mi min"
            h > 0 -> "$h h"
            else -> "$mi min"
        }
    }

    fun horas(t: Turno): Double = Math.round((t.e - t.s) / 6.0) / 10.0

    fun horasTxt(t: Turno): String {
        val h = horas(t)
        return if (h == Math.floor(h)) "${h.toInt()}h" else "${h}h"
    }

    fun seTraslapa(p: Turno, yo: Turno) = p.s < yo.e && p.e > yo.s
}

object Datos {
    const val PREFS = "miturno"

    fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun leerTexto(ctx: Context, k: String): String? = prefs(ctx).all[k] as? String
    fun texto(ctx: Context): String = leerTexto(ctx, "texto") ?: Horario.EJEMPLO
    fun esEjemplo(ctx: Context): Boolean = leerTexto(ctx, "texto") == null
    fun semana(ctx: Context): List<Dia> = Horario.parse(texto(ctx)).semana

    /** De dónde salió el horario: "manual" o "internet". */
    fun origen(ctx: Context): String = leerTexto(ctx, "origen") ?: "manual"
    fun numero(ctx: Context, k: String): Long = prefs(ctx).all[k] as? Long ?: 0L

    /** Guarda un horario nuevo. origen: "manual" o "internet". */
    fun guardarTexto(ctx: Context, texto: String, origen: String) {
        prefs(ctx).edit()
            .putString("texto", texto)
            .putString("origen", origen)
            .putLong("actualizado", System.currentTimeMillis())
            .apply()
    }
}
