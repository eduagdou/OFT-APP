package com.example.oftapp.util

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object FechaNacimientoUtils {
    private val dateFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }

    fun esFechaValida(fecha: String, referencia: Calendar = Calendar.getInstance()): Boolean {
        val nacimiento = parsear(fecha) ?: return false
        val hoy = (referencia.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return !nacimiento.after(hoy)
    }

    fun edadEnAnios(fecha: String?, referencia: Calendar = Calendar.getInstance()): Int? {
        val fechaCompleta = fecha ?: return null
        val nacimiento = parsear(fechaCompleta) ?: return null
        if (!esFechaValida(fechaCompleta, referencia)) return null
        val hoy = referencia
        var edad = hoy.get(Calendar.YEAR) - nacimiento.get(Calendar.YEAR)
        val aniversarioAunNoCumplido =
            hoy.get(Calendar.MONTH) < nacimiento.get(Calendar.MONTH) ||
                (hoy.get(Calendar.MONTH) == nacimiento.get(Calendar.MONTH) &&
                    hoy.get(Calendar.DAY_OF_MONTH) < nacimiento.get(Calendar.DAY_OF_MONTH))
        if (aniversarioAunNoCumplido) {
            edad--
        }
        return edad.coerceAtLeast(0)
    }

    fun desdeComponentes(year: Int, month: Int, day: Int): String =
        String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, day)

    fun aFormatoVisible(fecha: String?): String {
        val parsed = fecha?.let(::parsear) ?: return "Sin registrar"
        return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(parsed.time)
    }

    fun parsear(fecha: String): Calendar? {
        val position = ParsePosition(0)
        val parsed = dateFormat.parse(fecha, position) ?: return null
        if (position.index != fecha.length) return null
        return Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
}
