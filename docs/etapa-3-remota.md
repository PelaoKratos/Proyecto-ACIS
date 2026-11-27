# Etapa 3 · catálogo y órdenes remotas

Actualización: 25 de noviembre de 2026. Esta etapa conecta el catálogo completo y la creación/asignación de OT con los dos servicios Spring Boot. La demostración local se conserva separada.

## Iniciar el entorno

Con Docker Desktop abierto, desde backend:

```powershell
docker compose up -d postgres correo
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\mvnw.cmd verify
```

En dos terminales, con JAVA_HOME configurado, ejecutar iniciar-servicio.ps1 usuarios e iniciar-servicio.ps1 operaciones. Usuarios escucha en 8081 y operaciones en 8082. Operaciones usa ACIS_USUARIOS_API_URL para verificar las sesiones y consultar el directorio; su valor local predeterminado es http://localhost:8081.

En Android Studio ejecutar debug. Configurar usuarios con http://10.0.2.2:8081 en el emulador y operaciones con http://10.0.2.2:8082. En el celular, usar la IP del computador en la misma red. Android 17 pide permiso para la red local. La variante release requiere HTTPS y no habilita HTTP de desarrollo.

No se incluyen claves predeterminadas. El primer administrador se prepara con la configuración privada descrita en backend/README.md. Desde Usuarios asigna los roles necesarios a las cuentas registradas.

## Recorrido completo

1. Registrar las cuentas de cliente y técnico. Un administrador asigna TECNICO a quien corresponda; el registro público siempre crea CLIENTE.
2. Con administrador o planificador, crear el cliente comercial desde Administrar clientes.
3. Abrir Registros → Cuentas de clientes. Seleccionar el cliente y vincular una cuenta CLIENTE activa del directorio. Una cuenta no puede representar dos clientes comerciales.
4. En Locales, crear el local y seleccionar su cliente. La dirección y coordenadas son opcionales; si se ingresan coordenadas, deben estar ambas.
5. En Equipos, seleccionar el local, indicar nombre, tipo, ubicación interior y si está en exterior. La última mantención es opcional y solo se agrega al elegirla.
6. En Órdenes, crear la OT seleccionando el equipo. Se muestran su local y cliente para identificarlo. Completar trabajo, fecha y hora con los selectores del teléfono, tipo y prioridad. Puede elegirse un técnico activo o dejarla sin asignar.
7. Una OT sin técnico queda CREADA; con técnico queda ASIGNADA. Desde su detalle se puede asignar, reasignar o quitar el técnico. La edición del trabajo no cambia la asignación por una ruta genérica.
8. Entrar con el técnico: Ver mis órdenes muestra únicamente sus asignaciones. Al reasignar una OT deja de estar disponible para el técnico anterior.
9. Entrar con el cliente: solo se consultan las órdenes de los locales del cliente comercial vinculado a su cuenta. No se usa un UUID enviado por el celular para conceder ese acceso.

La ubicación del local se conserva en la OT. El detalle permite abrir Maps con coordenadas o dirección cuando existen. Registrar la llegada y su ubicación pertenece al recorrido de visitas de la siguiente etapa.

## Reglas del flujo

- Cada OT recibe UUID y código OT generado por el servidor. El listado muestra primero las más nuevas, con páginas de 20 registros.
- Crear, editar y eliminar locales/equipos, asociar cuentas y modificar/asignar OT exige administrador o planificador en el servidor.
- Técnico y cliente tienen consulta de sus órdenes. Consultar por URL una orden ajena devuelve 404; no basta con ocultar botones.
- Las ediciones, asignaciones, asociaciones y eliminaciones llevan la versión conocida. Un cambio concurrente devuelve 409 y no sobrescribe otro trabajo.
- Solo se editan, reasignan o eliminan órdenes CREADAS o ASIGNADAS. Una orden ya aceptada o iniciada conserva su historial.
- Los plazos SLA y datos de local/equipo se copian al crear la OT. Editar después el catálogo no cambia un acuerdo anterior; cambiar explícitamente el equipo de una orden aún editable obtiene el contexto nuevo.
- Las relaciones impiden borrar clientes con locales, locales con equipos o equipos con órdenes. No se borran servicios en cascada.
- Un local o equipo existente conserva su cliente/local de origen. Para otro origen se crea un registro nuevo, sin mover el historial.
- Una cuenta de cliente ya vinculada no se cambia ni se quita si existen OT. Se permite la primera vinculación de un cliente que todavía no tenía cuenta, para que consulte sus servicios previos.
- Las cuentas elegidas para asociación y asignación se vuelven a comprobar con usuarios-service. El directorio expone únicamente referencias de CLIENTE y TECNICO activos, sin contraseñas ni sesiones.

Si usuarios no responde, operaciones devuelve 503. La app no ejecuta una escritura local como reemplazo de la acción remota. No hay reintentos automáticos de POST que puedan duplicar registros.

## Arquitectura

Backend: cada función tiene controlador, DTO, modelo, repositorio y servicio bajo cliente, local, equipo y orden. catalogo/ReglasCatalogo reúne validaciones compartidas. seguridad/cliente contiene la consulta de sesión y del directorio por HTTP. usuarios-service incorpora su directorio de referencias con permisos propios.

La migración V2 de operaciones agrega locales, equipos, órdenes e índices sin modificar V1 ni borrar registros existentes. Las referencias internas usan claves foráneas; las cuentas se referencian por UUID y se validan mediante la API de usuarios, sin claves foráneas entre servicios.

Android: ServicioGestion en data/remote/operaciones define Retrofit; GestionRepository centraliza las peticiones con la sesión; los modelos y validadores están en domain; EstadoGestion, GestionViewModel y las pantallas se separan en sus paquetes. ModelosOperaciones mantiene los ViewModels por cuenta y rol y los limpia al cerrar sesión o cambiar de identidad.

Las páginas de clientes confirmadas se guardan en Room por cuenta y servidores. El catálogo restante, las órdenes y los formularios se mantienen en memoria dentro de esa sesión y se consultan al servidor. La caché y la cola completa sin conexión se completan en sincronización; no se presenta esta etapa como envío diferido de visitas o fotos.

Las fechas se muestran con horario de Chile y se envían en ISO 8601 con zona explícita. Los selectores no requieren escribir manualmente fecha u hora y rechazan una hora inexistente por cambio horario. Se conserva el tema oscuro de la aplicación.

## Lo que sigue en etapa 4

Aceptar, rechazar y postergar desde el recorrido remoto, llegada, borradores, informe, materiales, fotos, respuesta técnica, observación y aprobación del cliente. Estas funciones continúan disponibles en demostración local; su integración entre dispositivos sigue pendiente. Tampoco se da por terminada la cobertura del 80 %, el despliegue HTTPS ni la entrega EFT firmada.

## Verificación del cierre

- Backend: 92 pruebas aprobadas, sin fallos ni omisiones. Incluyen directorio por rol, catálogo, referencias, cuentas, visibilidad de OT, plazos históricos, asignación y conflictos concurrentes.
- Android JVM: 150 pruebas aprobadas. Las nuevas comprueban fechas con zona y cambio horario, referencias, paginación completa de selectores, cuerpos de petición y restricciones por rol.
- Emulador: dos pruebas aprobadas del recorrido local/equipo/OT y la consulta del técnico, más seis regresiones aprobadas de cuentas y clientes.
- Android con Spring Boot/PostgreSQL reales: una prueba aprobada de catálogo, vinculación, creación de OT, consulta por cliente/técnico, edición, pérdida de acceso al quitar asignación y eliminación ordenada.
- JAR y PostgreSQL: migración V2 aplicada, datos conservados al reiniciar operaciones, acceso ajeno rechazado y protección contra borrados con dependencias.
- Compilación debug/release y de pruebas Android correcta. Lint debug: cero errores, 39 advertencias y tres sugerencias.

La prueba de interacción con DatePickerDialog/TimePickerDialog **queda pendiente de validación manual**: este emulador mostró ANR de System UI y del lanzador; sus avisos quitaron el foco a los diálogos nativos. No se cuenta como aprobada. Se conserva la prueba separada selectoresNativosAbrenYConfirmanFechaYHora, sin ignorarla ni sustituirla por una prueba del formulario. La conversión de fechas sí pasó sus pruebas JVM.

Actualización del 26/11/2026: `selectoresNativosAbrenYConfirmanFechaYHora` pasó en el emulador Android 17 iniciado sin cargar snapshot, junto con las otras cuatro pruebas de gestión. La apertura y confirmación de ambos selectores ya está comprobada; se conserva arriba el resultado histórico del cierre. Registro y alcance en [etapa 4 remota](etapa-4-remota.md#continuación-y-verificación-del-26-de-noviembre-de-2026).

Para validar ese punto, ejecutar debug en un dispositivo estable, crear una orden, cambiar fecha y hora con ambos selectores, guardar y comprobar la programación del detalle. La zona mostrada es Chile. No es necesario escribir esos valores con el teclado.

Las pruebas se ejecutaron solo en el emulador; no se instaló ni borró nada del celular conectado. Los servicios de comprobación usaron 19081/19082, separados del entorno habitual. Se retiraron solo sus registros/cuentas sintéticos y su archivo privado de credenciales. La APK archivada 1.1.0 se conserva intacta.
