# Etapa 4: visita, fotografías y revisión remota

El recorrido usa la identidad de usuarios-service y las órdenes de operaciones-service. Las respuestas, llegada, borradores, informe, materiales, fotografías y revisión se guardan en el servidor. La demostración local mantiene sus datos separados.

## Recorrido

1. El planificador crea y asigna una OT a un técnico activo, con un cliente comercial vinculado a su cuenta CLIENTE.
2. El técnico abre sus órdenes y acepta, rechaza o posterga. Postergar requiere una fecha futura posterior a la programada; rechazar deja la OT disponible para otra asignación.
3. Después de aceptar, registra la llegada con ubicación opcional. Si deniega el permiso o no hay ubicación, puede registrar la llegada sin ella. La hora procede del servidor.
4. Completa diagnóstico, actividad y materiales. Puede guardar un borrador, adjuntar fotografías desde la galería o cámara, consultar las fotos guardadas y retirar una foto antes del envío.
5. Finalizar informe exige diagnóstico y actividad. Guarda la salida y entrega el informe y sus fotografías al cliente. El técnico ya no puede modificar sus fotos.
6. El cliente vinculado consulta el informe. Puede observar con un comentario obligatorio o aprobar mediante confirmación y cerrar la orden.
7. Una observación requiere respuesta del técnico antes de volver a revisión. La aprobación registra la fecha de conformidad del servidor.

## Fotografías

Se admiten seis fotografías por orden, de hasta 3 MB cada una, JPEG o PNG con dimensiones máximas de 2048 × 2048. Android reutiliza el importador de imágenes existente: limita la entrada a 20 MB, reduce resolución, corrige orientación y genera un JPEG sin los metadatos del archivo original. Los archivos temporales del envío se retiran después de procesarlos. Las capturas de cámara utilizan FileProvider y no requieren permiso general sobre la galería.

La migración V4 agrega contenido binario y tipo a la tabla de fotografías creada en V3. Las imágenes se conservan en PostgreSQL junto con la orden y deben incluirse en su respaldo. No se guardan rutas del teléfono ni enlaces externos como evidencia remota. El campo heredado `fotoEvidencia` no se utiliza para subir archivos.

Cada carga y eliminación exige la versión vigente y aumenta la versión de la OT en la misma transacción que modifica la foto. Así se coordinan con guardar o finalizar el informe. Un error de validación, límite de fotos, conflicto o eliminación inexistente revierte toda la operación. Ante 409, se debe actualizar la orden y revisar el cambio antes de volver a enviarlo.

Las descargas exigen sesión y acceso a esa OT, incluso conociendo el UUID de la foto. El cliente no accede a fotos de una visita cuyo informe sigue en borrador. El servidor devuelve `Cache-Control: no-store` en las imágenes. Android las mantiene en memoria dentro del estado de la cuenta; no incorpora una caché de fotos remotas en disco.

## Validación y alcance

El backend tiene pruebas HTTP del ciclo de visita, observación, respuesta y aprobación; fotos privadas antes de enviar, acceso ajeno, sesión requerida, contenido y dimensiones inválidos, tamaño máximo, límite de seis imágenes, versiones y reversión tras errores. Las pruebas usan H2 aislada en modo PostgreSQL.

Android tiene pruebas de repositorio de carga binaria autenticada, descarga y eliminación con versión. Las pruebas de interfaz incluyen visita con foto, conservación del texto del informe y revisión del cliente con confirmación.

La cola de sincronización sin conexión, cobertura medida, despliegue HTTPS y entrega EFT firmada siguen pendientes. Esta etapa requiere conexión para confirmar las acciones. Las pruebas de servicios aislados y respuestas controladas no se presentan como una validación entre dispositivos físicos ni como una comprobación de PostgreSQL real de V4.

## Continuación y verificación del 26 de noviembre de 2026

Se retomó la ejecución interrumpida del 25 de noviembre, cuyo registro solo indicaba `Process crashed`. En la nueva ejecución se identificó un fallo del test de revisión: el ayudante intentaba desplazar el botón Aprobar dentro de un diálogo sin scroll. Se corrigió esa interacción para pulsar directamente el botón. No se atribuye el cierre anterior a esta causa, porque ese registro no contiene una traza que lo demuestre.

- Backend: `mvnw.cmd verify` aprobó 98 pruebas, sin fallos, errores ni omisiones. Tras actualizar el mensaje que orienta a adjuntar fotos desde su sección, se repitieron las cinco pruebas HTTP de visitas y evidencias, todas aprobadas.
- Android: 152 pruebas JVM aprobadas, sin fallos, errores ni omisiones; compilaciones debug, release y del APK de pruebas correctas.
- Emulador Android 17: las cinco pruebas de `GestionPantallaTest` aprobadas. Comprueban catálogo y creación de OT, apertura y confirmación de fecha/hora nativas, consulta del técnico sin gestión del catálogo, observación/aprobación del cliente con confirmación y visita con foto sin perder el texto del informe. Se usan respuestas controladas de MockWebServer.
- El manifiesto principal vuelve a prohibir HTTP; el manifiesto debug lo permite para desarrollo local. Se comprobaron ambos manifiestos generados: release `usesCleartextTraffic=false`, debug `true`.

El registro de interfaz está en [outputs/etapa-4-ui.txt](../outputs/etapa-4-ui.txt). Para repetirlo con los APK debug y de pruebas instalados en el emulador:

```powershell
adb -s emulator-5554 shell am instrument -w -r -e class com.example.proyecto_acis.ui.operaciones.GestionPantallaTest com.example.proyecto_acis.test/androidx.test.runner.AndroidJUnitRunner
```

Esto resuelve la comprobación pendiente de los selectores nativos de la etapa 3. No se utilizó un teléfono físico ni se sustituyó la APK firmada archivada 1.1.0. La nueva compilación release no se presenta como la entrega EFT firmada.

El siguiente bloque de calidad es medir la cobertura de lógica y completar las pruebas necesarias para el 80 %. Siguen pendientes la comprobación de V4 y del ciclo completo con servicios/PostgreSQL reales, el recorrido entre dispositivos, la sincronización sin conexión, HTTPS de despliegue y el paquete final EFT.

Actualización posterior del 26/11/2026: el bloque de cobertura supera su umbral global con 83,80 % de líneas de domain, ViewModels y repositorios y 170 pruebas JVM aprobadas. Alcance y limitaciones en [cobertura de lógica](cobertura-logica.md). Los demás pendientes anteriores se mantienen.

Validación posterior con PostgreSQL del 26/11/2026: V4 y el ciclo completo de servidor pasaron 103 comprobaciones y 63 peticiones HTTP sobre PostgreSQL 17.12 real. Se verificaron contenido BYTEA, privacidad, versiones, rollback, observación/respuesta/aprobación y persistencia de informe y foto al reiniciar los JAR. Las dos bases temporales se retiraron. Esto resuelve el pendiente de PostgreSQL indicado arriba; siguen pendientes Android entre dispositivos, cola sin conexión, HTTPS y entrega EFT. Evidencia y comandos en [validación PostgreSQL](validacion-postgresql.md).
