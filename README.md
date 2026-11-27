# Proyecto ACIS

> **Avance EFT del 25/11/2026:** la versión local 1.1.0 no es todavía la entrega final EFT. Las cuentas, cuatro roles, catálogo, OT, visitas, informes, fotografías y revisión se conectan con Spring Boot. Continúan pendientes la sincronización sin conexión y la cobertura medida del 80 %. Ver [Plan EFT](docs/plan-eft.md) y [Etapa 4 remota](docs/etapa-4-remota.md). El paquete firmado anterior se conserva como referencia.

Aplicación Android en Kotlin para gestionar órdenes de servicio técnico. Entrega académica de DSY1105, versión **1.1.0** (versionCode 2).

## Equipo

- Matías Guerra y Brian Bravo.
- Docente: Alejandro Sepúlveda.

## Funciones

El recorrido de visitas está disponible en demostración local y mediante cuentas remotas. El acceso con cuentas conecta registro, sesión, perfil, usuarios, clientes, locales, equipos, planificación de OT, visitas, informes, fotografías y revisión. Técnico y cliente consultan solo sus órdenes remotas. Las acciones remotas requieren conexión para confirmarse en el servidor.

- **Planificador:** administrar clientes, locales y equipos; crear, editar, eliminar y asignar OT; consultar clima para equipos exteriores y reportes SLA.
- **Técnico:** consultar sus asignaciones, aceptar, rechazar o postergar; iniciar una visita con ubicación opcional, guardar borrador, agregar materiales y fotos de cámara o galería y enviar el informe.
- **Cliente:** revisar informes, dejar observaciones y aprobar el trabajo. El técnico puede responder una observación antes de una nueva revisión.
- Historial por OT, evidencias Antes/Después/Otra y registros ordenados por actividad reciente.
- Persistencia local con Room 9 y opción de recordar el perfil con DataStore.
- Sincronización **simulada** con estados de error y reintento. No comparte registros entre dispositivos.

Los tres perfiles y las dos identidades técnicas son de demostración. No hay autenticación real ni aislamiento por cuentas de clientes. La API externa real es Open-Meteo; Google Maps se abre mediante un intent.

## Ejecutar en Android Studio

1. Clonar el repositorio y abrir la carpeta del proyecto.
2. Sincronizar Gradle usando el wrapper incluido y Android SDK 37. Configurar un JDK compatible con el plugin del proyecto; las comprobaciones registradas usaron JDK 25.
3. Conectar un teléfono o iniciar un emulador con Android 7.0 (API 24) o superior.
4. Ejecutar el módulo `app`.

Para probar el flujo, crear una OT como Planificador, asignarla, cambiar a Técnico y seleccionar la identidad asignada. Aceptar e iniciar la visita, completar el informe y cambiar a Cliente para observar o aprobar.

Una instalación nueva comienza vacía. Planificador > Mi perfil permite cargar órdenes de demostración cuando no hay órdenes guardadas. Las fotos deben agregarse en las visitas. Los registros y fotos de otro teléfono no se incluyen en la APK.

## Arquitectura

La app usa MVVM con dependencias explícitas: `data/di/AppContainer.kt` crea los repositorios y `ui/viewmodel/AcisViewModelFactory.kt` inyecta cada uno en el ViewModel correspondiente. Los ViewModels están organizados por función. La sesión remota se cifra con Android Keystore, las copias de respaldo están desactivadas y los servicios validan permisos por rol. Detalles en [arquitectura](docs/arquitectura.md).

- `ui/screens`: pantallas por función; `ui/navigation`: rutas.
- `ui/viewmodel` y `ui/state`: acciones, formularios y estado observable.
- `ui/components` y `ui/theme`: elementos compartidos y estilo.
- `domain/model`, `domain/validation`, `domain/rules` y `domain/service`: modelos, validación y cálculos.
- `data/local`: Room y migraciones; `data/preferences`: ajustes; `data/remote`: clima; `data/repository`: operaciones; `data/sync`: simulación.
- `device`: ubicación y apertura de Maps; `session`: perfil de demostración.

Las escrituras de Room se realizan en segundo plano y guardan orden, evento y revisión en transacción. La migración conserva las bases anteriores y sus referencias de fotos. Ver [arquitectura](docs/arquitectura.md).

## Comprobaciones

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease lintRelease
```

La entrega local 1.1.0 quedó con 98 pruebas JVM aprobadas. La verificación del 26/11/2026 aprueba **152 pruebas JVM y 98 pruebas del backend**, además de las cinco pruebas de interfaz de gestión remota, incluidos los selectores nativos de fecha/hora, visita con foto y revisión del cliente. Compilan debug, release y las pruebas Android. En etapa 3 pasaron además ocho pruebas de interfaz y una prueba Android contra los servicios reales; estas últimas no se repitieron completas en esta continuación. Alcance y resultados en [etapa 4 remota](docs/etapa-4-remota.md); las comprobaciones pendientes del recorrido local siguen en [pruebas de recorridos](docs/pruebas-recorridos.md).

La etapa de cobertura del mismo día amplía la suite a **170 pruebas JVM aprobadas** y mide **83,80 % de líneas en domain, ViewModels y repositorios**. `:app:verificarCoberturaLogica`, también enlazada a `check`, exige el 80 % global en ese alcance. No se afirma ese porcentaje para toda la app ni para cada clase. Informes, comandos, métricas de ramas y límites en [cobertura de lógica](docs/cobertura-logica.md).

El ciclo completo de servidor se validó además con **PostgreSQL 17.12: 103 comprobaciones y 63 peticiones HTTP**. Asignación, visita, fotos, informe, observación, respuesta y cierre se conservaron al reiniciar los servicios; las bases temporales se retiraron al finalizar. Evidencia y procedimiento en [validación PostgreSQL](docs/validacion-postgresql.md). No se presenta esta ejecución desde el computador como una prueba Android entre dispositivos.

La [APK firmada 1.1.0](apk/ACIS-1.1.0-release.apk) fue creada por el equipo y su firma se verificó el 18/11/2026. El equipo confirmó instalación y apertura en emulador. Los archivos de la APK coinciden con la compilación release comprobada, salvo metadatos de firma. Ver [entrega](docs/entrega.md).

## Documentación y entrega

- [Especificación de requisitos Word](docs/ERS_ACIS.docx).
- [Guía de entrega Word](docs/Guia_entrega_ACIS.docx).
- [Cobertura del encargo y pendientes](docs/plan-parcial-2.md).
- [Historial y ramas](docs/etapas-mejoras.md), [notas de avances anteriores](docs/historial-desarrollo.md).
- [Compilación, firma y contenido del paquete](docs/entrega.md).

El paquete local se prepara en `entregas/ACIS-1.1.0`, excluido de Git junto con `app/release`. El código fuente para AVA se genera desde los archivos del proyecto, sin claves, cachés, configuración personal ni binarios de compilación.

## Colaboración y entrega académica

Repositorio: https://github.com/PelaoKratos/Proyecto-ACIS

El encargo exige planificación compartida y evidencia de participación real. El equipo confirmó el 18/11/2026 que todavía no tiene tablero compartido y que el docente no ha informado número de equipo ni fecha límite. El estado de envío a AVA no está confirmado. La [lista de tareas de cierre](docs/planificacion-cierre.md) es una preparación local y no reemplaza un tablero con participación real. No se inventan registros de colaboración ni se modifican autores de commits. Antes de enviar, el código publicado y el ZIP de fuente deben coincidir. El encargo establece que el repositorio no debe cambiar entre la entrega y la evaluación.

## Ampliación posterior

La base local 1.1.0 se conserva en main y feature/mejoras-acis. La adecuación a la EFT se trabaja en backend-sincronizacion: la pauta requiere microservicios Spring Boot, cuentas reales, cuatro roles y cobertura medida. Los servicios de desarrollo permiten compartir OT, informes y fotos mediante la API; el despliegue de producción sigue pendiente.

## Base del backend EFT

En backend-sincronizacion se incorporan dos aplicaciones Spring Boot en Java 17: usuarios-service y operaciones-service. Tienen puertos y bases PostgreSQL separados, migraciones Flyway, estado HTTP y formato de errores. Usuarios implementa cuentas, cuatro roles y un directorio de referencias activas para asociación y asignación. Operaciones verifica las sesiones, gestiona el catálogo y las OT y filtra el acceso por cuenta. Android conecta ambos servicios con Retrofit y conserva la demostración separada.

La etapa 1 pasó 20 pruebas del backend; cuentas amplió la suite a 50, clientes a 69 y el cierre de catálogo/OT a 92. La suite actual del backend pasa 98 pruebas. Las etapas anteriores comprobaron PostgreSQL y SMTP local, persistencia al reiniciar, permisos, revocación e indisponibilidad de usuarios. Android conecta catálogo, planificación, visitas, informes, fotografías y revisión. Las verificaciones específicas y sus límites se documentan por etapa.

Ver [ejecución del backend](backend/README.md), [contrato de la API](backend/contrato-api.md), [cuentas en Android](docs/cuentas-android.md), [etapa 3 remota](docs/etapa-3-remota.md) y [etapa 4 remota](docs/etapa-4-remota.md).
