package com.example.oftapp.util

object RutFormatter {

    /**
     * Limpia y aplica el formato oficial de RUT chileno: X.XXX.XXX-K o XX.XXX.XXX-K
     * Pone los puntos y guion automáticamente mientras el usuario escribe los dígitos.
     */
    fun formatear(input: String): String {
        val tieneK = input.trim().endsWith('K', ignoreCase = true)
        val digitos = input.filter(Char::isDigit).take(9)
        val limpio = digitos + if (tieneK && digitos.length < 9) "K" else ""
        if (limpio.isEmpty()) return ""

        val recortado = limpio.take(9)
        if (recortado.length == 1) return recortado

        val cuerpo = recortado.substring(0, recortado.length - 1)
        val dv = recortado.substring(recortado.length - 1)

        // Formatear cuerpo con puntos de mil
        val cuerpoFormateado = StringBuilder()
        val rev = cuerpo.reversed()
        for (i in rev.indices) {
            if (i > 0 && i % 3 == 0) {
                cuerpoFormateado.append('.')
            }
            cuerpoFormateado.append(rev[i])
        }

        val cuerpoFinal = cuerpoFormateado.reverse().toString()

        return "$cuerpoFinal-$dv"
    }

    /**
     * Valida sintácticamente que el RUT tenga formato con guión y dígito verificador.
     */
    fun esValidoSintacticamente(rut: String): Boolean {
        val regex = Regex(
            "^(?:[0-9]{1,3}|[0-9]{1,2}\\.[0-9]{3}|[0-9]\\.[0-9]{3}\\.[0-9]{3}|[0-9]{2}\\.[0-9]{3}\\.[0-9]{3})-[0-9K]$"
        )
        return regex.matches(rut.trim().uppercase())
    }
}
