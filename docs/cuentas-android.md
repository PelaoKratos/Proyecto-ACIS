# Cuentas en Android

La etapa 2 agrega un acceso con cuentas al backend de usuarios. Conserva Compose, Material 3 y MVVM. Las pantallas de cuentas no abren Room ni el simulador de sincronización. Los registros anteriores siguen disponibles en «Explorar demostración local», separados de las cuentas reales.

## Preparar la conexión

Desde backend, con Docker Desktop iniciado y .env configurado:

```powershell
docker compose up -d postgres correo
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\iniciar-servicio.ps1 usuarios
```

Si todavía no existen los JAR, ejecutar antes .\mvnw.cmd verify. El servicio debe responder en http://localhost:8081/actuator/health/readiness.

En Android Studio ejecutar la variante debug. En la pantalla de acceso, abrir «Configurar conexión»:

- Emulador: http://10.0.2.2:8081.
- Celular: dirección del computador en la misma red, por ejemplo http://192.168.1.20:8081. localhost en el celular apunta al propio celular. Revisar que el firewall permita la conexión en la red de desarrollo.
- Android 17: usar «Permitir conexión local» cuando el servidor esté en la red local. Si se negó permanentemente, revisar el permiso en los ajustes de la aplicación.

La dirección se guarda en el dispositivo. No acepta rutas, parámetros ni credenciales. Cambiar de servidor elimina la sesión local anterior y no envía sus tokens al nuevo destino. HTTP se habilita solo en debug; release exige HTTPS y necesita configurar un servidor publicado o accesible con certificado válido. No se desactiva la verificación de certificados.

## Recorrido

1. Crear una cuenta con nombre, correo y clave confirmada. El servidor asigna CLIENTE; el formulario no permite elegir un rol.
2. Iniciar sesión. El inicio muestra la cuenta y el rol confirmado por el servidor.
3. Abrir «Mi perfil», cambiar el nombre y guardar. La actualización envía la versión conocida; ante un conflicto, actualizar el perfil antes de volver a editar.
4. Para recuperar el acceso, cerrar sesión, pulsar «Olvidé mi clave» y solicitar un código. En desarrollo el mensaje llega a Mailpit, http://localhost:8025 en el computador. Copiar el código completo y confirmar la nueva clave.
5. Con una cuenta administradora aparece «Usuarios». El listado tiene páginas de 20 cuentas. Permite cambiar rol y estado activo con confirmación. Al modificar los permisos se cierran las sesiones anteriores; el servidor protege al último administrador activo.
6. Cerrar sesión desde el perfil. Si el servidor no responde, se elimina el acceso local y se informa que el cierre remoto no se pudo confirmar. La sesión remota conserva su vencimiento hasta poder ser revocada.

La primera cuenta administradora se crea mediante ACIS_ADMIN_CORREO y ACIS_ADMIN_CLAVE privados en backend/.env, antes de iniciar el servicio. No se incluye una clave administrativa predeterminada. Registrar primero un cliente con ese correo no lo convierte después en administrador.

## Paquetes

```text
domain/model/cuenta         Cuenta, rol y errores
domain/validation          Validaciones del formulario
data/remote/cuenta         Retrofit, solicitudes y respuestas
data/local/cuenta          Almacén de sesión cifrado
data/repository/cuenta     Sesión, renovación y errores HTTP
ui/state/cuenta            Estado de pantallas
ui/viewmodel/cuenta        Acciones y validaciones
ui/screens/cuenta          Formularios, perfil y administración
```

Los tokens se guardan con AES/GCM y una clave de Android Keystore; no se guarda la contraseña. Al abrir la app se consulta el perfil remoto antes de mostrar el acceso privado. Si el acceso vence, se intenta renovar una vez. La renovación se serializa para evitar usar simultáneamente el mismo token. Una sesión revocada regresa al login. Un fallo de red conserva la sesión guardada para reintentar sin dar acceso con un rol sin verificar.

Referencias: [Android Keystore](https://developer.android.com/privacy-and-security/keystore), [seguridad de red](https://developer.android.com/privacy-and-security/security-config) y [permiso de red local de Android 17](https://developer.android.com/privacy-and-security/local-network-permission).

## Alcance

Este avance conecta cuentas, perfil y permisos. La [etapa 3 remota](etapa-3-remota.md) incorpora clientes, locales, equipos, asociaciones y creación/asignación de OT. Técnico y cliente consultan solo sus órdenes. La [etapa 4 remota](etapa-4-remota.md) conecta visitas, informes, fotografías y revisión. Los registros de demostración no se muestran como datos de una cuenta ni cambian de dueño.

La APK firmada 1.1.0 conservada en apk es la entrega local anterior; no se reemplaza con este avance. La documentación Word y el paquete final EFT se actualizarán cuando se complete el recorrido remoto.

## Comprobaciones del avance

- 119 pruebas JVM: se conservan las 98 anteriores y se agregan 16 de cuentas con MockWebServer y cinco de validación y dirección del servidor.
- Cuatro pruebas de pantallas en Android 17: errores del formulario, registro y recuperación, login/perfil/cierre y administración con protección del último administrador.
- Dos pruebas en dispositivo de cifrado y rechazo de contenido alterado con Android Keystore.
- Una prueba Android contra Spring Boot y PostgreSQL reales: registro, login, restauración de sesión, edición, consulta y cierre.
- Compilación de debug y release. La cobertura del 80 % aún no está medida.
- Lint debug terminó con cero errores, 36 advertencias y tres sugerencias. Incluye recomendaciones de estilo de SharedPreferences; se comprueba el resultado de commit al guardar y borrar la sesión.

Las capturas de inicio, perfil y administración se generaron en el emulador con cuentas simuladas y se revisaron para conservar el fondo oscuro. Quedan como salida local de pruebas en app/build/outputs/connected_android_test_additional_output, fuera de la entrega firmada. El servidor iniciado para comprobar Android se detuvo y se retiró la cuenta sintética; Docker conserva PostgreSQL y Mailpit para las siguientes pruebas.

Las pruebas instrumentadas están separadas en ui/cuenta, data/local y data/remote. La prueba contra el servidor se omite si no recibe acisServidor y acisPrueba (UUID de la ejecución). Al ejecutarla se crea el correo sintético prueba-android-UUID@example.test; se retira únicamente esa cuenta después de comprobar el recorrido. No usar cuentas personales como fixtures.
