package com.example.oftapp.util

object RutFormatter {

    /**
     * Limpia y aplica el formato oficial de RUT chileno: X.XXX.XXX-K o XX.XXX.XXX-K
     * Pone los puntos y guion automáticamente mientras el usuario escribe los dígitos.
     */
    fun formatear(input: String): String {
        // Extraer solo dígitos y 'K' / 'k'
        val limpio = input.uppercase().replace(Regex("[^0-9K]"), "")
        if (limpio.isEmpty()) return ""

        // Máximo 9 caracteres (8 dígitos + 1 DV)
        val recortado = if (limpio.length > 9) limpio.substring(0, 9) else limpio

        if (recortado.length == 1) {
            return recortado
        }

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
        val regex = Regex("^[0-9]{1,3}(\\.[0-9]{3})*-[0-9Kk]$")
        return regex.matches(rut.trim())
    }
}
