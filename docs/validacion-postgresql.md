# Ciclo completo con PostgreSQL real

El 26/11/2026 se aprobó el recorrido HTTP completo con los JAR reales de usuarios y operaciones y **PostgreSQL 17.12**: **103 comprobaciones y 63 peticiones HTTP**, además de las consultas SQL de preparación y verificación. Estas cifras son del recorrido de integración; no se suman a las 98 pruebas Maven ni a las 170 pruebas JVM Android.

Evidencia sin credenciales: [ciclo-postgresql.json](../outputs/ciclo-postgresql.json). Ejecución `6144d3a012094118`, de 19:00 a 19:01, hora de Chile. El informe identifica los JAR por SHA-256, enumera las comprobaciones y registra el hash de la fotografía.

## Entorno y aislamiento

Se usó el contenedor del proyecto, con bases nuevas `acis_validacion_usuarios_<id>` y `acis_validacion_operaciones_<id>`. Las cuentas de base de cada servicio conservan sus permisos separados. Se comprobaron las migraciones V1–V2 de usuarios y V1–V4 de operaciones en esas bases temporales.

Los servicios escucharon solo en `127.0.0.1`, puertos 19081/19082, con el perfil `validacion-postgresql`, sin activar el perfil H2 de pruebas. Las cuentas de aplicación y sus claves se generaron para esa ejecución; los roles se concedieron por la API del administrador temporal. La configuración privada se leyó de `backend/.env`, sin imprimirla ni copiarla al informe.

Al finalizar se detuvieron únicamente los procesos Java propios y se eliminaron ambas bases temporales, comprobando que ya no existían. No se modificaron cuentas ni registros de las bases de trabajo. Docker y PostgreSQL permanecieron disponibles.

## Recorridos aprobados

| Bloque | Resultado comprobado |
| --- | --- |
| Cuentas y roles | Registro público como cliente; roles de planificador/técnico concedidos por administrador y sesiones reales. |
| Planificación | Cliente comercial vinculado a su cuenta, local, equipo, creación sin técnico y asignación posterior. |
| Respuesta técnica | Consulta de asignación, aceptación, llegada y hora del servidor. Una segunda OT comprobó postergación y rechazo antes de eliminarse. |
| Informe | Borrador con diagnóstico, actividad y materiales privado frente al cliente; envío con salida del servidor. |
| Fotografías | Carga PNG, listado, descarga y comparación SHA-256; comprobación directa de los bytes en PostgreSQL. Foto del borrador inaccesible al cliente. |
| Conflictos y rollback | Versión antigua, imagen inválida y eliminación inexistente no cambiaron la versión ni la foto. Se cargó y eliminó otra foto válida. |
| Revisión | Observación, rechazo de aprobación mientras sigue observada, respuesta técnica, regreso a revisión y aprobación final. |
| Persistencia | Reinicio de ambos JAR durante el borrador: sesión, texto, versión y foto conservados. Otro reinicio de operaciones después del cierre conservó orden y foto. |
| Permisos y disponibilidad | 401 sin sesión y tras logout, 403 para técnico en catálogo, 404 para cliente ajeno, foto con `no-store` y 503 con usuarios detenido. |

La OT principal terminó **CERRADA**, versión **11**, con llegada, salida, observación, respuesta, fecha de conformidad y una fotografía conservada. Antes de retirar las bases se verificaron directamente en PostgreSQL el estado cerrado y la fecha de conformidad.

## Repetir la validación

Se requiere Python 3.11 o superior, JDK 17, Docker Desktop con PostgreSQL preparado y `backend/.env` con las credenciales locales existentes. El script usa únicamente la biblioteca estándar de Python.

Desde la raíz, con Docker iniciado:

```powershell
docker compose -f backend/compose.yml --env-file backend/.env up -d postgres
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
Push-Location backend
.\mvnw.cmd -B -ntp -DskipTests package
Pop-Location
py -3 backend/infra/validar-ciclo-postgresql.py
```

El empaquetado prepara los JAR y no sustituye las pruebas unitarias previamente aprobadas. PostgreSQL debe estar listo y 19081/19082 libres. El script rechaza puertos ocupados, genera bases y credenciales nuevas y ejecuta su limpieza también ante un fallo del recorrido.

El informe se escribe en `outputs/ciclo-postgresql.json`; `--salida` permite conservar otra ejecución. También admite `--usuarios-port`, `--operaciones-port` y `--db-port`. Los logs privados de los JAR quedan bajo `backend/target/validacion-postgresql/<id>/`, excluidos de Git. El informe no guarda claves ni tokens.

Implementación: [validar-ciclo-postgresql.py](../backend/infra/validar-ciclo-postgresql.py).

## Alcance pendiente

Se validaron los servicios y PostgreSQL mediante HTTP desde el computador. No se validaron la interfaz Android conectada al nuevo ciclo, dispositivos físicos, cámara/galería, red externa, HTTPS ni cola sin conexión. Tampoco se probó recuperación de respaldo ni reinicio del contenedor PostgreSQL; los reinicios comprobados fueron de los JAR. El envío SMTP no intervino en este recorrido.

V4 y el ciclo de servidor con PostgreSQL quedan comprobados. Continúan el recorrido Android entre dispositivos, la sincronización sin conexión, HTTPS de despliegue y la entrega EFT firmada.
