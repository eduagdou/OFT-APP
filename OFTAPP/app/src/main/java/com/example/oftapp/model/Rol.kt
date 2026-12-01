package com.example.oftapp.model

enum class Rol(
    val titulo: String,
    val descripcion: String
) {
    ADMINISTRADOR(
        titulo = "Administrador Global",
        descripcion = "Configura usuarios, roles, catálogos y consulta todos los registros de prueba."
    ),
    TECNOLOGO_MEDICO(
        titulo = "Tecnólogo Médico",
        descripcion = "Registra exámenes simulados, adjunta documentos y actualiza datos clínicos básicos."
    ),
    PERSONAL_ADMINISTRATIVO(
        titulo = "Personal Administrativo",
        descripcion = "Organiza antecedentes, gestiona el estado de entrega y registra atenciones."
    ),
    MEDICO_OFTALMOLOGO(
        titulo = "Médico Oftalmólogo",
        descripcion = "Revisa exámenes, consulta el historial clínico, crea consultas/citas médicas y registra observaciones de seguimiento."
    ),
    PACIENTE(
        titulo = "Paciente",
        descripcion = "Consulta sus resultados, su historial disponible en lenguaje claro y puede adjuntar documentos clínicos."
    );

    fun puedeCrearAtencion(): Boolean =
        this == ADMINISTRADOR || this == PERSONAL_ADMINISTRATIVO || this == MEDICO_OFTALMOLOGO

    fun puedeCrearExamen(): Boolean =
        this == ADMINISTRADOR || this == TECNOLOGO_MEDICO || this == MEDICO_OFTALMOLOGO

    fun puedeAdjuntarDocumentos(): Boolean = true

    fun puedeEditarObservacionMedica(): Boolean =
        this == ADMINISTRADOR || this == MEDICO_OFTALMOLOGO

    fun puedeActualizarEstadoEntrega(): Boolean =
        this == ADMINISTRADOR || this == PERSONAL_ADMINISTRATIVO || this == MEDICO_OFTALMOLOGO

    fun esSoloLectura(): Boolean =
        this == PACIENTE
}
