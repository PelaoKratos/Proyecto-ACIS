# Proyecto ACIS

Aplicación Android para planificar y atender órdenes de servicio técnico. El proyecto integra Kotlin, Jetpack Compose y MVVM en el cliente; Room para datos locales; Retrofit para comunicación HTTP; dos servicios Spring Boot y bases PostgreSQL separadas para cuentas y operaciones.

## Funciones principales

- Administrar usuarios y roles, con registro, inicio de sesión y recuperación de contraseña.
- Gestionar clientes, locales, equipos y órdenes de trabajo.
- Asignar técnicos, registrar visitas, adjuntar evidencias y completar informes.
- Permitir al cliente observar o aprobar el trabajo realizado.

El flujo local de demostración persiste con Room. Su sincronización sin conexión es simulada. Las acciones con cuenta autenticada se confirman en los servicios remotos y requieren conexión.

## Informe de la aplicación

- [Informe en Word](docs/Guia_entrega_ACIS.docx)
- [Informe en PDF](docs/Guia_entrega_ACIS.pdf)

## Ejecutar

1. Abre el proyecto en Android Studio, sincroniza Gradle y configura el Android SDK requerido por el proyecto.
2. Para el backend, configura `backend/.env` a partir de `.env.example` y ejecuta los servicios con Docker Compose desde `backend`.
3. Ejecuta el módulo `app` en un emulador o dispositivo conectado a la misma red que el backend.
