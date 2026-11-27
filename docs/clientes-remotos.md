# Clientes remotos · etapa 3

Este documento conserva el primer bloque de la etapa. El cierre del 25/11/2026 con locales, equipos, cuentas y OT se explica en [etapa 3 remota](etapa-3-remota.md).

Primer CRUD remoto conectado con Android: crear, listar, consultar, editar y eliminar clientes. La demostración local conserva su catálogo anterior y no se importa automáticamente al servidor.

## Preparar el entorno

Con Docker Desktop iniciado, desde backend:

```powershell
docker compose up -d postgres correo
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\mvnw.cmd verify
```

Iniciar en dos terminales, con JAVA_HOME configurado:

```powershell
.\iniciar-servicio.ps1 usuarios
```

```powershell
.\iniciar-servicio.ps1 operaciones
```

Usuarios escucha en 8081 y operaciones en 8082. Operaciones consulta usuarios por HTTP para verificar la sesión; si se cambia su dirección, configurar ACIS_USUARIOS_API_URL en .env. Ningún servicio usa la cuenta de base del otro.

## Recorrido en Android

1. Iniciar sesión con una cuenta ADMINISTRADOR o PLANIFICADOR. El administrador asigna los roles desde Usuarios. El registro público continúa creando CLIENTE.
2. Abrir Clientes desde el inicio o la barra inferior. El listado tiene páginas de 20 registros y muestra los nuevos primero.
3. Crear un cliente con nombre y, si corresponde, ambos plazos en horas. Llegada y resolución admiten de 1 a 720; resolución debe ser igual o mayor. Se pueden dejar ambos vacíos.
4. Editar un cliente. La app consulta su versión actual antes de abrir el formulario. Si otro dispositivo lo cambia después, el servidor devuelve un conflicto; los datos escritos se conservan hasta pulsar Recargar datos del cliente.
5. Eliminar con confirmación. La petición incluye la versión conocida; no se borra a ciegas un cliente modificado por otra persona.

Para desarrollo con usuarios en puerto 8081, la app sugiere el mismo host con puerto 8082. En Clientes → Configurar operaciones se puede indicar otra dirección. Emulador: http://10.0.2.2:8082; celular: IP del computador en la red local. La configuración de operaciones se guarda asociada al servidor de usuarios para no reutilizar otro destino al cambiar de entorno. Release exige HTTPS en ambos servicios.

Técnico y cliente no tienen esta opción de administración; el backend también devuelve 403 si intentan las rutas directamente. Un token revocado devuelve 401. Si usuarios no puede verificarlo, operaciones devuelve 503, sin ejecutar la acción.

## Código y datos

```text
backend/operaciones-service/.../cliente/
  controlador, dto, modelo, repositorio, servicio
backend/operaciones-service/.../seguridad/
  cliente, configuracion, filtro, modelo
app/.../domain/model/operaciones/
app/.../domain/validation/ValidadorClienteRemoto.kt
app/.../data/remote/operaciones/
app/.../data/local/operaciones/
app/.../data/repository/operaciones/
app/.../ui/state/operaciones/
app/.../ui/viewmodel/operaciones/
app/.../ui/screens/operaciones/
```

PostgreSQL conserva los datos del servidor. El catálogo es compartido entre los responsables autorizados; cada cliente comercial todavía no está relacionado con una cuenta CLIENTE. Esa asociación tendrá una acción propia, no un campo libre del formulario.

Android guarda páginas confirmadas en clientes_remotos.db con Room, separado de la base de demostración. La clave de partición incluye servidor de usuarios, servidor de operaciones y UUID de cuenta. El acceso al servicio usa la sesión vigente y comprueba que no haya cambiado de cuenta antes de enviar el token. Al guardar, borrar o perder permisos se invalida la copia de esa cuenta.

Las lecturas de pantalla requieren confirmación del servidor: no se reemplaza una autorización fallida por datos locales. No hay cola de cambios sin conexión. Si el cambio se confirma pero falla la recarga del listado, la app lo informa y permite actualizar sin volver a enviar la escritura.

## Alcance pendiente

Este bloque cubre clientes. La ampliación con locales, equipos, asociaciones y creación/asignación de OT está implementada en el cierre de etapa 3. La etapa 4 conectará visitas, informes, evidencias y revisión entre dispositivos; sincronización completa y paquete final EFT siguen pendientes.

## Verificación

- 69 pruebas del backend aprobadas, incluidas 19 nuevas de clientes y sesión entre servicios.
- 136 pruebas JVM Android aprobadas. Este bloque agrega diez de repositorio, tres de validación y particiones, dos de Room y dos del ciclo de vida de los modelos por cuenta.
- Dos pruebas de pantalla en Android 17: CRUD completo y conflicto de versión con conservación del formulario.
- Una prueba Android contra los dos microservicios y PostgreSQL reales, con la caché Room activada.
- Cuatro pruebas de regresión de las pantallas de cuentas con la nueva navegación.
- Compilación final de release y pruebas JVM correctas. Lint debug: cero errores, 38 advertencias y tres sugerencias.

El ViewModel de clientes se conserva con la cuenta al recrear la actividad. Se limpia al cerrar sesión, cambiar de cuenta o cambiar de rol. Mientras se procesa una petición se bloquea la navegación que podría interrumpir el guardado. No se promete conservar un formulario sin guardar después de que el sistema termine el proceso de la aplicación.

Las pruebas reales usaron puertos de comprobación 18081 y 18082 para no ocupar el entorno habitual del equipo. La cuenta de planificador se preparó únicamente como fixture controlado y se eliminó al terminar; no se agregó una ruta de promoción pública ni credenciales predeterminadas al producto. La APK archivada 1.1.0 no se reemplazó.
