# Red Vecinal Activa

Aplicación móvil Android (Java) para que los vecinos reporten problemas de su comunidad
(baches, luminarias apagadas, basura acumulada, riesgos en la vía pública, accesibilidad),
los consulten, los validen entre sí y den seguimiento a su estado.

Proyecto final de **Programación Móvil**.

## Características

- Registro e inicio de sesión (contraseñas con hash; sesión con token).
- Creación de reportes con categoría, descripción, fecha, **ubicación GPS** y **foto opcional**.
- **Acelerómetro:** indica si el dispositivo está estable o en movimiento y avisa antes de guardar con una ubicación imprecisa.
- Consulta de reportes: todos, propios y **cercanos** (según el radio configurado), con filtros por categoría y estado.
- **Validación comunitaria** ("confirmar útil" / "ya se resolvió") y **cambio de estado** por el autor o un administrador.
- **Funciona sin internet:** todo se guarda en SQLite (versión 6) y se sincroniza automáticamente mediante una cola (`SyncManager` + `ConnectivityManager`) aislando los pendientes de cada usuario (`owner_id`).
- **Preferencias:** radio de consulta, categoría preferida, tema claro/oscuro y notificaciones.
- **Archivos:** fotos en almacenamiento privado de la app, comprimidas, con limpieza automática y manual.

## Arquitectura

```
App Android (Java)                          Servidor (XAMPP en la PC)
┌─────────────────────────┐   HTTP + JSON   ┌───────────────────────────┐
│ Pantallas (Activities)  │  (Retrofit)     │ Apache + PHP (API REST)   │
│ SQLite / Preferencias / │ ──────────────► │   ├─ auth (token)         │
│ Archivos / Sensores     │ ◄────────────── │   └─ endpoints *.php      │
│ Cola de sincronización  │                 │ MySQL (red_vecinal)       │
└─────────────────────────┘                 └───────────────────────────┘
```

La app **nunca** se conecta directamente a MySQL: solo habla con la API REST.

## Estructura del repositorio

```
RedVecinalActiva/
├── app/                      Código de la app Android (Java)
├── servidor/
│   ├── schema.sql            Base de datos MySQL (instalación nueva)
│   └── api/                  API REST en PHP
│       └── uploads/          Fotos subidas (se crea sola)
├── docs/                     Documento técnico y capturas
├── apk/                      APK listo para instalar
└── README.md
```

## Requisitos

| Componente | Versión |
|---|---|
| Android Studio | Reciente (se probó con la versión estable actual) |
| Dispositivo | Android 7.0 (API 24) o superior, o emulador |
| XAMPP | Con Apache, PHP y MySQL (MariaDB) |
| Navegador / Postman | Opcional, para probar la API |

Bibliotecas externas de la app: **Retrofit 2.11.0** (peticiones HTTP), **Gson** (conversor JSON, vía `converter-gson`)
y **OkHttp** (incluida con Retrofit). El resto son bibliotecas de AndroidX/Material.

## Instalación del servidor

1. Instala **XAMPP** y abre su panel de control. Inicia **Apache** y **MySQL**.
2. Copia la carpeta `servidor/api` dentro de `C:\xampp\htdocs\`, de modo que quede:
   `C:\xampp\htdocs\red_vecinal\api\`
   (es decir, copia el contenido de `servidor/api` a `C:\xampp\htdocs\red_vecinal\api`).
3. Abre `http://localhost/phpmyadmin`, entra a la pestaña **SQL**, pega el contenido de `servidor/schema.sql` y ejecútalo.
   Se crea la base `red_vecinal` con las tablas `users`, `sessions`, `reports` y `validations`.
4. Si tu MySQL tiene contraseña para `root`, edítala en `servidor/api/config.php` (por defecto XAMPP no tiene).
5. Comprueba que funcione: abre `http://localhost/red_vecinal/api/login.php`. Debe responder
   `{"success":false,"message":"Metodo no permitido"}`.

> Guarda los archivos `.php` en **UTF-8 sin BOM**.

### Crear un administrador

Registra la cuenta desde la app y ejecuta en phpMyAdmin:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'correo@ejemplo.com';
```

Después, esa cuenta debe cerrar sesión y volver a entrar.

## Instalación de la app

### Opción A: instalar el APK

1. Copia `apk/RedVecinalActiva-debug.apk` al dispositivo e instálalo (permite instalar apps de fuentes desconocidas si Android lo pide).
2. Abre la app. En la pantalla de **Iniciar sesión**, toca **Configurar servidor** y escribe la dirección del servidor:
   - **Emulador de Android Studio:** `10.0.2.2`
   - **Celular físico:** la IP de la PC en la red WiFi (en la PC, `ipconfig` → "Dirección IPv4", por ejemplo `192.168.1.38`).
3. Celular y PC deben estar en la **misma red**, y el firewall de Windows debe permitir **Apache** (red privada).

### Opción B: compilar desde Android Studio

1. Abre la carpeta del proyecto en Android Studio y espera la sincronización de Gradle.
2. Conecta un celular con depuración USB (o inicia un emulador) y pulsa **Run**.
3. Configura la dirección del servidor como se explica arriba.

También funciona por USB con `adb reverse tcp:80 tcp:80` y la dirección `localhost`.

## Uso rápido

1. **Registrarse** (o iniciar sesión) con nombre, correo y contraseña (mínimo 6 caracteres).
2. **Nuevo reporte comunitario:** elige categoría, describe el problema, espera la ubicación y, si quieres, agrega una foto. Guarda.
3. En la pantalla principal verás los reportes. Filtra por categoría/estado y cambia entre **Todos**, **Míos** y **Cercanos**.
4. Toca un reporte para ver el detalle, **confirmar** que es útil o que ya se resolvió, o **cambiar su estado** (autor o administrador).
5. En **Ajustes** configura el radio de consulta, la categoría preferida, el tema, las notificaciones y limpia fotos descargadas.

### Probar sin internet

Apaga el WiFi y los datos, crea un reporte (queda "Pendiente de enviar"), confirma o cambia estados. La cola guarda los cambios asociados al usuario activo (`owner_id`), de modo que si cambias de cuenta no se mezclan pendientes de otro usuario. Al volver el internet, la app sincroniza sola mediante `ConnectivityManager` y `SyncManager` (o al abrir la pantalla principal) y el contador de pendientes vuelve a 0.

## API REST (resumen)

Todas las rutas son relativas a `http://<servidor>/red_vecinal/api/`. Las rutas protegidas reciben el token en el encabezado `X-Auth-Token`.

| Método | Ruta | Descripción |
|---|---|---|
| POST | `register.php` | Registrar usuario |
| POST | `login.php` | Iniciar sesión |
| POST | `create_report.php` | Crear reporte (idempotente por `client_uuid`) |
| GET | `list_reports.php` | Listar reportes (filtros opcionales) |
| POST | `validate_report.php` | Confirmar "útil" o "resuelto" |
| POST | `update_status.php` | Cambiar estado (autor o administrador) |
| POST | `upload_photo.php` | Subir la foto de un reporte (multipart) |

El detalle completo está en `docs/` (Documento técnico).

## Limitaciones conocidas

- La comunicación usa **HTTP** (entorno local de desarrollo). En un despliegue real debe usarse HTTPS.
- Las notificaciones son **locales** (se generan al sincronizar); no son notificaciones push.
- Las fotos se sirven como archivos estáticos con un nombre imposible de adivinar (UUID); en un sistema real se servirían tras validar la sesión.
- El token de sesión se guarda en la base SQLite local del dispositivo (la contraseña nunca se guarda).

## Autoría

Proyecto académico — Programación Móvil.