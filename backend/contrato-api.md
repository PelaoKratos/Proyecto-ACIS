# Contrato inicial de la API ACIS

Versión de contrato: v1. Base del backend para EFT, 18/11/2026. Los servicios se ejecutan por separado y cada uno es dueño de su base. El módulo comun comparte formato de errores, roles y configuración inicial; no comparte tablas ni repositorios.

## Disponible en esta etapa

| Servicio | Dirección local | Endpoints implementados |
| --- | --- | --- |
| Usuarios | http://localhost:8081 | GET /api/v1/estado, GET /actuator/health y GET /actuator/health/readiness |
| Operaciones | http://localhost:8082 | GET /api/v1/estado, GET /actuator/health y GET /actuator/health/readiness |

GET /api/v1/estado devuelve, por ejemplo, {"servicio":"acis-usuarios","api":"v1"}. Readiness comprueba la conexión de base de datos. Los detalles internos no se publican. Usuarios implementa además los endpoints de cuentas enumerados más abajo; operaciones implementa el CRUD de clientes descrito en esta guía. Las demás rutas de negocio permanecen cerradas.

El backend de cuentas tiene login y cuatro roles. Android conecta las cuentas, permisos, catálogo y creación/asignación de OT. Los tres perfiles demo se conservan en un acceso local separado. Todavía no se conectan visitas, informes, fotos ni sincronización completa del recorrido.

## Reglas de datos acordadas

- Identificadores remotos UUID en formato de texto. El código visible OT-1001 será independiente y lo asignará el servicio de operaciones; no será la clave de sincronización entre celulares.
- Fechas de eventos en ISO 8601 con zona UTC. Una programación requiere convertir la hora de la interfaz usando la zona del servicio; se evitarán interpretaciones dependientes de la zona del celular.
- Cada registro mutable tendrá version desde cero. La actualización informa la versión conocida; el servidor la incrementa de forma atómica y devuelve 409 si otro cambio la dejó antigua. La revisión local del simulador no es una versión del servidor.
- No se importan automáticamente las OT ni fotos existentes. La asociación entre id local e id remoto se hará en una migración posterior, conservando las referencias anteriores.
- Los acuerdos SLA opcionales requieren ambos plazos entre 1 y 720 horas, con resolución mayor o igual a llegada. El acuerdo de una OT será una copia del vigente al crearla; editar el cliente no reescribe el historial.
- Los archivos remotos tendrán un identificador y una asociación autorizada con la OT. El nombre privado del archivo del celular no se usa como identidad compartida.

## Roles y límites

| Rol | Privilegios previstos |
| --- | --- |
| ADMINISTRADOR | Administrar cuentas, roles y estado activo. No se obtiene desde registro público. |
| PLANIFICADOR | Administrar catálogo, crear y asignar OT y realizar las ediciones o eliminaciones permitidas por el flujo. |
| TECNICO | Consultar y atender exclusivamente sus asignaciones, guardar informes y responder observaciones. |
| CLIENTE | Consultar sus servicios y aprobar u observar las visitas relacionadas con su cuenta. |

El servidor obtiene la identidad de la sesión, no de un rol o usuario enviado en el formulario. La base de usuarios define los cuatro roles; la base de operaciones solo guarda referencias UUID a sus cuentas. No hay claves foráneas entre servicios: la asociación se comprobará mediante su contrato.

## Cuentas y sesión implementadas en usuarios

Se usa una sesión Bearer con tokens opacos. Usuarios guarda únicamente hashes SHA-256 de los tokens, verifica expiración y cuenta activa y expone la consulta de la sesión. El acceso vence en 15 minutos y la renovación en siete días desde el login. Renovar rota ambos tokens sin extender ese plazo; el anterior deja de ser válido. El token se envía en Authorization y nunca en la URL.

Operaciones consulta GET /api/v1/auth/sesion por cada petición autenticada y obtiene la identidad desde usuarios. No acepta un rol enviado por el celular ni conserva permisos en una caché de servidor. Devuelve 401 para una sesión rechazada y 503 si no puede comprobarla. No sigue redirecciones HTTP. La dirección interna se configura con ACIS_USUARIOS_API_URL y tiene tiempos de espera limitados.

El registro público crea CLIENTE y rechaza campos adicionales como rol. ADMINISTRADOR gestiona las cuentas privilegiadas. El primer administrador se crea mediante configuración privada, sin credenciales incluidas en el repositorio. Cerrar sesión revoca la sesión correspondiente; cambiar la clave, rol o estado activo revoca todas las sesiones y códigos anteriores de esa cuenta. No se permite desactivar ni quitar el rol al último administrador activo.

| Método y ruta implementada en usuarios | Acceso y resultado |
| --- | --- |
| POST /api/v1/auth/registro | Público; nombre, correo y clave. Crea cliente con 201; nunca acepta un rol privilegiado. |
| POST /api/v1/auth/login | Público; correo y clave. Devuelve tokens y usuario sin hash de clave. |
| POST /api/v1/auth/renovar | Token de renovación válido; lo rota y entrega una nueva sesión. |
| POST /api/v1/auth/logout | Revoca la sesión correspondiente. |
| GET /api/v1/auth/sesion | Bearer válido; identidad, rol y estado de la cuenta. También lo consulta operaciones. |
| POST /api/v1/auth/recuperacion | Público; respuesta uniforme exista o no el correo. Entrega un token de un solo uso por el canal configurado. |
| POST /api/v1/auth/restablecer | Token vigente y clave nueva; consume el token y revoca sesiones anteriores. |
| GET /api/v1/mi-perfil | Usuario autenticado. |
| PUT /api/v1/mi-perfil | nombre y version obligatoria; modifica el nombre propio. |
| GET /api/v1/usuarios | Administrador; pagina desde cero y tamano entre 1 y 100; listado sin hashes ni tokens. |
| PUT /api/v1/usuarios/{id}/permisos | Administrador; cambia rol o estado activo con control de versión. |

El correo se normaliza para evitar duplicados. La clave no se recorta ni se registra en logs; admite de 8 a 64 caracteres, hasta 72 bytes UTF-8, y se almacena con BCrypt. El código de recuperación vence en 15 minutos, es de un solo uso y reemplaza el código anterior. Se comprobó la entrega SMTP en Mailpit y el restablecimiento con PostgreSQL; las pruebas automatizadas comprueban además caducidad y concurrencia.

La respuesta de recuperación es uniforme exista o no la cuenta y también ante un fallo de entrega. Los fallos SMTP generan un aviso sin datos privados; todavía no existe cola ni reintento automático. Mailpit es un buzón local de desarrollo, no un envío a internet. El proveedor de despliegue queda pendiente.

Las respuestas de registro, sesión y perfil incluyen id, nombre, correo, rol, activo y version. Login y renovación devuelven tokenAcceso, tokenRenovacion, venceEnSegundos y usuario. Logout y restablecimiento exitosos devuelven 204. Los cambios de permisos requieren rol, activo y version; una versión antigua devuelve 409.

## Primer CRUD remoto implementado: clientes

| Método y ruta en operaciones | Acceso |
| --- | --- |
| GET /api/v1/clientes | Planificador y administrador; paginado. |
| GET /api/v1/clientes/{id} | Planificador y administrador. |
| POST /api/v1/clientes | Planificador y administrador; crea UUID y devuelve 201 con Location. |
| PUT /api/v1/clientes/{id} | Planificador y administrador; nombre, plazos y version conocida. |
| DELETE /api/v1/clientes/{id}?version=... | Planificador y administrador; rechaza si hay relaciones que deben conservarse. |

Cliente incluye id, nombre, horasLlegada, horasResolucion y version. POST recibe nombre y plazos opcionales; PUT exige además version. La asociación usuarioId permanece reservada y no se puede enviar desde estos formularios. Los nombres se normalizan para detectar duplicados sin depender de mayúsculas o espacios repetidos. El listado devuelve contenido, pagina, tamano y total, con los registros nuevos primero; pagina comienza en cero y tamano admite de 1 a 100.

Las actualizaciones y eliminaciones comprueban la versión en la misma sentencia SQL. Una versión antigua devuelve 409; un UUID inexistente, 404; los parámetros inválidos o la versión ausente al eliminar, 400. La eliminación devuelve 204. Las relaciones que impidan un borrado se informan con 409. Técnico y cliente reciben 403 para este catálogo, aunque intenten acceder directamente por HTTP.

## Locales, equipos y órdenes implementados

| Método y ruta en operaciones | Acceso y resultado |
| --- | --- |
| GET/POST /api/v1/locales | Gestores; listado paginado, filtro clienteId y creación con 201. |
| GET/PUT/DELETE /api/v1/locales/{id} | Gestores; consulta, edición versionada y eliminación con query version. |
| GET/POST /api/v1/equipos | Gestores; listado paginado, filtro localId y creación con 201. |
| GET/PUT/DELETE /api/v1/equipos/{id} | Gestores; consulta, edición versionada y eliminación con query version. |
| GET /api/v1/directorio?rol=CLIENTE o TECNICO | Gestores; referencias de cuentas activas comprobadas con usuarios. |
| PUT /api/v1/clientes/{id}/cuenta | Gestores; usuarioId nullable y version. Vincula o quita una cuenta CLIENTE. |
| GET /api/v1/ordenes y /api/v1/ordenes/{id} | Gestores: todas. Técnico: sus asignaciones. Cliente: las de su cliente comercial. Orden ajena devuelve 404. |
| POST /api/v1/ordenes | Gestores; equipoId, descripcion, fechaProgramada ISO con zona, tipo, prioridad y tecnicoId opcional. 201 con Location. |
| PUT /api/v1/ordenes/{id} | Gestores; mismos datos de trabajo y version, sin tecnicoId ni campos de estado/dueño. |
| PUT /api/v1/ordenes/{id}/asignacion | Gestores; tecnicoId nullable y version. CREADA sin técnico, ASIGNADA con técnico activo. |
| DELETE /api/v1/ordenes/{id}?version=... | Gestores; 204 solamente para órdenes CREADAS o ASIGNADAS y versión vigente. |

Gestores significa ADMINISTRADOR o PLANIFICADOR. Los listados usan pagina desde cero y tamano entre 1 y 100; el valor habitual es 20. Se ordenan de más nuevo a más antiguo. Local recibe clienteId, nombre, direccion opcional y latitud/longitud opcionales como par. Equipo recibe localId, nombre, tipo, ubicacion, esExterior y ultimaMantencion opcional en ISO con zona. Solo PUT lleva version; los padres no se cambian al editar estos registros.

Las órdenes derivan cliente y local del equipo en el servidor. El código OT lo asigna una secuencia; el celular no envía código, dueño, estado ni snapshots. Se conservan los datos de local/equipo y plazos SLA del momento de creación. Una edición del trabajo con el mismo equipo no reescribe ese acuerdo. Las relaciones impiden borrar padres con registros dependientes; no hay eliminación en cascada de servicios.

La asociación se valida contra una cuenta CLIENTE activa y es única por cliente/cuenta. Si un cliente ya vinculado tiene órdenes, no puede trasladarse a otra cuenta ni quedar sin cuenta, para proteger el historial. La primera vinculación de un cliente antes no vinculado sí permite consultar sus servicios existentes. La creación de órdenes y la asociación bloquean la fila del cliente para mantener esa regla ante concurrencia.

Usuarios-service implementa GET /api/v1/directorio?rol=... y /api/v1/directorio/{id}, restringidos a gestores. El directorio no cambia roles ni expone hashes. Operaciones revalida las cuentas en cada asociación/asignación; una referencia desactivada o de otro rol no se acepta.

## Visitas e informes remotos

Todas las acciones incluyen la versión vigente de la OT. Una orden ajena devuelve 404, un rol distinto devuelve 403 y una versión o estado incompatible devuelve 409.

| PUT en /api/v1/ordenes/{id} | Acceso y resultado |
| --- | --- |
| /respuesta | Técnico asignado. `aceptar: true` pasa de asignada a aceptada. `aceptar: false` exige una fecha futura posterior a la programada y devuelve la orden a asignada. |
| /rechazo?version=… | Técnico asignado. Quita la asignación de una OT asignada y devuelve 204. |
| /visita | Técnico asignado. Requiere aceptación previa. Registra la llegada con hora del servidor y ubicación opcional. |
| /informe | Técnico asignado con visita en curso. Guarda borrador o finaliza. Para finalizar requiere diagnóstico y actividad. El cliente ve el informe después del envío. |
| /revision | Cliente vinculado con informe pendiente de revisión. Aprueba y cierra, o envía una observación no vacía. |
| /subsanacion | Técnico asignado con orden observada. Guarda la respuesta y devuelve la orden a revisión. |

Una actualización genérica del planificador no puede sustituir los pasos de visita o revisión. El campo heredado `fotoEvidencia` de `/informe` no admite referencias externas; las fotografías usan estos endpoints:

| Ruta bajo /api/v1/ordenes/{id} | Acceso y resultado |
| --- | --- |
| GET /evidencias | Lista de `{id, tipoContenido}` para una cuenta con acceso a la OT. |
| GET /evidencias/{fotoId} | Binario JPEG/PNG autorizado por OT, sin caché (`no-store`). |
| POST /evidencias?version=… | Técnico asignado durante EN_VISITA. Cuerpo binario `image/jpeg` o `image/png`; devuelve OT actualizada y 201. |
| DELETE /evidencias/{fotoId}?version=… | Técnico asignado durante EN_VISITA; devuelve OT actualizada y 200. |

Hasta seis fotografías, 3 MB cada una y 2048 × 2048 píxeles. El servidor verifica el formato real; devuelve 400 si la imagen no es válida, 413 por tamaño y 415 por tipo incompatible. Cada modificación de fotos aumenta la versión atómicamente con la escritura binaria. Al finalizar, las fotografías quedan disponibles para el cliente vinculado y se conservan después de cerrar. El cliente recibe 404 al consultar fotos mientras el informe es borrador. No hay rutas públicas de archivos ni carga mediante URL.

## Errores

Formato común implementado:

```json
{
  "fecha": "2026-11-18T12:00:00Z",
  "codigo": "DATOS_INVALIDOS",
  "mensaje": "Revisa los campos indicados.",
  "campos": {"nombre": "Ingresa el nombre."},
  "ruta": "/api/v1/clientes"
}
```

Los ejemplos de negocio aún son propuestas. HTTP 400 indica formato o campos inválidos; 401 sesión ausente o inválida; 403 permiso denegado; 404 recurso inexistente; 405 método incorrecto; 409 versión, estado o duplicado incompatible; 415 contenido no admitido; 500 fallo interno sin detalles privados. Un fallo de dependencia durante la autorización se tratará como indisponibilidad, sin dar acceso.

## Persistencia y límites de esta base

Flyway crea usuarios en la base acis_usuarios y clientes en acis_operaciones. Las migraciones no insertan cuentas ni clientes demo. El backend usa PostgreSQL por defecto; las pruebas automatizadas usan H2 aislada y no escriben en las bases de trabajo. Una migración nueva se agrega en un archivo siguiente, sin modificar una ya aplicada.

La migración V2 de usuarios agrega sesiones y recuperaciones, con eliminación en cascada al borrar la cuenta. Operaciones mantiene clientes en V1 y agrega locales, equipos, órdenes e índices en V2, sin modificar una migración ya aplicada. Android conecta este flujo con Retrofit y mantiene los ViewModels por UUID de cuenta, rol y servidor. Clientes conserva su caché Room aislada; no se reutilizan las tablas de demostración.

La caché guarda páginas confirmadas de clientes y se invalida tras modificarlos o perder permisos. No se usa para autorizar ni para sustituir una respuesta fallida del servidor. El resto del catálogo y las órdenes mantienen estado en memoria dentro de su cuenta y se consultan al servidor. V3 incorpora visitas e informes; V4 guarda fotografías binarias en PostgreSQL. Android conecta visita, informe, fotografías y revisión. Todavía no existe cola de escrituras sin conexión. Ver [etapa 4](../docs/etapa-4-remota.md).
