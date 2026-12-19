package com.manuel.miturno

import android.app.Application
import android.content.Context
import android.util.Log
import java.io.File
import java.util.Date

/** Guarda el último error para poder copiarlo y mandárselo a Claude. */
object Errores {
    private fun archivo(ctx: Context) = File(ctx.filesDir, "ultimo_error.txt")

    fun guardar(ctx: Context, e: Throwable) {
        try {
            archivo(ctx).writeText(Date().toString() + "\n" + Log.getStackTraceString(e))
        } catch (x: Exception) {
            // Si ni eso se puede, no hay nada más que hacer
        }
    }

    fun leer(ctx: Context): String? = try {
        val f = archivo(ctx)
        if (f.exists()) f.readText() else null
    } catch (x: Exception) {
        null
    }

    fun borrar(ctx: Context) {
        archivo(ctx).delete()
    }
}

/** Si la app se cae por cualquier motivo, guarda el error antes de cerrarse. */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val previo = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { hilo, error ->
            Errores.guardar(this, error)
            previo?.uncaughtException(hilo, error)
        }
    }
}
