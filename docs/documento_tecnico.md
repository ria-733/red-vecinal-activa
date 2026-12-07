# Documento Técnico — Red Vecinal Activa

## 1. Descripción General del Sistema

**Red Vecinal Activa** es una aplicación móvil nativa para Android desarrollada en **Java**, respaldada por una **API REST en PHP** y una base de datos relacional **MySQL (MariaDB)** alojada en XAMPP. Su propósito es permitir que los ciudadanos reporten incidencias urbanas en su comunidad, las validen colectivamente y den seguimiento a su resolución, garantizando operación continua incluso sin conexión a internet (*Offline-First*).

---

## 2. Arquitectura del Sistema

El sistema implementa una arquitectura cliente-servidor desacoplada en tres capas:

1. **Capa de Presentación y Lógica Móvil (Android / Java):**
   - Gestiona la interfaz de usuario mediante `Activities` y `Adapters`.
   - Integra hardware del dispositivo: **GPS (`LocationManager` / `FusedLocationProvider`)**, **Acelerómetro (`SensorManager`)** y cámara/galería.
   - Administra almacenamiento local mediante **SQLite**, **SharedPreferences** y **almacenamiento interno privado** para fotografías comprimidas.
2. **Capa de Servicios (API REST en PHP / Apache):**
   - Expone endpoints JSON sobre HTTP.
   - Valida autenticación mediante tokens en el encabezado `X-Auth-Token`.
   - Aplica reglas de negocio, control de roles (`USER` / `ADMIN`) e idempotencia.
3. **Capa de Persistencia Remota (MySQL):**
   - Almacena usuarios, sesiones activas, reportes comunitarios y validaciones.

```
┌─────────────────────────────────────────┐
│          APP ANDROID (JAVA)             │
│  Activities ─► SyncManager ─► SQLite    │
│       │             │                   │
│   Sensores     ConnectivityManager      │
└───────┼─────────────┼───────────────────┘
        │             │ HTTP + JSON (Retrofit / OkHttp)
        ▼             ▼
┌─────────────────────────────────────────┐
│        SERVIDOR APACHE + PHP            │
│  auth.php (SHA-256 X-Auth-Token)        │
│  Endpoints REST (*.php)                 │
└─────────────────────┬───────────────────┘
                      │ PDO / SQL
                      ▼
┌─────────────────────────────────────────┐
│          MYSQL (red_vecinal)            │
│  users │ sessions │ reports │ validations│
└─────────────────────────────────────────┘
```

---

## 3. Modelo de Datos

### 3.1 Base de Datos Remota (MySQL — `red_vecinal`)

- **`users`**: Almacena los datos de registro (`id`, `name`, `email`, `password_hash`, `role` [`USER` | `ADMIN`], `created_at`). Las contraseñas se almacenan cifradas con `password_hash()` (bcrypt).
- **`sessions`**: Permite sesiones simultáneas en múltiples dispositivos (`id`, `user_id`, `token_hash`, `device_info`, `created_at`, `expires_at`). El token enviado por la app se convierte mediante **SHA-256** (64 caracteres hexadecimales) antes de consultarse en la base de datos.
- **`reports`**: Contiene los reportes ciudadanos (`id`, `client_uuid`, `user_id`, `category`, `description`, `latitude`, `longitude`, `photo_path`, `status` [`ABIERTO` | `EN_REVISION` | `RESUELTO`], `useful_count`, `resolved_count`, `created_at`). El campo `client_uuid` garantiza **idempotencia** para evitar duplicados durante reintentos de sincronización.
- **`validations`**: Registra votos comunitarios (`id`, `report_id`, `user_id`, `type` [`USEFUL` | `RESOLVED`], `created_at`), evitando que un mismo usuario valide dos veces el mismo aspecto de un reporte.

### 3.2 Base de Datos Local (SQLite — Versión 6)

La aplicación mantiene una réplica caché y una cola transaccional en SQLite:
- **`session_local`**: Guarda el `user_id`, nombre, correo, rol y token de la sesión activa en el dispositivo.
- **`reports_cache`**: Almacena los reportes descargados y los creados localmente en modo offline para consulta inmediata sin red.
- **`sync_queue`**: Cola de operaciones pendientes (`id`, `owner_id`, `action_type`, `payload_json`, `client_uuid`, `status`, `created_at`).
  - **Aislamiento por usuario (`owner_id`):** Cada tarea en cola está vinculada al ID del usuario que la generó. Si un usuario cierra sesión e inicia otro en el mismo teléfono, los pendientes del primer usuario no se ejecutan ni se muestran bajo la cuenta del segundo.

---

## 4. Mecanismo de Sincronización Offline-First

1. **Detección de Red (`ConnectivityManager`):**
   - `RedVecinalApp` registra un `NetworkCallback` global que monitorea cambios en la conectividad Wi-Fi o datos móviles.
2. **Orquestador (`SyncManager`):**
   - Cuando el dispositivo no tiene red, las acciones (`CREATE_REPORT`, `UPLOAD_PHOTO`, `VALIDATE_REPORT`, `UPDATE_STATUS`) se escriben en `sync_queue` y se reflejan de inmediato en la UI con la etiqueta *"Pendiente de enviar al servidor"*.
   - Al recuperarse la conexión a internet (o al abrir/reanudar `MainActivity`), `SyncManager` procesa secuencialmente los registros de `sync_queue` correspondientes al `owner_id` activo.
   - Si un reporte incluye fotografía, primero se sincroniza el registro textual (`create_report.php`) y posteriormente se sube el archivo binario (`upload_photo.php`).

---

## 5. Uso de Sensores y Hardware

- **Ubicación (GPS / Red):** Obtiene latitud y longitud para georreferenciar el incidente y calcular distancias en el filtro **Cercanos** mediante la fórmula de Haversine según el radio configurado en `SharedPreferences`.
- **Acelerómetro (`Sensor.TYPE_ACCELEROMETER`):** Calcula la magnitud de aceleración del dispositivo para determinar si está **estable** o **en movimiento**. Si el usuario intenta guardar un reporte mientras se desplaza o con baja precisión GPS, la app muestra una advertencia preventiva antes de registrar las coordenadas.
- **Almacenamiento de Archivos:** Las imágenes capturadas se redimensionan y comprimen en formato JPEG dentro del directorio privado (`getFilesDir()`) para optimizar el consumo de ancho de banda y espacio.

---

## 6. Especificación de la API REST

**URL Base:** `http://<IP_SERVIDOR>/red_vecinal/api/`  
**Autenticación:** Encabezado HTTP `X-Auth-Token: <token>` en endpoints protegidos.

| Endpoint | Método | Auth | Descripción |
| :--- | :---: | :---: | :--- |
| `register.php` | `POST` | No | Crea una cuenta nueva y devuelve token de sesión. |
| `login.php` | `POST` | No | Valida credenciales y genera un nuevo registro en `sessions`. |
| `create_report.php` | `POST` | Sí | Inserta un reporte nuevo (idempotente mediante `client_uuid`). |
| `list_reports.php` | `GET` | Sí | Devuelve el listado de reportes con filtros por categoría, estado y radio. |
| `validate_report.php` | `POST` | Sí | Registra confirmación de *útil* o *resuelto* e incrementa contadores. |
| `update_status.php` | `POST` | Sí | Actualiza el estado del reporte (permitido solo al autor o rol `ADMIN`). |
| `upload_photo.php` | `POST` | Sí | Recibe imagen vía `multipart/form-data`, la guarda en `uploads/` y actualiza `photo_path`. |

---

## 7. Casos de Prueba Verificados

1. **Sesiones Simultáneas Multi-dispositivo:** Se verificó el inicio de sesión concurrente desde un cliente externo (Postman) y un dispositivo físico Android (Xiaomi) con la misma cuenta, confirmando tokens SHA-256 independientes en la tabla `sessions` sin invalidación cruzada.
2. **Sincronización Automática Offline → Online:** Se creó un reporte con fotografía sin conexión Wi-Fi (incrementando el contador local a `2` pendientes) y, al restablecer el Wi-Fi, `SyncManager` sincronizó automáticamente ambos elementos con MySQL dejando el contador en `0`.
3. **Aislamiento de Cola por Usuario (`owner_id`):** Se comprobó que las operaciones encoladas offline pertenecen exclusivamente al `owner_id` autenticado al momento de crearlas.