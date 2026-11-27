# Cobertura de lógica Android

Verificación del 26/11/2026: **83,80 % de líneas**, con **170 pruebas JVM aprobadas**, sin fallos, errores ni omisiones. `verificarCoberturaLogica` y `:app:check` (incluido lint) terminaron correctamente. También compilaron debug y el APK de pruebas Android.

## Alcance y métricas

El informe incluye todos los archivos compilados de `domain/**`, `ui/viewmodel/**` y `data/repository/**`, con sus subpaquetes locales y remotos. También incluye clases sin pruebas, como `ClimaViewModel`. No se excluyen clases de estos paquetes para elevar el resultado. La lista de clases completa se puede consultar en el HTML y el XML.

| Grupo | Líneas cubiertas | Líneas sin cubrir | Cobertura de líneas |
| --- | ---: | ---: | ---: |
| Domain: modelos, validaciones, reglas y servicios | 504 | 31 | 94,21 % |
| Repositorios locales y remotos | 469 | 75 | 86,21 % |
| ViewModels locales y remotos | 636 | 205 | 75,62 % |
| **Total de lógica medida** | **1609** | **311** | **83,80 %** |

El umbral es global para estos tres grupos; no se afirma que cada clase o grupo alcance el 80 %. La cobertura de ramas es **63,02 %** (973 cubiertas de 1544), y no tiene un umbral configurado. El porcentaje de líneas no equivale a demostrar todas las combinaciones de estados o errores.

Estos resultados no son cobertura de toda la aplicación ni del backend. Las pantallas Compose, puentes nativos, estado de UI, red/DTO, persistencia local y sincronización fuera de los tres paquetes indicados no forman parte de este denominador. Hay pruebas de varias de esas capas, pero su cobertura no se presenta como medida aquí. El backend conserva sus pruebas propias y no se ha agregado JaCoCo Maven en esta etapa.

Las cifras se toman de los contadores globales y por paquete del XML de JaCoCo. No se suman las líneas por clase del CSV para calcular el total: Kotlin puede compartir una línea de fuente entre una clase y sus continuaciones de coroutine.

## Ejecución e informes

Desde la raíz del proyecto, con el JDK 25 y Android SDK configurados:

```powershell
.\gradlew.bat :app:coberturaLogica
.\gradlew.bat :app:verificarCoberturaLogica
```

La primera tarea ejecuta `testDebugUnitTest` y genera HTML, XML y CSV en `app/build/reports/jacoco/coberturaLogica/`. La segunda usa el mismo alcance y falla si la proporción de líneas cubiertas es inferior a `0.80`. La tarea Android `check` depende de esta verificación. `assembleDebug` por sí sola no exige cobertura.

- HTML: `app/build/reports/jacoco/coberturaLogica/html/index.html`.
- XML: `app/build/reports/jacoco/coberturaLogica/coberturaLogica.xml`.
- CSV: `app/build/reports/jacoco/coberturaLogica/coberturaLogica.csv`.
- Resultados de pruebas: `app/build/reports/tests/testDebugUnitTest/index.html`.

Los informes se regeneran y no se versionan porque pertenecen a `build/`. Este documento registra la comprobación realizada; después de modificar código o pruebas se debe regenerar el informe. Se usa JaCoCo 0.8.14 con soporte de Java 25, sin dependencias nuevas en producción. La instrumentación incluye clases de ACIS cargadas por Robolectric. Las rutas de clases corresponden al compilador Kotlin integrado de AGP 9.4.1; si cambia esa estructura al actualizar AGP, deben revisarse. La tarea de informe comprueba que encuentre clases antes de analizarlas.

Referencias: [plugin JaCoCo de Gradle](https://docs.gradle.org/current/userguide/jacoco_plugin.html) y [JaCoCo 0.8.14](https://github.com/jacoco/jacoco/releases/tag/v0.8.14).

## Comportamientos incorporados a la suite

`RemotosViewModelTest` verifica registro y recuperación, restricciones por rol, edición de perfil, cierre aunque el servidor falle, permisos, revocación de sesión, cambio de servidor, conflictos de versión, validación de formularios, catálogo remoto, asignación/vinculación, visitas e informes, observación/aprobación, respuesta del técnico, fotografías, archivos temporales, cancelación y reintento. Las respuestas HTTP están controladas con MockWebServer; no requieren servicios reales ni cuentas personales.

`CatastroViewModelTest` comprueba creación y edición del catálogo local con persistencia, validaciones, coordenadas opcionales, referencias inexistentes y permisos de rol.

La prueba de cambio de servidor detectó un defecto: `CuentasRepository` retiraba los tokens, pero `CuentasViewModel` conservaba la identidad y los formularios anteriores. Ahora cambiar de servidor limpia la cuenta, los usuarios y los ViewModels de operaciones y vuelve al login. Guardar la misma dirección conserva la sesión; una dirección inválida no modifica la cuenta.

## Pendientes

El control global del 80 % queda cumplido para el alcance descrito. Continúan pendientes la comprobación de V4 y del ciclo completo con servicios/PostgreSQL reales, el recorrido entre dispositivos, la cola sin conexión, HTTPS de despliegue y la entrega EFT firmada. Las cinco pruebas de interfaz aprobadas en la continuación anterior no se repitieron en esta ejecución; los cambios de sesión se comprobaron en JVM con Robolectric.

Actualización posterior del 26/11/2026: V4 y el ciclo de servidor con PostgreSQL 17.12 quedaron comprobados en una ejecución separada, con 103 comprobaciones y 63 peticiones HTTP. Ver [validación PostgreSQL](validacion-postgresql.md). Esta ejecución no cambia las métricas de cobertura JVM anteriores ni comprueba Android entre dispositivos.
