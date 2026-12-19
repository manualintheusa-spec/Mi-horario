package com.manuel.miturno

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar
import java.util.Collections
import kotlin.math.max

class MainActivity : Activity() {

    private val FONDO = Color.rgb(243, 244, 246)
    private val TINTA = Color.rgb(21, 23, 26)
    private val GRIS = Color.rgb(106, 112, 122)
    private val ACENTO = Color.rgb(47, 124, 246)
    private val ROJO = Color.rgb(200, 40, 40)
    private val VERDE = Color.rgb(22, 128, 76)
    private val SUAVE = Color.rgb(247, 248, 250)
    private val LINEA = Color.rgb(226, 229, 234)
    private val AMBAR = Color.rgb(245, 166, 35)
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var aj: Ajustes
    private lateinit var per: Personal
    private lateinit var col: LinearLayout
    private lateinit var vista: ImageView
    private lateinit var marcoVista: FrameLayout
    private lateinit var vistaApagado: ImageView
    private lateinit var marcoApagado: FrameLayout
    private lateinit var botonFoto: TextView
    private lateinit var estadoHorario: TextView
    private lateinit var mensaje: TextView
    private lateinit var campo: EditText
    private lateinit var listaInsignias: LinearLayout
    private lateinit var listaCompaneros: LinearLayout
    private lateinit var estadoInternet: TextView
    private var px = 1f
    private var fotoCache: Bitmap? = null
    private var fotoMarca = -1L

    private fun dp(v: Float) = (v * px).toInt()
    private fun dp(v: Int) = dp(v.toFloat())

    private fun fondo(color: Int, radio: Float, borde: Int = 0, grosor: Float = 1f) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radio * px
        if (borde != 0) setStroke(dp(grosor), borde)
    }

    private fun conToque(d: Drawable) = RippleDrawable(ColorStateList.valueOf(Color.argb(40, 0, 0, 0)), d, null)

    private fun lp(arriba: Int = 0, ancho: Int = MATCH) =
        LinearLayout.LayoutParams(ancho, WRAP).apply { topMargin = dp(arriba) }

    private fun txt(s: String, size: Float, color: Int = TINTA, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setLineSpacing(0f, 1.15f)
    }

    private fun observador(al: (String) -> Unit) = object : TextWatcher {
        override fun afterTextChanged(s: Editable?) {
            al(s?.toString() ?: "")
        }
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
    }

    private fun caja(texto: String, mono: Boolean = false) = EditText(this).apply {
        setText(texto)
        textSize = if (mono) 13f else 15f
        if (mono) typeface = Typeface.MONOSPACE
        setTextColor(TINTA)
        setSingleLine(true)
        background = fondo(SUAVE, 12f, LINEA)
        setPadding(dp(12), dp(10), dp(12), dp(10))
    }

    // ---------- Pantalla ----------

    /** true cuando la pantalla se armó bien; si algo falla, se enseña el error en vez de cerrarse. */
    private var listo = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        px = resources.displayMetrics.density

        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = FONDO
            window.navigationBarColor = FONDO
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }

        try {
            construir()
            listo = true
        } catch (e: Throwable) {
            pantallaError(e)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!listo) return
        try {
            muestra()
            pintarEstado()
        } catch (e: Throwable) {
            pantallaError(e)
            return
        }
        if (aj.encendido && aj.auto && Internet.toca(this, 10 * 60 * 1000L)) buscarHorario(false)
    }

    /** Si algo falla, enseña el error con un botón para copiarlo, en vez de que la app se cierre. */
    private fun pantallaError(e: Throwable) {
        listo = false
        Errores.guardar(this, e)
        val detalle = android.util.Log.getStackTraceString(e)
        val caja = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(32), dp(18), dp(32))
        }
        caja.addView(txt("Mi turno tuvo un error", 24f, bold = true))
        caja.addView(txt("Toca «Copiar error» y mándaselo a Claude para que lo arregle.", 15f, GRIS), lp(6))
        val copiar = boton("Copiar error", true)
        copiar.setOnClickListener { copiarTexto("Error de Mi turno", detalle, "Error copiado") }
        caja.addView(copiar, LinearLayout.LayoutParams(MATCH, dp(48)).apply { topMargin = dp(18) })
        val reintentar = boton("Reintentar", false)
        reintentar.setOnClickListener { recreate() }
        caja.addView(reintentar, LinearLayout.LayoutParams(MATCH, dp(48)).apply { topMargin = dp(8) })
        caja.addView(txt(detalle, 11f, GRIS).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }, lp(18))
        setContentView(ScrollView(this).apply {
            setBackgroundColor(FONDO)
            addView(caja)
        })
    }

    private fun copiarTexto(titulo: String, texto: String, aviso: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(titulo, texto))
        Toast.makeText(this, aviso, Toast.LENGTH_SHORT).show()
    }

    private fun construir() {
        aj = Ajustes.cargar(this)
        per = Personal.cargar(this)

        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(22), dp(16), dp(40))
        }
        col.addView(txt("Mi turno", 30f, bold = true), lp())
        col.addView(txt("Tu horario y con quién trabajas, en tu pantalla de inicio.", 15f, GRIS), lp(2))

        seccionErrorAnterior()
        seccionEncendido()
        seccionVista()
        seccionHorario()
        seccionInsignias()
        seccionCompaneros()
        seccionApagado()
        seccionApariencia()
        seccionColores()
        seccionComportamiento()
        seccionInternet()
        seccionOtraIA()
        seccionAyuda()

        setContentView(ScrollView(this).apply {
            setBackgroundColor(FONDO)
            isFillViewport = true
            addView(col)
        })
    }

    // ---------- Secciones ----------

    /** Si la app se cerró por un error la vez pasada, lo enseña para poder copiarlo. */
    private fun seccionErrorAnterior() {
        val error = Errores.leer(this) ?: return
        val t = tarjeta("La app se cerró por un error", "Cópialo y mándaselo a Claude para que lo arregle.")
        val fila = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val copiar = boton("Copiar error", true)
        val ocultar = boton("Ocultar", false)
        fila.addView(copiar, LinearLayout.LayoutParams(0, dp(46), 1.3f))
        fila.addView(ocultar, LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(8) })
        t.addView(fila, lp(10))
        copiar.setOnClickListener { copiarTexto("Error de Mi turno", error, "Error copiado") }
        ocultar.setOnClickListener {
            Errores.borrar(this)
            t.visibility = View.GONE
        }
    }

    private fun seccionEncendido() {
        val t = tarjeta("Widget")
        t.addView(interruptor("Encendido", aj.encendido) { v ->
            aj.encendido = v
            cambio()
            Toast.makeText(this, if (v) "Widget encendido" else "Widget apagado: ahora enseña tu foto", Toast.LENGTH_SHORT).show()
        }, lp(6))
        t.addView(txt("Apagado no se actualiza ni gasta batería, y enseña tu foto con los bordes difuminados.", 12f, GRIS), lp(2))
    }

    private fun seccionVista() {
        vista = ImageView(this).apply { adjustViewBounds = true }
        marcoVista = FrameLayout(this).apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            addView(vista, FrameLayout.LayoutParams(MATCH, WRAP))
        }
        col.addView(marcoVista, lp(18))
        val fondos = listOf(Color.rgb(47, 74, 51), Color.rgb(31, 58, 95), Color.rgb(59, 42, 77), Color.rgb(18, 19, 22),
            Color.rgb(201, 214, 223), Color.rgb(241, 228, 211), Color.rgb(244, 192, 209))
        col.addView(txt("Fondo de la vista previa", 13f, GRIS), lp(10))
        col.addView(muestras(fondos, aj.fondoVista, 28) { aj.fondoVista = it; cambio(false) }, lp(6))
    }

    private fun seccionHorario() {
        val t = tarjeta("Tu horario")
        estadoHorario = txt("", 13f, GRIS)
        t.addView(estadoHorario, lp(4))
        val reemplazar = boton("Reemplazar con lo copiado", true)
        t.addView(reemplazar, LinearLayout.LayoutParams(MATCH, dp(50)).apply { topMargin = dp(12) })
        val fila = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val bInternet = boton("Buscar en internet", false)
        val bEditar = boton("Ver o editar", false)
        fila.addView(bInternet, LinearLayout.LayoutParams(0, dp(46), 1f))
        fila.addView(bEditar, LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(8) })
        t.addView(fila, lp(8))
        mensaje = txt("", 13f, GRIS)
        t.addView(mensaje, lp(6))

        val editor = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        editor.addView(txt("Una línea por persona, de lunes a domingo. Tu línea empieza con TU y un guion (-) es día libre:\nTU 17-22 17-22 - - 12-22 11-17 -", 12f, GRIS), lp(8))
        campo = EditText(this).apply {
            setText(Datos.texto(this@MainActivity))
            typeface = Typeface.MONOSPACE
            textSize = 13f
            setTextColor(TINTA)
            minLines = 8
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSingleLine(false)
            setHorizontallyScrolling(true)
            background = fondo(SUAVE, 14f, LINEA)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        editor.addView(campo, lp(8))
        val filaEd = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val bGuardar = boton("Guardar", true)
        val bEjemplo = boton("Ejemplo", false)
        filaEd.addView(bGuardar, LinearLayout.LayoutParams(0, dp(46), 1.3f))
        filaEd.addView(bEjemplo, LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(8) })
        editor.addView(filaEd, lp(8))
        t.addView(editor, lp(0))

        reemplazar.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val copiado = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
            if (copiado.isNullOrBlank()) aviso("No hay nada copiado. Primero copia el horario.", true)
            else usarCopiado(copiado)
        }
        bInternet.setOnClickListener { buscarHorario(true) }
        bEditar.setOnClickListener {
            if (editor.visibility == View.VISIBLE) {
                editor.visibility = View.GONE
            } else {
                campo.setText(Datos.texto(this))
                editor.visibility = View.VISIBLE
            }
        }
        bGuardar.setOnClickListener {
            val v = campo.text.toString()
            val r = Horario.parse(v)
            when {
                v.isBlank() -> aviso("Escribe o pega tu horario primero.", true)
                r.errores.isNotEmpty() -> aviso("Revisa la línea " + r.errores.joinToString(", ") + ".", true)
                r.semana.none { it.yo != null } -> aviso("Falta tu turno: una línea que empiece con TU.", true)
                else -> {
                    Datos.guardarTexto(this, v.trim(), "manual")
                    horarioCambio()
                    aviso("Horario guardado.", false)
                }
            }
        }
        bEjemplo.setOnClickListener { campo.setText(Horario.EJEMPLO) }
    }

    private fun seccionInsignias() {
        val t = tarjeta("Insignias", "Emojis que salen en los cuadritos de abajo del widget cuando se cumple su regla. Si se cumplen más de 4, salen las de más arriba. Toca una para cambiarla.")
        listaInsignias = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        t.addView(listaInsignias, lp(10))
        val agregar = boton("+ Agregar insignia", false)
        agregar.setOnClickListener { editarInsignia(null) }
        t.addView(agregar, LinearLayout.LayoutParams(MATCH, dp(46)).apply { topMargin = dp(10) })
        pintarInsignias()
    }

    private fun seccionCompaneros() {
        val t = tarjeta("Compañeros", "Toca el círculo para cambiar su color. ★ = favorito: sale primero y su hora siempre se ve. 👁️ = se ve en el widget, 🚫 = oculto.")
        listaCompaneros = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        t.addView(listaCompaneros, lp(8))
        pintarCompaneros()
    }

    private fun seccionApagado() {
        val t = tarjeta("Widget apagado", "Cuando lo apagas, el widget enseña esta foto con los bordes difuminados y brillo de cristal.")
        vistaApagado = ImageView(this).apply { adjustViewBounds = true }
        marcoApagado = FrameLayout(this).apply {
            setPadding(dp(10), dp(10), dp(10), dp(10))
            addView(vistaApagado, FrameLayout.LayoutParams(MATCH, WRAP))
        }
        t.addView(marcoApagado, lp(10))
        val fila = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        botonFoto = boton(if (Foto.hay(this)) "Cambiar foto" else "Elegir foto", true)
        val quitar = boton("Quitar foto", false)
        botonFoto.setOnClickListener { pedirFoto() }
        quitar.setOnClickListener {
            Foto.borrar(this)
            cambio()
        }
        fila.addView(botonFoto, LinearLayout.LayoutParams(0, dp(46), 1f))
        fila.addView(quitar, LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(8) })
        t.addView(fila, lp(10))
        etiqueta(t, "Transparencia de la foto")
        t.addView(deslizador(40, 100, aj.fotoAlfa, { "$it%" }) { aj.fotoAlfa = it }, lp(2))
    }

    private fun seccionApariencia() {
        val ap = tarjeta("Apariencia")
        etiqueta(ap, "Letras")
        ap.addView(segmentado(listOf("Automático", "Claras", "Oscuras"), aj.letras) { aj.letras = it; cambio() }, lp(8))
        ap.addView(txt("Automático cambia las letras según tu fondo de pantalla.", 12f, GRIS), lp(6))
        etiqueta(ap, "Color del cristal")
        val tintes = listOf(Color.WHITE, Color.rgb(200, 205, 212), Color.rgb(20, 22, 26),
            Color.rgb(120, 170, 255), Color.rgb(130, 220, 170), Color.rgb(255, 170, 205), Color.rgb(255, 210, 140))
        ap.addView(muestras(tintes, aj.tinte) { aj.tinte = it; cambio() }, lp(8))
        etiqueta(ap, "Transparencia del cristal")
        ap.addView(deslizador(4, 60, aj.opacidad, { "$it%" }) { aj.opacidad = it }, lp(2))
        etiqueta(ap, "Esquinas")
        ap.addView(deslizador(4, 28, aj.radio, { if (it < 10) "Rectas" else if (it < 20) "Suaves" else "Redondas" }) { aj.radio = it }, lp(2))
        etiqueta(ap, "Estilo de letra")
        ap.addView(segmentado(listOf("Moderna", "Compacta", "Clásica"), aj.fuente) { aj.fuente = it; cambio() }, lp(8))
        etiqueta(ap, "Tamaño del texto")
        ap.addView(deslizador(85, 120, aj.escala, { "$it%" }) { aj.escala = it }, lp(2))
    }

    private fun seccionColores() {
        val co = tarjeta("Colores")
        val barras = listOf(Color.rgb(47, 124, 246), Color.rgb(124, 92, 255), Color.rgb(16, 185, 129),
            Color.rgb(245, 130, 32), Color.rgb(236, 72, 153), Color.rgb(20, 22, 26), Color.WHITE)
        etiqueta(co, "Tu barra (lo que ya trabajaste)")
        co.addView(muestras(barras, aj.colorTu) { aj.colorTu = it; cambio() }, lp(8))
        val faltas = listOf(Color.rgb(110, 225, 200), Color.rgb(165, 200, 255), Color.rgb(200, 185, 255),
            Color.rgb(255, 214, 150), Color.rgb(255, 190, 215), Color.rgb(220, 224, 230))
        etiqueta(co, "Lo que te falta")
        co.addView(muestras(faltas, aj.colorFalta) { aj.colorFalta = it; cambio() }, lp(8))
        etiqueta(co, "Verde si trabajas menos de…")
        co.addView(deslizador(2, 16, aj.verdeMenos, { horasMedias(it) }) {
            aj.verdeMenos = it
            if (aj.rojoMas < it) aj.rojoMas = it
        }, lp(2))
        etiqueta(co, "Rojo si trabajas más de…")
        co.addView(deslizador(4, 20, aj.rojoMas, { horasMedias(it) }) {
            aj.rojoMas = maxOf(it, aj.verdeMenos)
        }, lp(2))
        co.addView(txt("En medio de los dos sale naranja. Los colores de cada compañero se cambian en Compañeros.", 12f, GRIS), lp(4))
    }

    private fun seccionComportamiento() {
        val cp = tarjeta("Comportamiento")
        etiqueta(cp, "Modo reloj empieza")
        val opcAntes = listOf(60, 120, 180)
        cp.addView(segmentado(listOf("1 h antes", "2 h antes", "3 h antes"), opcAntes.indexOf(aj.antes).coerceAtLeast(0)) {
            aj.antes = opcAntes[it]
            cambio()
        }, lp(8))
        etiqueta(cp, "Formato de hora")
        cp.addView(segmentado(listOf("4:00 pm", "16:00"), if (aj.h24) 1 else 0) {
            aj.h24 = it == 1
            cambio()
            pintarInsignias()
        }, lp(8))
        etiqueta(cp, "La semana empieza en")
        cp.addView(segmentado(listOf("Domingo", "Lunes"), if (aj.lunes) 1 else 0) { aj.lunes = it == 1; cambio() }, lp(8))
        cp.addView(interruptor("Horas debajo de cada día", aj.horasDias) { aj.horasDias = it; cambio() }, lp(14))
        cp.addView(interruptor("Porcentaje en tu barra", aj.porcentaje) { aj.porcentaje = it; cambio() }, lp(4))
        cp.addView(interruptor("Insignias abajo", aj.iconos) { aj.iconos = it; cambio() }, lp(4))
    }

    private fun seccionInternet() {
        val t = tarjeta("Horario desde internet", "Cuando Claude actualiza tu horario en GitHub, la app lo baja sola: revisa cada 3 horas y cada vez que la abres. Casi no gasta batería.")
        t.addView(interruptor("Buscar horario nuevo solo", aj.auto) { aj.auto = it; aj.guardar(this) }, lp(8))
        estadoInternet = txt("", 12f, GRIS)
        t.addView(estadoInternet, lp(2))
        etiqueta(t, "Dirección del archivo")
        val url = caja(aj.url, mono = true).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            textSize = 11f
        }
        url.addTextChangedListener(observador {
            aj.url = it.trim()
            aj.guardar(this)
        })
        t.addView(url, lp(6))
        val deSiempre = boton("Usar la dirección de siempre", false)
        deSiempre.setOnClickListener { url.setText(Internet.URL_DEFECTO) }
        t.addView(deSiempre, LinearLayout.LayoutParams(MATCH, dp(44)).apply { topMargin = dp(8) })
    }

    private fun seccionOtraIA() {
        val t = tarjeta("Usar otra IA", "Si un día ya no usas Claude: copia este prompt, pégalo en otra IA (ChatGPT, Gemini…) junto con la foto del horario. Luego copia lo que te responda y toca «Reemplazar con lo copiado».")
        etiqueta(t, "Tu nombre en la hoja")
        val nombre = caja(aj.nombreHoja)
        t.addView(nombre, lp(6))
        val vistaPrompt = txt(Prompt.texto(aj.nombreHoja), 12f, GRIS).apply {
            typeface = Typeface.MONOSPACE
            background = fondo(SUAVE, 12f, LINEA)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            maxLines = 7
            ellipsize = TextUtils.TruncateAt.END
            setTextIsSelectable(true)
        }
        t.addView(vistaPrompt, lp(10))
        nombre.addTextChangedListener(observador {
            aj.nombreHoja = it.trim()
            aj.guardar(this)
            vistaPrompt.text = Prompt.texto(aj.nombreHoja)
        })
        val fila = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val copiar = boton("Copiar prompt", true)
        val verTodo = boton("Ver todo", false)
        fila.addView(copiar, LinearLayout.LayoutParams(0, dp(46), 1.3f))
        fila.addView(verTodo, LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(8) })
        t.addView(fila, lp(8))
        copiar.setOnClickListener { copiarTexto("Prompt del horario", Prompt.texto(aj.nombreHoja), "Prompt copiado") }
        var abierto = false
        verTodo.setOnClickListener {
            abierto = !abierto
            vistaPrompt.maxLines = if (abierto) Int.MAX_VALUE else 7
            verTodo.text = if (abierto) "Ver menos" else "Ver todo"
        }
    }

    private fun seccionAyuda() {
        val ay = tarjeta("Cómo ponerlo")
        ay.addView(txt("1. Mantén presionada tu pantalla de inicio.\n2. Toca Widgets y busca Mi turno.\n3. Arrástralo a tu pantalla; lo puedes estirar.\n\nSi en un Samsung el widget se atrasa: Ajustes → Aplicaciones → Mi turno → Batería → Sin restricciones.", 14f, GRIS), lp(8))

        val restablecer = boton("Restablecer apariencia", false)
        restablecer.setOnClickListener {
            val viejo = aj
            aj = Ajustes().apply {
                fondoVista = viejo.fondoVista
                encendido = viejo.encendido
                auto = viejo.auto
                url = viejo.url
                nombreHoja = viejo.nombreHoja
            }
            aj.guardar(this)
            MiTurnoWidget.actualizarTodo(this)
            recreate()
        }
        col.addView(restablecer, LinearLayout.LayoutParams(MATCH, dp(48)).apply { topMargin = dp(18) })
    }

    // ---------- Horario ----------

    /** Revisa un horario copiado (aunque traiga más texto) y, si está bien, reemplaza el anterior. */
    private fun usarCopiado(copiado: String) {
        var texto = Horario.extraer(copiado)
        var r = Horario.parse(texto)
        var ignoradas = 0
        if (r.errores.isNotEmpty()) {
            val malas = r.errores.toSet()
            texto = texto.split("\n").filterIndexed { i, _ -> (i + 1) !in malas }.joinToString("\n").trim()
            ignoradas = malas.size
            r = Horario.parse(texto)
        }
        if (r.semana.none { it.yo != null }) {
            aviso("Lo copiado no parece tu horario: falta tu línea (la que empieza con TU).", true)
            return
        }
        Datos.guardarTexto(this, texto, "manual")
        horarioCambio()
        aviso(if (ignoradas == 0) "Listo: horario reemplazado."
            else "Listo: horario reemplazado. Ignoré $ignoradas línea(s) que no eran del horario.", false)
    }

    private fun buscarHorario(mostrar: Boolean) {
        if (mostrar) aviso("Buscando horario nuevo…", false)
        val app = applicationContext
        Thread {
            val r = Internet.descargar(app)
            runOnUiThread {
                if (isFinishing || isDestroyed || !listo) return@runOnUiThread
                try {
                    if (r.cambio) horarioCambio()
                    if (mostrar || r.cambio) aviso(r.mensaje, r.error)
                    pintarEstado()
                } catch (e: Throwable) {
                    pantallaError(e)
                }
            }
        }.start()
    }

    private fun horarioCambio() {
        campo.setText(Datos.texto(this))
        muestra()
        pintarCompaneros()
        pintarEstado()
        MiTurnoWidget.actualizarTodo(this)
    }

    private fun aviso(s: String, error: Boolean) {
        mensaje.setTextColor(if (error) ROJO else VERDE)
        mensaje.text = s
    }

    private fun pintarEstado() {
        val cuando = Datos.numero(this, "actualizado")
        val cuandoTxt = if (cuando > 0L) " " + hace(cuando) else ""
        estadoHorario.text = when {
            Datos.esEjemplo(this) -> "Ahorita tienes un horario de ejemplo."
            Datos.origen(this) == "internet" -> "Bajado de internet$cuandoTxt."
            else -> "Pegado a mano$cuandoTxt."
        }
        val rev = Datos.numero(this, "ultimaRevision")
        estadoInternet.text = if (rev == 0L) "Todavía no ha revisado." else "Última revisión " + hace(rev) + "."
    }

    private fun hace(t: Long): String {
        val min = (System.currentTimeMillis() - t) / 60000L
        return when {
            min < 1 -> "hace un momento"
            min < 60 -> "hace $min min"
            min < 1440 -> "hace ${min / 60} h"
            min < 2880 -> "ayer"
            else -> "hace ${min / 1440} días"
        }
    }

    // ---------- Insignias ----------

    private fun pintarInsignias() {
        listaInsignias.removeAllViews()
        if (per.insignias.isEmpty()) {
            listaInsignias.addView(txt("No tienes insignias. Agrega una abajo.", 13f, GRIS))
            return
        }
        per.insignias.forEachIndexed { i, ins ->
            val fila = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = conToque(fondo(SUAVE, 14f))
                setPadding(dp(12), dp(6), dp(4), dp(6))
                isClickable = true
                setOnClickListener { editarInsignia(i) }
            }
            fila.addView(txt(ins.emoji, 24f).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(40), WRAP))
            fila.addView(txt(ins.descripcion(aj.h24), 14f), LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(8) })
            fila.addView(mini("↑", GRIS) { mover(i, -1) })
            fila.addView(mini("↓", GRIS) { mover(i, 1) })
            listaInsignias.addView(fila, lp(if (i == 0) 0 else 8))
        }
    }

    private fun mover(i: Int, paso: Int) {
        val j = i + paso
        if (j < 0 || j >= per.insignias.size) return
        Collections.swap(per.insignias, i, j)
        guardarPersonal()
        pintarInsignias()
    }

    private fun guardarPersonal() {
        per.guardar(this)
        muestra()
        MiTurnoWidget.actualizarTodo(this)
    }

    private fun editarInsignia(indice: Int?) {
        val ins = if (indice == null) Insignia() else per.insignias[indice].copia()
        val nombres = Horario.nombres(Datos.semana(this)).toMutableList()
        if (ins.persona.isNotBlank() && nombres.none { Personal.clave(it) == Personal.clave(ins.persona) }) {
            nombres.add(0, ins.persona)
        }

        val cajaD = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        // Emoji
        cajaD.addView(txt("Emoji", 14f, TINTA, true))
        val rejilla = GridLayout(this).apply { columnCount = 6 }
        val celdas = mutableListOf<TextView>()
        val propio = caja("").apply {
            hint = "O escribe otro emoji"
            filters = arrayOf<InputFilter>(InputFilter.LengthFilter(16))
        }
        fun marcar(e: String) {
            ins.emoji = e
            for (cel in celdas) {
                cel.background = if (cel.text.toString() == e) fondo(Color.rgb(226, 236, 255), 12f, ACENTO, 2f) else null
            }
        }
        for (e in Personal.EMOJIS) {
            val cel = TextView(this).apply {
                text = e
                textSize = 22f
                gravity = Gravity.CENTER
                isClickable = true
            }
            cel.setOnClickListener {
                propio.setText("")
                marcar(e)
            }
            celdas.add(cel)
            rejilla.addView(cel, GridLayout.LayoutParams().apply {
                width = dp(40)
                height = dp(40)
                setMargins(dp(1), dp(1), dp(1), dp(1))
            })
        }
        cajaD.addView(rejilla, lp(6))
        if (ins.emoji !in Personal.EMOJIS) propio.setText(ins.emoji)
        cajaD.addView(propio, lp(6))
        marcar(ins.emoji)
        propio.addTextChangedListener(observador { s -> if (s.isNotBlank()) marcar(s.trim()) })

        // Regla
        cajaD.addView(txt("Sale cuando…", 14f, TINTA, true), lp(16))
        val grupo = RadioGroup(this).apply { orientation = LinearLayout.VERTICAL }
        val ids = IntArray(Insignia.TIPOS.size)
        Insignia.TIPOS.forEachIndexed { k, nombre ->
            val rb = RadioButton(this).apply {
                id = View.generateViewId()
                text = nombre
                textSize = 15f
                setTextColor(TINTA)
                buttonTintList = ColorStateList.valueOf(ACENTO)
            }
            ids[k] = rb.id
            grupo.addView(rb)
        }
        cajaD.addView(grupo, lp(4))
        val param = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        cajaD.addView(param, lp(6))

        fun pintarParam() {
            param.removeAllViews()
            when (ins.tipo) {
                Insignia.CON -> {
                    if (nombres.isEmpty()) {
                        val et = caja(ins.persona).apply { hint = "Nombre como sale en el horario" }
                        et.addTextChangedListener(observador { ins.persona = it.trim() })
                        param.addView(et, lp(4))
                    } else {
                        val sp = Spinner(this)
                        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, nombres)
                        val pos = nombres.indexOfFirst { Personal.clave(it) == Personal.clave(ins.persona) }
                        if (pos >= 0) sp.setSelection(pos) else ins.persona = nombres[0]
                        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                                ins.persona = nombres[position]
                            }
                            override fun onNothingSelected(parent: AdapterView<*>?) {}
                        }
                        param.addView(sp, lp(4))
                    }
                }
                Insignia.DIA -> {
                    val fila = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                    for (k in Horario.ORDEN_CORTO) {
                        val b = TextView(this).apply {
                            text = Horario.LET[k]
                            textSize = 14f
                            gravity = Gravity.CENTER
                            isClickable = true
                        }
                        fun pinta() {
                            val on = ((ins.dias shr k) and 1) == 1
                            b.background = if (on) fondo(TINTA, 10f) else fondo(Color.rgb(238, 240, 243), 10f)
                            b.setTextColor(if (on) Color.WHITE else TINTA)
                        }
                        b.setOnClickListener {
                            ins.dias = ins.dias xor (1 shl k)
                            pinta()
                        }
                        pinta()
                        fila.addView(b, LinearLayout.LayoutParams(0, dp(40), 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
                    }
                    param.addView(fila, lp(4))
                }
                Insignia.LARGO -> param.addView(pasos(ins.numero, 2, 28, 1,
                    { "De " + Insignia.mediasHoras(it) + " o más" }) { ins.numero = it }, lp(4))
                Insignia.TEMPRANO -> param.addView(pasos(ins.numero, 5 * 60, 20 * 60, 30,
                    { "Antes de las " + Horario.fmt(it, aj.h24) }) { ins.numero = it }, lp(4))
                Insignia.POCOS -> param.addView(pasos(ins.numero, 0, 10, 1,
                    { if (it == 0) "Nadie más (solo yo)" else "$it o menos" }) { ins.numero = it }, lp(4))
                Insignia.MUCHOS -> param.addView(pasos(ins.numero, 1, 20, 1,
                    { "$it o más" }) { ins.numero = it }, lp(4))
                Insignia.CIERRO -> param.addView(txt("Sale cuando tu turno termina después del cierre.", 13f, GRIS), lp(4))
                Insignia.FAVORITO -> param.addView(txt("Marca a tus favoritos con ★ en la sección Compañeros.", 13f, GRIS), lp(4))
                Insignia.DESCANSO -> param.addView(txt("Sale los días que no trabajas.", 13f, GRIS), lp(4))
            }
        }

        grupo.check(ids[ins.tipo.coerceIn(0, ids.size - 1)])
        pintarParam()
        grupo.setOnCheckedChangeListener { _, idElegido ->
            val k = ids.indexOf(idElegido)
            if (k >= 0 && k != ins.tipo) {
                ins.tipo = k
                ins.numero = Insignia.defecto(k)
                pintarParam()
            }
        }

        val constructor = AlertDialog.Builder(this)
            .setTitle(if (indice == null) "Nueva insignia" else "Cambiar insignia")
            .setView(ScrollView(this).apply { addView(cajaD) })
            .setPositiveButton("Guardar", null)
            .setNegativeButton("Cancelar", null)
        if (indice != null) {
            constructor.setNeutralButton("Borrar") { _, _ ->
                per.insignias.removeAt(indice)
                guardarPersonal()
                pintarInsignias()
            }
        }
        val dlg = constructor.create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val falta = when {
                    ins.emoji.isBlank() -> "Escoge un emoji."
                    ins.tipo == Insignia.CON && ins.persona.isBlank() -> "Escoge con quién."
                    ins.tipo == Insignia.DIA && ins.dias == 0 -> "Escoge al menos un día."
                    else -> null
                }
                if (falta != null) {
                    Toast.makeText(this, falta, Toast.LENGTH_SHORT).show()
                } else {
                    if (indice == null) per.insignias.add(ins) else per.insignias[indice] = ins
                    guardarPersonal()
                    pintarInsignias()
                    dlg.dismiss()
                }
            }
        }
        dlg.show()
    }

    /** Botones de menos y más con el valor en medio. */
    private fun pasos(valor: Int, minimo: Int, maximo: Int, paso: Int, etiqueta: (Int) -> String, al: (Int) -> Unit): LinearLayout {
        var v = valor.coerceIn(minimo, maximo)
        al(v)
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val texto = txt(etiqueta(v), 16f, TINTA, true).apply { gravity = Gravity.CENTER }
        val menos = boton("−", false)
        val mas = boton("+", false)
        menos.setOnClickListener {
            v = (v - paso).coerceAtLeast(minimo)
            texto.text = etiqueta(v)
            al(v)
        }
        mas.setOnClickListener {
            v = (v + paso).coerceAtMost(maximo)
            texto.text = etiqueta(v)
            al(v)
        }
        fila.addView(menos, LinearLayout.LayoutParams(dp(52), dp(44)))
        fila.addView(texto, LinearLayout.LayoutParams(0, WRAP, 1f))
        fila.addView(mas, LinearLayout.LayoutParams(dp(52), dp(44)))
        return fila
    }

    // ---------- Compañeros ----------

    private fun pintarCompaneros() {
        listaCompaneros.removeAllViews()
        val nombres = Horario.nombres(Datos.semana(this))
        if (nombres.isEmpty()) {
            listaCompaneros.addView(txt("Cuando tengas tu horario, aquí salen tus compañeros.", 13f, GRIS))
            return
        }
        for (n in nombres) {
            val fila = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(48)
            }
            val circulo = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(per.color(n))
                    setStroke(dp(1), Color.rgb(214, 217, 222))
                }
                isClickable = true
                contentDescription = "Color de $n"
                setOnClickListener { elegirColor(n) }
            }
            fila.addView(circulo, LinearLayout.LayoutParams(dp(30), dp(30)).apply { rightMargin = dp(12) })
            val oculto = per.estaOculto(n)
            val fav = per.esFavorito(n)
            fila.addView(txt(n, 15f, if (oculto) GRIS else TINTA, fav), LinearLayout.LayoutParams(0, WRAP, 1f))
            fila.addView(mini(if (fav) "★" else "☆", if (fav) AMBAR else GRIS) {
                per.alternarFavorito(n)
                guardarPersonal()
                pintarCompaneros()
            })
            fila.addView(mini(if (oculto) "🚫" else "👁️", GRIS) {
                per.alternarOculto(n)
                guardarPersonal()
                pintarCompaneros()
            })
            listaCompaneros.addView(fila, lp(2))
        }
    }

    private fun elegirColor(n: String) {
        val rejilla = GridLayout(this).apply {
            columnCount = 4
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        var dlg: AlertDialog? = null
        for (c in Personal.COLORES) {
            val v = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(c)
                    setStroke(dp(if (per.colorElegido(n) == c) 3 else 1), if (per.colorElegido(n) == c) TINTA else Color.rgb(214, 217, 222))
                }
                isClickable = true
                setOnClickListener {
                    per.colores[Personal.clave(n)] = c
                    guardarPersonal()
                    pintarCompaneros()
                    dlg?.dismiss()
                }
            }
            rejilla.addView(v, GridLayout.LayoutParams().apply {
                width = dp(44)
                height = dp(44)
                setMargins(dp(8), dp(8), dp(8), dp(8))
            })
        }
        dlg = AlertDialog.Builder(this)
            .setTitle("Color de $n")
            .setView(rejilla)
            .setNeutralButton("Automático") { _, _ ->
                per.colores.remove(Personal.clave(n))
                guardarPersonal()
                pintarCompaneros()
            }
            .setNegativeButton("Cancelar", null)
            .create()
        dlg?.show()
    }

    // ---------- Foto ----------

    private fun pedirFoto() {
        val i = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        try {
            startActivityForResult(Intent.createChooser(i, "Escoge tu foto"), PEDIR_FOTO)
        } catch (e: Exception) {
            Toast.makeText(this, "No encontré una galería.", Toast.LENGTH_SHORT).show()
        }
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PEDIR_FOTO || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        Toast.makeText(this, "Guardando la foto…", Toast.LENGTH_SHORT).show()
        val app = applicationContext
        Thread {
            val ok = Foto.guardarDesde(app, uri)
            runOnUiThread {
                if (isFinishing || isDestroyed || !listo) return@runOnUiThread
                if (ok) {
                    cambio()
                    Toast.makeText(this, "Foto lista", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "No pude abrir esa foto. Prueba con otra.", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun foto(maxLado: Int): Bitmap? {
        val f = Foto.archivo(this)
        val marca = if (f.exists()) f.lastModified() else 0L
        if (marca != fotoMarca) {
            fotoCache = if (marca == 0L) null else Foto.cargar(this, maxLado)
            fotoMarca = marca
        }
        return fotoCache
    }

    // ---------- Vista previa ----------

    private fun horasMedias(v: Int): String = if (v % 2 == 0) "${v / 2} h" else "${v / 2}.5 h"

    /** Guarda, redibuja la vista previa y (si se pide) el widget. */
    private fun cambio(widget: Boolean = true) {
        aj.guardar(this)
        muestra()
        if (widget) MiTurnoWidget.actualizarTodo(this)
    }

    private fun muestra() {
        marcoVista.background = fondo(aj.fondoVista, 22f)
        marcoApagado.background = fondo(aj.fondoVista, 18f)
        val dm = resources.displayMetrics
        val w = dm.widthPixels - dp(56)
        val h = (w * 0.82f).toInt()
        val f = foto(max(w, h))
        if (aj.encendido) {
            val oscuro = if (aj.letras == 0) Color.luminance(aj.fondoVista) > 0.5f else aj.letrasOscuras(this)
            vista.setImageBitmap(
                Dibujo(dm.density, aj, oscuro, per).dibujar(Datos.semana(this), w, h, Calendar.getInstance(), Datos.esEjemplo(this))
            )
        } else {
            vista.setImageBitmap(Apagado.dibujar(w, h, dm.density, f, aj.fotoAlfa))
        }
        val w2 = w - dp(36)
        vistaApagado.setImageBitmap(Apagado.dibujar(w2, (w2 * 0.82f).toInt(), dm.density, f, aj.fotoAlfa))
        botonFoto.text = if (Foto.hay(this)) "Cambiar foto" else "Elegir foto"
    }

    // ---------- Piezas de la pantalla ----------

    private fun tarjeta(titulo: String, sub: String? = null): LinearLayout {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = fondo(Color.WHITE, 22f)
            setPadding(dp(18), dp(16), dp(18), dp(18))
        }
        t.addView(txt(titulo, 19f, bold = true))
        if (sub != null) t.addView(txt(sub, 13f, GRIS), lp(4))
        col.addView(t, lp(16))
        return t
    }

    private fun etiqueta(padre: LinearLayout, s: String) {
        padre.addView(txt(s, 14f, Color.rgb(58, 61, 68), true), lp(16))
    }

    private fun boton(s: String, primario: Boolean) = TextView(this).apply {
        text = s
        textSize = 15f
        gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setTextColor(if (primario) Color.WHITE else TINTA)
        background = conToque(if (primario) fondo(TINTA, 14f) else fondo(Color.rgb(238, 240, 243), 14f))
        isClickable = true
        isFocusable = true
    }

    private fun mini(s: String, color: Int, al: () -> Unit) = TextView(this).apply {
        text = s
        textSize = 18f
        gravity = Gravity.CENTER
        setTextColor(color)
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        background = conToque(fondo(Color.TRANSPARENT, 12f))
        isClickable = true
        setOnClickListener { al() }
    }

    private fun segmentado(opciones: List<String>, sel: Int, al: (Int) -> Unit): LinearLayout {
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = fondo(Color.rgb(238, 240, 243), 14f)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        val items = mutableListOf<TextView>()
        fun pinta(i: Int) {
            items.forEachIndexed { k, v ->
                val activo = k == i
                v.background = if (activo) fondo(Color.WHITE, 11f, LINEA) else null
                v.setTextColor(if (activo) TINTA else GRIS)
                v.typeface = Typeface.create("sans-serif-medium", if (activo) Typeface.BOLD else Typeface.NORMAL)
            }
        }
        opciones.forEachIndexed { i, s ->
            val v = TextView(this).apply {
                text = s
                textSize = 14f
                gravity = Gravity.CENTER
                isClickable = true
                setOnClickListener { pinta(i); al(i) }
            }
            items.add(v)
            fila.addView(v, LinearLayout.LayoutParams(0, dp(40), 1f))
        }
        pinta(sel)
        return fila
    }

    private fun muestras(colores: List<Int>, sel: Int, tam: Int = 34, al: (Int) -> Unit): HorizontalScrollView {
        val fila = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val vistas = mutableListOf<View>()
        fun pinta(elegido: Int) {
            vistas.forEachIndexed { k, v ->
                val c = colores[k]
                val activo = c == elegido
                v.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(c)
                    if (activo) setStroke(dp(3), if (Color.luminance(c) > 0.85f) ACENTO else TINTA)
                    else setStroke(dp(1), Color.rgb(214, 217, 222))
                }
                v.scaleX = if (activo) 1.08f else 1f
                v.scaleY = if (activo) 1.08f else 1f
            }
        }
        colores.forEachIndexed { k, c ->
            val v = View(this).apply {
                isClickable = true
                contentDescription = "Color " + (k + 1)
                setOnClickListener { pinta(c); al(c) }
            }
            vistas.add(v)
            fila.addView(v, LinearLayout.LayoutParams(dp(tam), dp(tam)).apply { rightMargin = dp(12) })
        }
        pinta(sel)
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(dp(2), dp(4), dp(2), dp(4))
            clipToPadding = false
            addView(fila)
        }
    }

    private fun deslizador(min: Int, max: Int, valor: Int, etiqueta: (Int) -> String, al: (Int) -> Unit): LinearLayout {
        val fila = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val valorTxt = txt(etiqueta(valor), 14f, GRIS).apply { gravity = Gravity.END }
        val barra = SeekBar(this).apply {
            this.min = min
            this.max = max
            progress = valor.coerceIn(min, max)
            progressTintList = ColorStateList.valueOf(TINTA)
            thumbTintList = ColorStateList.valueOf(TINTA)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, delUsuario: Boolean) {
                    if (!delUsuario) return
                    al(p)
                    valorTxt.text = etiqueta(p)
                    aj.guardar(this@MainActivity)
                    muestra()
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) { cambio() }
            })
        }
        fila.addView(barra, LinearLayout.LayoutParams(0, dp(44), 1f))
        fila.addView(valorTxt, LinearLayout.LayoutParams(dp(72), WRAP))
        return fila
    }

    @Suppress("UseSwitchCompatOrMaterialCode")
    private fun interruptor(s: String, valor: Boolean, al: (Boolean) -> Unit) = Switch(this).apply {
        text = s
        textSize = 15f
        setTextColor(TINTA)
        isChecked = valor
        minHeight = dp(44)
        thumbTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Color.WHITE, Color.rgb(250, 250, 250))
        )
        trackTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(ACENTO, Color.rgb(200, 204, 210))
        )
        setOnCheckedChangeListener { _, v -> al(v) }
    }

    companion object {
        private const val PEDIR_FOTO = 7
    }
}
