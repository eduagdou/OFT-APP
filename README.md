# OftApp - Entrega EFT DSY1105

## Integrantes
Agregar nombres, secciones y correos institucionales del equipo.

## Problema
OftApp facilita el registro, consulta y trazabilidad de exámenes oftalmológicos para pacientes, médicos, tecnólogos y personal administrativo.

## Arquitectura
- Android nativo con Kotlin y Jetpack Compose.
- MVVM: UI → ViewModel → Repository → Room/Retrofit.
- PostgreSQL mediante InsForge.
- Backend Spring Boot como proxy opcional seguro.
- Room como persistencia offline.
- DataStore para preferencias de accesibilidad.

## Roles
- PACIENTE: consulta sus datos y exámenes.
- MEDICO_OFTALMOLOGO: crea exámenes y atenciones.
- TECNOLOGO_MEDICO: crea exámenes y atenciones.
- PERSONAL_ADMINISTRATIVO: gestiona atenciones.
- ADMINISTRADOR: administración general.

## Recursos nativos
- Permiso POST_NOTIFICATIONS y canal Android.
- PendingIntent hacia detalle de examen.
- PDF nativo con PdfRenderer.
- TextToSpeech.
- Cámara/galería para foto de perfil e imágenes clínicas.

## Accesibilidad
- Alto contraste.
- Modo oscuro/claro.
- Escala táctil.
- Escala independiente de fuente de 0.85 a 1.35.
- Semánticas TalkBack y TextToSpeech.

## APIs
- InsForge: https://iyek7p9n.us-east.insforge.app/
- HAPI FHIR: https://hapi.fhir.org/baseR4/
- Endpoints Spring: /api/pacientes, /api/usuarios, /api/examenes, /api/atenciones, /api/documentos.
- Swagger: http://localhost:8080/swagger-ui/index.html
- Proxy CRUD InsForge: /api/pacientes, /api/usuarios, /api/examenes, /api/atenciones, /api/documentos

## Configuración Android
Copiar las propiedades locales necesarias en OFTAPP/local.properties:

```properties
sdk.dir=<SDK local>
insforgeAnonKey=<clave pública anon>
```

No incluyas claves ik_ ni service-role en el APK.

## Ejecutar Android
1. Abrir la carpeta OFTAPP en Android Studio.
2. Seleccionar JDK 17 o 21.
3. Sincronizar Gradle.
4. Ejecutar en emulador o teléfono físico.

## Ejecutar backend
```powershell
cd backend
run-backend.cmd
```

Configurar backend/application-local.properties a partir del archivo .example sin subir claves reales.

## Pruebas
```powershell
cd OFTAPP
.\gradlew.bat testDebugUnitTest
.\gradlew.bat connectedAndroidTest
```

## APK release
Crear OFTAPP/keystore.properties desde keystore.properties.example y ejecutar:

```powershell
.\gradlew.bat assembleRelease
```

El APK queda en app/build/outputs/apk/release/.
