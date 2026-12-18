package com.manuel.miturno

/** Instrucciones para que cualquier otra IA convierta la foto del horario al formato de la app. */
object Prompt {
    fun texto(nombre: String): String {
        val n = nombre.trim().ifBlank { "Manuel" }
        return listOf(
            "Te voy a mandar una foto del horario semanal de mi trabajo. Yo aparezco en la hoja como \"$n\". Conviértelo a este formato exacto, que es el que lee mi app:",
            "",
            "CIERRE 21",
            "TU lun mar mié jue vie sáb dom",
            "Nombre lun mar mié jue vie sáb dom",
            "",
            "Reglas:",
            "- La primera línea siempre es CIERRE 21 (el restaurante cierra a las 9 pm).",
            "- La segunda línea es mi turno, con el nombre TU en lugar de \"$n\".",
            "- Después va una línea por cada compañero que trabaja al mismo tiempo que yo al menos un día. Si tienes duda, inclúyelo.",
            "- Cada línea lleva siempre 7 casillas, de lunes a domingo, separadas por un espacio.",
            "- Cada casilla es la hora de entrada y de salida en formato de 24 horas, sin espacios: 17-22, 8:30-15, 11-17:30.",
            "- Si ese día no trabaja (off, OFF, ROFF) o no tiene horas (prep, bake, pizzas, prep/lines), pon un guion: -",
            "- Escribe el nombre como aparece en la hoja, sin puntos (Maria .A se escribe Maria A).",
            "- Si dice 12:00am pero el turno es de día, es mediodía: escríbelo como 12.",
            "- Si algo está tachado o tiene algo escrito a mano encima, usa lo nuevo.",
            "- La foto puede estar chueca: revisa bien que cada horario sea del renglón correcto, sobre todo en los renglones de abajo.",
            "",
            "Responde solo con el horario dentro de un bloque de código y, debajo del bloque, una lista corta de lo que no pudiste leer bien.",
            "",
            "Ejemplo de respuesta:",
            "```",
            "CIERRE 21",
            "TU 17-22 17-22 - - 12-22 11-17 -",
            "Emily R - 11-22 - 10-15 - 8-15 8-15",
            "Maria A 8-15 8-15 8-15 8-15 8-15 8-15 -",
            "```"
        ).joinToString("\n")
    }
}
