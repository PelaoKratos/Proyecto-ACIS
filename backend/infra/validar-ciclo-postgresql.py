"""Ciclo HTTP real en dos bases PostgreSQL temporales; solo usa la biblioteca estándar.

Requiere Docker/Compose iniciado, backend/.env y los JAR empaquetados.
No activa el perfil test (H2), no modifica cuentas ni registros de las bases de trabajo.
"""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import socket
import struct
import subprocess
import sys
import time
from datetime import datetime, timedelta, timezone
from urllib.error import HTTPError, URLError
from urllib.request import Request, ProxyHandler, build_opener
import uuid
import zlib


BACKEND = Path(__file__).resolve().parents[1]
ROOT = BACKEND.parent
HIDDEN = subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0


def command(args, *, input_text=None):
    result = subprocess.run(args, cwd=BACKEND, input=input_text, text=True,
                            capture_output=True, creationflags=HIDDEN, timeout=40)
    if result.returncode:
        # No volcar comandos, entorno ni stderr que puedan contener credenciales.
        raise RuntimeError(f"Falló el comando local {Path(args[0]).name}; código {result.returncode}")
    return result.stdout.strip()


def load_environment():
    values = dict(os.environ)
    for line in (BACKEND / ".env").read_text(encoding="utf-8-sig").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        key, separator, value = line.partition("=")
        if not separator or not re.fullmatch(r"ACIS_[A-Z0-9_]+", key.strip()):
            raise RuntimeError("Formato de .env no válido")
        values.setdefault(key.strip(), value.strip())
    for key in ("ACIS_USUARIOS_DB_PASSWORD", "ACIS_OPERACIONES_DB_PASSWORD"):
        if not values.get(key):
            raise RuntimeError(f"Falta {key} en el entorno privado")
    return values


def free_port(port):
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", port))


def png_image():
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    pixels = b"".join(b"\x00" + b"\x28\x80\xc0" * 8 for _ in range(8))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 8, 8, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b""))


class Validation:
    def __init__(self, args):
        self.args = args
        self.run_id = uuid.uuid4().hex[:16]
        self.databases = {
            "usuarios": f"acis_validacion_usuarios_{self.run_id}",
            "operaciones": f"acis_validacion_operaciones_{self.run_id}",
        }
        self.created = set()
        self.processes = {}
        self.starts = {"usuarios": 0, "operaciones": 0}
        self.checks = []
        self.http_calls = 0
        self.env = load_environment()
        self.logs = BACKEND / "target" / "validacion-postgresql" / self.run_id
        self.logs.mkdir(parents=True, exist_ok=False)
        self.opener = build_opener(ProxyHandler({}))
        self.container = command(["docker", "compose", "ps", "-q", "postgres"])
        if not re.fullmatch(r"[a-f0-9]{12,64}", self.container):
            raise RuntimeError("Inicia PostgreSQL con docker compose up -d postgres")
        self.jar_hashes = {}
        for service in self.databases:
            jar = BACKEND / f"{service}-service/target/{service}-service-1.0.0-SNAPSHOT.jar"
            with jar.open("rb") as file:
                self.jar_hashes[service] = hashlib.file_digest(file, "sha256").hexdigest()

    def check(self, condition, label):
        if not condition:
            raise AssertionError(label)
        self.checks.append(label)

    def sql(self, database, query):
        if database not in self.databases.values() and database != "postgres":
            raise RuntimeError("Consulta fuera de las bases autorizadas para la validación")
        return command(["docker", "exec", "-i", self.container, "psql", "-X", "-A", "-t",
                        "-v", "ON_ERROR_STOP=1", "-U", "acis_inicializador", "-d", database], input_text=query)

    def api(self, service, method, path, token=None, data=None, *, status=200, content_type=None, binary=False):
        port = self.args.usuarios_port if service == "usuarios" else self.args.operaciones_port
        headers = {}
        if token:
            headers["Authorization"] = f"Bearer {token}"
        if data is not None and not isinstance(data, bytes):
            data = json.dumps(data, ensure_ascii=False).encode("utf-8")
            headers["Content-Type"] = "application/json"
        if content_type:
            headers["Content-Type"] = content_type
        request = Request(f"http://127.0.0.1:{port}{path}", data=data, headers=headers, method=method)
        try:
            response = self.opener.open(request, timeout=15)
        except HTTPError as error:
            response = error
        with response:
            payload = response.read()
            self.http_calls += 1
            self.check(response.code == status, f"HTTP {method} {path}: {status} esperado, {response.code} recibido")
            if binary:
                return payload, response.headers
            return json.loads(payload) if payload else None

    def start(self, service):
        free_port(self.args.usuarios_port if service == "usuarios" else self.args.operaciones_port)
        self.starts[service] += 1
        log = (self.logs / f"{service}-{self.starts[service]}.log").open("ab")
        java = Path(self.env.get("JAVA_HOME", r"C:\Program Files\Java\jdk-17")) / "bin" / ("java.exe" if os.name == "nt" else "java")
        args = [str(java), "-Xmx384m", "-jar",
                str(BACKEND / f"{service}-service/target/{service}-service-1.0.0-SNAPSHOT.jar"),
                "--spring.profiles.active=validacion-postgresql", "--server.address=127.0.0.1"]
        process = subprocess.Popen(args, cwd=BACKEND, env=self.env, stdout=log,
                                   stderr=subprocess.STDOUT, creationflags=HIDDEN)
        self.processes[service] = (process, log)
        deadline = time.monotonic() + 100
        port = self.args.usuarios_port if service == "usuarios" else self.args.operaciones_port
        while time.monotonic() < deadline:
            if process.poll() is not None:
                raise RuntimeError(f"El servicio {service} no arrancó; consulta sus logs locales privados")
            try:
                with self.opener.open(f"http://127.0.0.1:{port}/actuator/health/readiness", timeout=2) as response:
                    if json.load(response).get("status") == "UP":
                        self.check(True, f"Readiness de {service} UP, arranque {self.starts[service]}")
                        return
            except (URLError, TimeoutError, OSError):
                pass
            time.sleep(0.5)
        raise RuntimeError(f"Timeout al iniciar {service}; consulta sus logs locales privados")

    def stop(self, service):
        entry = self.processes.pop(service, None)
        if entry:
            process, log = entry
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=15)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait(timeout=10)
            log.close()

    def setup(self):
        self.postgresql_version = self.sql("postgres", "SHOW server_version;")
        self.check(self.postgresql_version.startswith("17."), "Motor PostgreSQL 17 real")
        for service, database in self.databases.items():
            if not re.fullmatch(r"acis_validacion_(usuarios|operaciones)_[a-f0-9]{16}", database):
                raise RuntimeError("Nombre de base temporal no válido")
            # Solo se crea y se elimina el nombre aleatorio generado en esta instancia.
            self.sql("postgres", f'CREATE DATABASE "{database}" OWNER acis_{service};')
            self.created.add(database)
            self.sql("postgres", f'REVOKE CONNECT ON DATABASE "{database}" FROM PUBLIC; GRANT CONNECT ON DATABASE "{database}" TO acis_{service};')
        self.admin_email = f"admin-{self.run_id}@example.test"
        self.admin_password = secrets.token_urlsafe(24)
        self.env.update({
            "ACIS_USUARIOS_PORT": str(self.args.usuarios_port),
            "ACIS_OPERACIONES_PORT": str(self.args.operaciones_port),
            "ACIS_USUARIOS_API_URL": f"http://127.0.0.1:{self.args.usuarios_port}",
            "ACIS_USUARIOS_DB_URL": f"jdbc:postgresql://127.0.0.1:{self.args.db_port}/{self.databases['usuarios']}",
            "ACIS_OPERACIONES_DB_URL": f"jdbc:postgresql://127.0.0.1:{self.args.db_port}/{self.databases['operaciones']}",
            "ACIS_USUARIOS_DB_USER": "acis_usuarios",
            "ACIS_OPERACIONES_DB_USER": "acis_operaciones",
            "ACIS_ADMIN_NOMBRE": "Administrador de validación",
            "ACIS_ADMIN_CORREO": self.admin_email,
            "ACIS_ADMIN_CLAVE": self.admin_password,
        })
        self.start("usuarios")
        self.start("operaciones")
        for service, expected in (("usuarios", "1,2"), ("operaciones", "1,2,3,4")):
            versions = self.sql(self.databases[service], "SELECT string_agg(version, ',' ORDER BY installed_rank) FROM flyway_schema_history WHERE success AND version IS NOT NULL;")
            self.check(versions == expected, f"Migraciones {service}: {expected}")
        print("Preparación: PostgreSQL real, bases aisladas y migraciones V1–V4 correctas.", flush=True)

    def login(self, email, password):
        return self.api("usuarios", "POST", "/api/v1/auth/login", data={"correo": email, "clave": password})["tokenAcceso"]

    def register(self, name, role, admin):
        email = f"{name}-{self.run_id}@example.test"
        password = secrets.token_urlsafe(24)
        user = self.api("usuarios", "POST", "/api/v1/auth/registro", data={"nombre": name, "correo": email, "clave": password}, status=201)
        self.check(user["rol"] == "CLIENTE", f"Registro de {name} sin privilegios")
        if role != "CLIENTE":
            user = self.api("usuarios", "PUT", f"/api/v1/usuarios/{user['id']}/permisos", admin,
                            {"rol": role, "activo": True, "version": user["version"]})
        return user, self.login(email, password)

    def run_cycle(self):
        admin = self.login(self.admin_email, self.admin_password)
        _, planner = self.register("planificador", "PLANIFICADOR", admin)
        technician, tech = self.register("tecnico", "TECNICO", admin)
        client_user, client = self.register("cliente", "CLIENTE", admin)
        _, stranger = self.register("ajeno", "CLIENTE", admin)
        op = lambda method, path, token=planner, data=None, **kwargs: self.api("operaciones", method, "/api/v1/" + path, token, data, **kwargs)
        customer = op("POST", "clientes", data={"nombre": f"Comercio {self.run_id}", "horasLlegada": 4, "horasResolucion": 24}, status=201)
        customer = op("PUT", f"clientes/{customer['id']}/cuenta", data={"usuarioId": client_user["id"], "version": customer["version"]})
        local = op("POST", "locales", data={"clienteId": customer["id"], "nombre": "Sucursal de prueba", "direccion": "Prat 120", "latitud": -36.82, "longitud": -73.05}, status=201)
        equipment = op("POST", "equipos", data={"localId": local["id"], "nombre": "Refrigerador", "tipo": "Refrigeración", "ubicacion": "Sala", "esExterior": False}, status=201)
        tomorrow = (datetime.now(timezone.utc) + timedelta(days=1)).isoformat()
        data = {"equipoId": equipment["id"], "descripcion": "Revisar enfriamiento", "fechaProgramada": tomorrow, "tipo": "PREVENTIVA", "prioridad": "MEDIA"}
        order = op("POST", "ordenes", data=data, status=201)
        route = f"ordenes/{order['id']}"
        self.check(order["estado"] == "CREADA", "OT creada sin asignar")
        order = op("PUT", route + "/asignacion", data={"tecnicoId": technician["id"], "version": order["version"]})
        self.check(order["estado"] == "ASIGNADA", "OT asignada a técnico real")
        self.check(op("GET", route, tech)["id"] == order["id"], "Técnico consulta su asignación")
        self.check(op("GET", route, client)["id"] == order["id"], "Cliente consulta la OT vinculada")
        op("GET", route, stranger, status=404)
        op("GET", "clientes", tech, status=403)
        self.api("operaciones", "GET", "/api/v1/" + route, status=401)
        # Otra OT cubre postergar y rechazar sin modificar la visita principal.
        secondary = op("POST", "ordenes", data={**data, "tecnicoId": technician["id"]}, status=201)
        secondary_route = f"ordenes/{secondary['id']}"
        later = (datetime.now(timezone.utc) + timedelta(days=2)).isoformat()
        secondary = op("PUT", secondary_route + "/respuesta", tech, {"aceptar": False, "fechaProgramada": later, "version": secondary["version"]})
        self.check(secondary["estado"] == "ASIGNADA", "Postergación conserva la asignación")
        op("PUT", secondary_route + f"/rechazo?version={secondary['version']}", tech, status=204)
        op("GET", secondary_route, tech, status=404)
        secondary = op("GET", secondary_route)
        self.check(secondary["estado"] == "CREADA" and secondary["tecnicoId"] is None, "Rechazo devuelve la OT al planificador")
        op("DELETE", secondary_route + f"?version={secondary['version']}", status=204)
        order = op("PUT", route + "/respuesta", tech, {"aceptar": True, "version": order["version"]})
        order = op("PUT", route + "/visita", tech, {"latitud": -36.82, "longitud": -73.05, "version": order["version"]})
        self.check(order["estado"] == "EN_VISITA" and bool(order["checkIn"]), "Llegada con hora del servidor")
        order = op("PUT", route + "/informe", tech, {"diagnostico": "Filtro sucio", "actividad": "Limpieza y prueba", "materiales": "Filtro nuevo", "finalizar": False, "version": order["version"]})
        hidden = op("GET", route, client)
        self.check(hidden.get("diagnostico") is None and hidden.get("actividad") is None and hidden.get("materiales") is None, "Borrador privado frente al cliente")
        image = png_image()
        image_hash = hashlib.sha256(image).hexdigest()
        order = op("POST", route + f"/evidencias?version={order['version']}", tech, image, content_type="image/png", status=201)
        photos = op("GET", route + "/evidencias", tech)
        self.check(len(photos) == 1, "Foto guardada en la OT")
        photo_route = route + "/evidencias/" + photos[0]["id"]
        payload, headers = op("GET", photo_route, tech, binary=True)
        self.check(hashlib.sha256(payload).hexdigest() == image_hash, "Binario descargado idéntico al original")
        self.check(headers.get("Cache-Control") == "no-store", "Fotografía sin caché pública")
        op("GET", photo_route, client, status=404)
        op("GET", photo_route, stranger, status=404)
        self.api("operaciones", "GET", "/api/v1/" + photo_route, binary=True, status=401)
        # Errores no incrementan versión ni alteran los bytes en PostgreSQL.
        version = order["version"]
        op("POST", route + f"/evidencias?version={version - 1}", tech, image, content_type="image/png", status=409)
        op("POST", route + f"/evidencias?version={version}", tech, b"No es una imagen", content_type="image/png", status=400)
        op("DELETE", route + f"/evidencias/{uuid.uuid4()}?version={version}", tech, status=404)
        self.check(op("GET", route, tech)["version"] == version, "Rollback conserva versión tras conflictos y fotos inválidas")
        self.check(len(op("GET", route + "/evidencias", tech)) == 1, "Rollback conserva la foto existente")
        # Eliminar una segunda foto válida también confirma versión y persistencia.
        order = op("POST", route + f"/evidencias?version={version}", tech, image, content_type="image/png", status=201)
        added = [p for p in op("GET", route + "/evidencias", tech) if p["id"] != photos[0]["id"]][0]
        order = op("DELETE", route + f"/evidencias/{added['id']}?version={order['version']}", tech)
        self.check(len(op("GET", route + "/evidencias", tech)) == 1, "Eliminación de foto confirmada")
        sql_bytes = self.sql(self.databases["operaciones"], f"SELECT encode(contenido,'hex') FROM ordenes_fotos WHERE id='{photos[0]['id']}'::uuid;")
        self.check(bytes.fromhex(sql_bytes) == image, "BYTEA de PostgreSQL contiene la imagen original")
        print("Visita y fotografías: permisos, privacidad, versiones y rollback correctos.", flush=True)
        # Reinicio durante el borrador: el técnico debe recuperar todo el contenido.
        self.stop("operaciones"); self.stop("usuarios")
        self.start("usuarios"); self.start("operaciones")
        restored = op("GET", route, tech)
        self.check(restored["diagnostico"] == "Filtro sucio" and restored["materiales"] == "Filtro nuevo" and restored["version"] == order["version"], "Borrador y sesión conservados al reiniciar ambos JAR")
        payload, _ = op("GET", photo_route, tech, binary=True)
        self.check(hashlib.sha256(payload).hexdigest() == image_hash, "Foto conservada al reiniciar ambos JAR")
        order = op("PUT", route + "/informe", tech, {"diagnostico": "Filtro sucio", "actividad": "Limpieza y prueba", "materiales": "Filtro nuevo", "finalizar": True, "version": restored["version"]})
        self.check(order["estado"] == "PENDIENTE_CONFORMIDAD" and bool(order["checkOut"]), "Informe enviado con salida del servidor")
        self.check(op("GET", route, client)["diagnostico"] == "Filtro sucio", "Cliente recibe informe enviado")
        payload, _ = op("GET", photo_route, client, binary=True)
        self.check(hashlib.sha256(payload).hexdigest() == image_hash, "Cliente recibe fotografía del informe")
        op("POST", route + f"/evidencias?version={order['version']}", tech, image, content_type="image/png", status=409)
        order = op("PUT", route + "/revision", client, {"aprobar": False, "observacion": "Revisar ruido", "version": order["version"]})
        self.check(order["estado"] == "OBSERVADA", "Observación del cliente guardada")
        op("PUT", route + "/revision", client, {"aprobar": True, "version": order["version"]}, status=409)
        order = op("PUT", route + "/subsanacion", tech, {"respuesta": "Se ajustó la rejilla", "version": order["version"]})
        self.check(order["estado"] == "PENDIENTE_CONFORMIDAD", "Respuesta técnica devuelve el informe a revisión")
        order = op("PUT", route + "/revision", client, {"aprobar": True, "version": order["version"]})
        self.check(order["estado"] == "CERRADA" and bool(order["fechaConformidad"]), "Aprobación cierra con fecha del servidor")
        self.stop("operaciones"); self.start("operaciones")
        final = op("GET", route, client)
        self.check(final == order, "Orden cerrada completa conservada tras nuevo reinicio")
        payload, _ = op("GET", photo_route, client, binary=True)
        self.check(hashlib.sha256(payload).hexdigest() == image_hash, "Evidencia conservada después del cierre y reinicio")
        # Dependencia ausente y sesión revocada deben impedir acceso.
        self.stop("usuarios")
        op("GET", route, client, status=503)
        self.start("usuarios")
        self.api("usuarios", "POST", "/api/v1/auth/logout", client, status=204)
        op("GET", route, client, status=401)
        op("GET", photo_route, client, status=401)
        final_db = self.sql(self.databases["operaciones"], f"SELECT estado || '|' || (fecha_conformidad IS NOT NULL)::text FROM ordenes WHERE id='{order['id']}'::uuid;")
        self.check(final_db == "CERRADA|true", "Estado final y conformidad presentes en PostgreSQL")
        self.result = {"estado": "CERRADA", "version": order["version"], "fotografias": 1,
                       "foto_sha256": image_hash, "reinicios_usuarios": 2, "reinicios_operaciones": 2}
        print("Ciclo completo: informe, observación, respuesta, aprobación y persistencia correctos.", flush=True)

    def cleanup(self):
        errors = []
        for service in ("operaciones", "usuarios"):
            try:
                self.stop(service)
            except Exception:
                errors.append(f"No se pudo detener {service}")
        for database in sorted(self.created):
            try:
                if database not in self.databases.values() or not database.endswith(self.run_id):
                    raise RuntimeError("Base ajena a esta ejecución")
                self.sql("postgres", f'DROP DATABASE "{database}" WITH (FORCE);')
            except Exception:
                errors.append(f"No se pudo retirar la base temporal {database}")
        remaining = self.sql("postgres", f"SELECT count(*) FROM pg_database WHERE datname IN ('{self.databases['usuarios']}','{self.databases['operaciones']}');")
        self.check(not errors and remaining == "0", "Procesos propios detenidos y ambas bases temporales retiradas")
        return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--usuarios-port", type=int, default=19081)
    parser.add_argument("--operaciones-port", type=int, default=19082)
    parser.add_argument("--db-port", type=int, default=55432)
    parser.add_argument("--salida", type=Path, default=ROOT / "outputs/ciclo-postgresql.json")
    args = parser.parse_args()
    for port in (args.usuarios_port, args.operaciones_port):
        free_port(port)
    validation = Validation(args)
    started = datetime.now(timezone.utc).isoformat()
    failure = None
    try:
        validation.setup()
        validation.run_cycle()
    except Exception as error:
        # Los mensajes propios nunca incluyen tokens ni claves.
        failure = str(error) if isinstance(error, (AssertionError, RuntimeError)) else type(error).__name__
    finally:
        try:
            validation.cleanup()
        except Exception as error:
            failure = (failure + "; " if failure else "") + f"Limpieza incompleta: {error}"
    report = {"inicio_utc": started, "fin_utc": datetime.now(timezone.utc).isoformat(),
              "ejecucion": validation.run_id, "resultado": "APROBADO" if failure is None else "FALLO",
              "postgresql": getattr(validation, "postgresql_version", None), "perfil": "validacion-postgresql",
              "jar_sha256": validation.jar_hashes, "peticiones_http": validation.http_calls,
              "comprobaciones": validation.checks, "ciclo": getattr(validation, "result", None),
              "error": failure}
    args.salida.parent.mkdir(parents=True, exist_ok=True)
    args.salida.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"{report['resultado']}: {len(validation.checks)} comprobaciones, {validation.http_calls} peticiones HTTP.")
    print(f"Informe sin credenciales: {args.salida}")
    if failure:
        print(f"Motivo: {failure}")
        print(f"Logs privados de los servicios: {validation.logs}")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
