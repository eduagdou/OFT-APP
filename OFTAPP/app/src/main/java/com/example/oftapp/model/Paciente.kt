package com.example.oftapp.model

data class Paciente(
    val id: Int,
    val nombre: String,
    val rutFicticio: String,
    val edad: Int,
    val telefonoFicticio: String,
    val antecedentes: String,
    val correo: String? = null,
    val fechaNacimiento: String? = null
)
