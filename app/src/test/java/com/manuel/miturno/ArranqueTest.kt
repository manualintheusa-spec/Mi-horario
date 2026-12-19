package com.manuel.miturno

import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.RadioGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import java.util.Calendar

/** Abre la app en un Android simulado para que un error se vea aquí y no en el celular. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArranqueTest {

    private val app get() = RuntimeEnvironment.getApplication()

    private val viejo = listOf(
        "CIERRE 21:00",
        "L TU 17:00-22:00", "L Erika 17:00-22:00", "L Casey 11:00-20:00",
        "X TU 17:00-22:00", "X Katie 17:00-22:00",
        "D TU 11:00-22:00", "D Clint 12:00-22:00"
    ).joinToString("\n")

    private val corto = listOf(
        "# prueba",
        "CIERRE 21",
        "TU 17-22 17-22 17-22 17-22 - - 11-22",
        "Monica 8-18 8-18 8-18 8-18 - 8-18 -",
        "Emily R - 11-22 - 10-15 - 8-15 8-15",
        "Brianna 16:30-22 - 16:30-22 16:30-22 - 11-22 11-17"
    ).joinToString("\n")

    @Before
    fun limpiar() {
        Datos.prefs(app).edit().clear().commit()
        Errores.borrar(app)
    }

    private fun sinInternet() {
        Datos.prefs(app).edit().putBoolean("auto", false).commit()
    }

    private fun esperar() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun abrir(): MainActivity {
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        esperar()
        assertNull("La app enseñó un error: " + Errores.leer(app), Errores.leer(app))
        return act
    }

    @Test
    fun abreLaPrimeraVez() {
        sinInternet()
        abrir()
    }

    @Test
    fun abreConDatosDeLaVersionAnterior() {
        Datos.prefs(app).edit()
            .putString("texto", viejo).putInt("fuente", 1).putBoolean("oscuro", true).putInt("letras", 2)
            .commit()
        sinInternet()
        abrir()
    }

    @Test
    fun abreAunqueFuenteSeaTexto() {
        Datos.prefs(app).edit().putString("texto", corto).putString("fuente", "internet").commit()
        sinInternet()
        abrir()
        assertTrue(Datos.prefs(app).all["fuente"] !is String)
    }

    @Test
    fun abreConHorarioDeInternetYApagado() {
        Datos.guardarTexto(app, corto, "internet")
        Datos.prefs(app).edit().putBoolean("encendido", false).commit()
        sinInternet()
        abrir()
    }

    @Test
    fun dialogosDeInsigniasYColores() {
        Datos.guardarTexto(app, corto, "manual")
        sinInternet()
        val act = abrir()

        val editar = MainActivity::class.java.getDeclaredMethod("editarInsignia", Int::class.javaObjectType)
        editar.isAccessible = true
        editar.invoke(act, *arrayOf<Any?>(null))
        esperar()
        val dlg = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
        val grupo = buscar(dlg.window!!.decorView, RadioGroup::class.java)!!
        for (k in 0 until grupo.childCount) {
            (grupo.getChildAt(k) as RadioButton).performClick()
            esperar()
        }
        (grupo.getChildAt(0) as RadioButton).performClick()
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        esperar()

        val color = MainActivity::class.java.getDeclaredMethod("elegirColor", String::class.java)
        color.isAccessible = true
        color.invoke(act, "Monica")
        esperar()
        assertNull("Falló un diálogo: " + Errores.leer(app), Errores.leer(app))
    }

    @Test
    fun widgetSeDibujaEncendidoYApagado() {
        Datos.guardarTexto(app, corto, "internet")
        sinInternet()
        shadowOf(AppWidgetManager.getInstance(app)).createWidget(MiTurnoWidget::class.java, R.layout.widget)
        MiTurnoWidget.actualizarTodo(app)
        Datos.prefs(app).edit().putBoolean("encendido", false).commit()
        MiTurnoWidget.actualizarTodo(app)
        assertNull("El widget falló: " + Errores.leer(app), Errores.leer(app))
    }

    @Test
    fun dibujosEnTodasLasHoras() {
        val sem = Horario.parse(corto).semana
        val per = Personal(insignias = Personal.inicial())
        per.favoritos.add("brianna")
        per.insignias.add(Insignia("💀", Insignia.CON, persona = "Emily R"))
        for (dia in 1..7) {
            for (hora in listOf(6, 12, 15, 16, 18, 20, 21, 22, 23)) {
                val c = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 13 + dia, hora, 30) }
                val bmp = Dibujo(3f, Ajustes(), false, per).dibujar(sem, 1000, 800, c)
                assertEquals(1000, bmp.width)
            }
        }
        Apagado.dibujar(1000, 800, 3f, null, 92)
        Apagado.dibujar(1000, 800, 3f, Bitmap.createBitmap(500, 650, Bitmap.Config.ARGB_8888), 60)
        Apagado.dibujar(10, 10, 3f, null, 92)
    }

    @Test
    fun leeLosDosFormatos() {
        val r = Horario.parse(corto)
        assertTrue(r.errores.isEmpty())
        assertEquals(17 * 60, r.semana[1].yo!!.s)
        assertNull(r.semana[5].yo)
        assertEquals(2, r.semana[3].gente.size)
        assertEquals(21 * 60, r.semana[3].cierre)

        val v = Horario.parse(viejo)
        assertTrue(v.errores.isEmpty())
        assertEquals(22 * 60, v.semana[0].yo!!.e)

        val copiado = "Aquí está:\n```\n$corto\n```\n- No pude leer a Pat"
        assertEquals(corto.trim(), Horario.extraer(copiado))
    }

    private fun <T : View> buscar(v: View, tipo: Class<T>): T? {
        if (tipo.isInstance(v)) return tipo.cast(v)
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) {
                val hallado = buscar(v.getChildAt(i), tipo)
                if (hallado != null) return hallado
            }
        }
        return null
    }
}
