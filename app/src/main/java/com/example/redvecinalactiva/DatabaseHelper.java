package com.example.redvecinalactiva;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "RedVecinalActiva.db";
    // v2: tabla validations. v3: columna author_name. v4: columna resolved_count. v5: columna photo_url.
    // v6: columna owner_id en sync_queue para separar acciones pendientes por usuario.
    // onUpgrade migra sin borrar datos (no se pierden reportes ni la cola pendiente).
    public static final int DATABASE_VERSION = 6;

    // Tabla users (sesión y perfil local)
    public static final String TABLE_USERS = "users";
    public static final String COL_U_ID = "id";
    public static final String COL_U_SERVER_ID = "server_id";
    public static final String COL_U_NAME = "name";
    public static final String COL_U_EMAIL = "email";
    public static final String COL_U_ROLE = "role";
    public static final String COL_U_TOKEN = "token";

    // Tabla reports (reportes propios, consultados y borradores locales)
    public static final String TABLE_REPORTS = "reports";
    public static final String COL_R_LOCAL_ID = "local_id";
    public static final String COL_R_SERVER_ID = "server_id";
    public static final String COL_R_CLIENT_UUID = "client_uuid";
    public static final String COL_R_USER_ID = "user_id";
    public static final String COL_R_CATEGORY = "category";
    public static final String COL_R_DESCRIPTION = "description";
    public static final String COL_R_REPORT_DATE = "report_date";
    public static final String COL_R_LATITUDE = "latitude";
    public static final String COL_R_LONGITUDE = "longitude";
    public static final String COL_R_PHOTO_PATH = "photo_path";
    public static final String COL_R_STATUS = "status";
    public static final String COL_R_USEFUL_COUNT = "useful_count";
    public static final String COL_R_SYNC_STATUS = "sync_status";
    public static final String COL_R_AUTHOR_NAME = "author_name";
    public static final String COL_R_RESOLVED_COUNT = "resolved_count";
    public static final String COL_R_PHOTO_URL = "photo_url"; // ruta de la foto en el servidor

    // Tabla validations (qué reportes ya validó cada usuario, para no repetir)
    public static final String TABLE_VALIDATIONS = "validations";
    public static final String COL_V_ID = "id";
    public static final String COL_V_REPORT_UUID = "report_uuid";
    public static final String COL_V_USER_ID = "user_id";
    public static final String COL_V_TYPE = "type"; // UTIL o RESUELTO

    // Tabla sync_queue (cola de sincronización cuando no hay internet)
    public static final String TABLE_SYNC_QUEUE = "sync_queue";
    public static final String COL_Q_ID = "id";
    public static final String COL_Q_ACTION = "action";
    public static final String COL_Q_TARGET_UUID = "target_uuid";
    public static final String COL_Q_PAYLOAD = "payload_json";
    public static final String COL_Q_CREATED_AT = "created_at";
    public static final String COL_Q_OWNER_ID = "owner_id"; // a qué usuario pertenece la acción

    private static final String SQL_CREATE_VALIDATIONS = "CREATE TABLE IF NOT EXISTS " + TABLE_VALIDATIONS + " ("
            + COL_V_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
            + COL_V_REPORT_UUID + " TEXT NOT NULL, "
            + COL_V_USER_ID + " INTEGER NOT NULL, "
            + COL_V_TYPE + " TEXT NOT NULL, "
            + "UNIQUE (" + COL_V_REPORT_UUID + ", " + COL_V_USER_ID + ", " + COL_V_TYPE + ")"
            + ")";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createUsers = "CREATE TABLE " + TABLE_USERS + " ("
                + COL_U_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_U_SERVER_ID + " INTEGER, "
                + COL_U_NAME + " TEXT NOT NULL, "
                + COL_U_EMAIL + " TEXT NOT NULL, "
                + COL_U_ROLE + " TEXT NOT NULL DEFAULT 'USER', "
                + COL_U_TOKEN + " TEXT"
                + ")";

        String createReports = "CREATE TABLE " + TABLE_REPORTS + " ("
                + COL_R_LOCAL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_R_SERVER_ID + " INTEGER, "
                + COL_R_CLIENT_UUID + " TEXT NOT NULL UNIQUE, "
                + COL_R_USER_ID + " INTEGER NOT NULL, "
                + COL_R_CATEGORY + " TEXT NOT NULL, "
                + COL_R_DESCRIPTION + " TEXT NOT NULL, "
                + COL_R_REPORT_DATE + " TEXT NOT NULL, "
                + COL_R_LATITUDE + " REAL NOT NULL, "
                + COL_R_LONGITUDE + " REAL NOT NULL, "
                + COL_R_PHOTO_PATH + " TEXT, "
                + COL_R_STATUS + " TEXT NOT NULL DEFAULT 'ABIERTO', "
                + COL_R_USEFUL_COUNT + " INTEGER NOT NULL DEFAULT 0, "
                + COL_R_SYNC_STATUS + " TEXT NOT NULL DEFAULT 'SYNCED', "
                + COL_R_AUTHOR_NAME + " TEXT, "
                + COL_R_RESOLVED_COUNT + " INTEGER NOT NULL DEFAULT 0, "
                + COL_R_PHOTO_URL + " TEXT"
                + ")";

        String createQueue = "CREATE TABLE " + TABLE_SYNC_QUEUE + " ("
                + COL_Q_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_Q_ACTION + " TEXT NOT NULL, "
                + COL_Q_TARGET_UUID + " TEXT NOT NULL, "
                + COL_Q_PAYLOAD + " TEXT NOT NULL, "
                + COL_Q_CREATED_AT + " TEXT NOT NULL, "
                + COL_Q_OWNER_ID + " INTEGER"
                + ")";

        db.execSQL(createUsers);
        db.execSQL(createReports);
        db.execSQL(SQL_CREATE_VALIDATIONS);
        db.execSQL(createQueue);
    }

    // Migraciones: cada versión agrega solo lo nuevo, sin borrar los datos existentes
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL(SQL_CREATE_VALIDATIONS);
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE " + TABLE_REPORTS + " ADD COLUMN " + COL_R_AUTHOR_NAME + " TEXT");
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE " + TABLE_REPORTS + " ADD COLUMN " + COL_R_RESOLVED_COUNT
                    + " INTEGER NOT NULL DEFAULT 0");
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE " + TABLE_REPORTS + " ADD COLUMN " + COL_R_PHOTO_URL + " TEXT");
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE " + TABLE_SYNC_QUEUE + " ADD COLUMN " + COL_Q_OWNER_ID + " INTEGER");
        }
    }

    // ---------------------------------------------------------------
    // Usuario activo (sesión local)
    // ---------------------------------------------------------------

    // Guarda el usuario que inició sesión (solo hay uno activo a la vez)
    public void saveActiveUser(int serverId, String name, String email, String role, String token) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(TABLE_USERS, null, null);
            ContentValues values = new ContentValues();
            values.put(COL_U_SERVER_ID, serverId);
            values.put(COL_U_NAME, name);
            values.put(COL_U_EMAIL, email);
            values.put(COL_U_ROLE, role);
            values.put(COL_U_TOKEN, token);
            db.insert(TABLE_USERS, null, values);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // Devuelve el token del usuario activo o null si no hay sesión
    public String getActiveToken() {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS, new String[]{COL_U_TOKEN},
                null, null, null, null, null, "1");
        String token = null;
        if (cursor.moveToFirst()) {
            token = cursor.getString(0);
        }
        cursor.close();
        return token;
    }

    // Devuelve el id (del servidor) del usuario activo, o -1 si no hay sesión
    public int getActiveServerId() {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS, new String[]{COL_U_SERVER_ID},
                null, null, null, null, null, "1");
        int id = -1;
        if (cursor.moveToFirst()) {
            id = cursor.getInt(0);
        }
        cursor.close();
        return id;
    }

    // Cierra sesión: borra el usuario local
    public void clearActiveUser() {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_USERS, null, null);
    }

    // ---------------------------------------------------------------
    // Reportes
    // ---------------------------------------------------------------

    // Inserta o actualiza un reporte en SQLite según su client_uuid
    public long upsertReport(ContentValues values) {
        SQLiteDatabase db = this.getWritableDatabase();
        String uuid = values.getAsString(COL_R_CLIENT_UUID);
        Cursor cursor = db.query(
                TABLE_REPORTS,
                new String[]{COL_R_LOCAL_ID},
                COL_R_CLIENT_UUID + " = ?",
                new String[]{uuid},
                null, null, null
        );
        long resultId;
        if (cursor.moveToFirst()) {
            resultId = cursor.getLong(0);
            db.update(TABLE_REPORTS, values, COL_R_LOCAL_ID + " = ?", new String[]{String.valueOf(resultId)});
        } else {
            resultId = db.insert(TABLE_REPORTS, null, values);
        }
        cursor.close();
        return resultId;
    }

    // Un reporte por su client_uuid (cerrar el Cursor al terminar)
    public Cursor getReportByUuid(String clientUuid) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_REPORTS, null,
                COL_R_CLIENT_UUID + " = ?", new String[]{clientUuid},
                null, null, null);
    }

    // Devuelve el sync_status local de un reporte, o null si no existe en el dispositivo
    public String getSyncStatus(String clientUuid) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_REPORTS, new String[]{COL_R_SYNC_STATUS},
                COL_R_CLIENT_UUID + " = ?", new String[]{clientUuid},
                null, null, null);
        String status = null;
        if (cursor.moveToFirst()) {
            status = cursor.getString(0);
        }
        cursor.close();
        return status;
    }

    // Cambia solo el sync_status de un reporte
    public int setSyncStatus(String clientUuid, String syncStatus) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_R_SYNC_STATUS, syncStatus);
        return db.update(TABLE_REPORTS, values, COL_R_CLIENT_UUID + " = ?", new String[]{clientUuid});
    }

    // Consulta con filtros opcionales de categoría y estado
    public Cursor getFilteredReports(String category, String status) {
        return getFilteredReports(category, status, -1);
    }

    // Igual que la anterior, pero con filtro opcional por autor (userId <= 0 = todos).
    // Quien llame debe cerrar el Cursor.
    public Cursor getFilteredReports(String category, String status, int userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        StringBuilder selection = new StringBuilder("1=1");
        java.util.ArrayList<String> args = new java.util.ArrayList<>();

        if (category != null && !category.equals("Todas")) {
            selection.append(" AND ").append(COL_R_CATEGORY).append(" = ?");
            args.add(category);
        }
        if (status != null && !status.equals("Todos")) {
            selection.append(" AND ").append(COL_R_STATUS).append(" = ?");
            args.add(status);
        }
        if (userId > 0) {
            selection.append(" AND ").append(COL_R_USER_ID).append(" = ?");
            args.add(String.valueOf(userId));
        }

        return db.query(
                TABLE_REPORTS,
                null,
                selection.toString(),
                args.toArray(new String[0]),
                null,
                null,
                COL_R_REPORT_DATE + " DESC, " + COL_R_LOCAL_ID + " DESC"
        );
    }

    // Reportes creados por un usuario (para la lista "mis reportes")
    public Cursor getReportsByUser(int userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_REPORTS, null,
                COL_R_USER_ID + " = ?", new String[]{String.valueOf(userId)},
                null, null, COL_R_LOCAL_ID + " DESC");
    }

    // Actualiza el estado de un reporte (ABIERTO, EN_PROCESO, RESUELTO) y su sync_status
    public int updateReportStatus(String clientUuid, String newStatus, String syncStatus) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_R_STATUS, newStatus);
        values.put(COL_R_SYNC_STATUS, syncStatus);
        return db.update(TABLE_REPORTS, values, COL_R_CLIENT_UUID + " = ?", new String[]{clientUuid});
    }

    // ---------------------------------------------------------------
    // Fotos
    // ---------------------------------------------------------------

    // Guarda (o borra, con null) la ruta de la foto de este reporte en el dispositivo
    public int setPhotoPath(String clientUuid, String path) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_R_PHOTO_PATH, path);
        return db.update(TABLE_REPORTS, values, COL_R_CLIENT_UUID + " = ?", new String[]{clientUuid});
    }

    // Guarda la ruta de la foto en el servidor
    public int setPhotoUrl(String clientUuid, String url) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_R_PHOTO_URL, url);
        return db.update(TABLE_REPORTS, values, COL_R_CLIENT_UUID + " = ?", new String[]{clientUuid});
    }

    // Ruta de la foto local de un reporte, o null si no tiene
    public String getPhotoPath(String clientUuid) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_REPORTS, new String[]{COL_R_PHOTO_PATH},
                COL_R_CLIENT_UUID + " = ?", new String[]{clientUuid},
                null, null, null);
        String path = null;
        if (cursor.moveToFirst()) {
            path = cursor.getString(0);
        }
        cursor.close();
        return path;
    }

    // Reportes que tienen foto guardada en el dispositivo.
    // Columnas, en orden: client_uuid, photo_path, user_id, status
    public Cursor getReportsWithLocalPhoto() {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_REPORTS,
                new String[]{COL_R_CLIENT_UUID, COL_R_PHOTO_PATH, COL_R_USER_ID, COL_R_STATUS},
                COL_R_PHOTO_PATH + " IS NOT NULL", null, null, null, null);
    }

    // ---------------------------------------------------------------
    // Validación comunitaria (una vez por usuario y tipo)
    // ---------------------------------------------------------------

    // Registra la validación del usuario y sube el contador visible.
    // Devuelve false si ese usuario ya la había hecho.
    public boolean addValidation(String reportUuid, int userId, String type) {
        if (!recordValidation(reportUuid, userId, type)) {
            return false;
        }
        if (AppConstants.VALIDATION_USEFUL.equals(type)) {
            incrementCounter(reportUuid, COL_R_USEFUL_COUNT);
        } else if (AppConstants.VALIDATION_RESOLVED.equals(type)) {
            incrementCounter(reportUuid, COL_R_RESOLVED_COUNT);
        }
        return true;
    }

    // Solo guarda "este usuario ya validó" (sin tocar contadores).
    // Se usa al descargar del servidor, que ya trae los contadores correctos.
    public boolean recordValidation(String reportUuid, int userId, String type) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_V_REPORT_UUID, reportUuid);
        values.put(COL_V_USER_ID, userId);
        values.put(COL_V_TYPE, type);
        long id = db.insertWithOnConflict(TABLE_VALIDATIONS, null, values,
                SQLiteDatabase.CONFLICT_IGNORE);
        return id != -1; // -1 = ya existía por el UNIQUE
    }

    // ¿Este usuario ya validó este reporte con ese tipo?
    public boolean hasValidated(String reportUuid, int userId, String type) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_VALIDATIONS, new String[]{COL_V_ID},
                COL_V_REPORT_UUID + " = ? AND " + COL_V_USER_ID + " = ? AND " + COL_V_TYPE + " = ?",
                new String[]{reportUuid, String.valueOf(userId), type},
                null, null, null);
        boolean exists = cursor.moveToFirst();
        cursor.close();
        return exists;
    }

    private void incrementCounter(String clientUuid, String column) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.execSQL(
                "UPDATE " + TABLE_REPORTS + " SET " + column + " = " + column + " + 1 WHERE " + COL_R_CLIENT_UUID + " = ?",
                new Object[]{clientUuid}
        );
    }

    // ---------------------------------------------------------------
    // Cola de sincronización
    // ---------------------------------------------------------------

    // Encola una acción pendiente para sincronizar cuando regrese internet.
    // Queda marcada con el usuario que la hizo.
    public long enqueueSyncAction(String action, String targetUuid, String payloadJson, String createdAt) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_Q_ACTION, action);
        values.put(COL_Q_TARGET_UUID, targetUuid);
        values.put(COL_Q_PAYLOAD, payloadJson);
        values.put(COL_Q_CREATED_AT, createdAt);
        int owner = getActiveServerId();
        if (owner > 0) {
            values.put(COL_Q_OWNER_ID, owner);
        }
        return db.insert(TABLE_SYNC_QUEUE, null, values);
    }

    // Pendientes del usuario activo (las de otras cuentas del mismo celular esperan su turno)
    public Cursor getPendingSyncActions() {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_SYNC_QUEUE, null,
                COL_Q_OWNER_ID + " = ? OR " + COL_Q_OWNER_ID + " IS NULL",
                new String[]{String.valueOf(getActiveServerId())},
                null, null, COL_Q_ID + " ASC");
    }

    // Marca reporte sincronizado tras recibir confirmación de la API
    public int markReportSynced(String clientUuid, int serverId) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_R_SERVER_ID, serverId);
        values.put(COL_R_SYNC_STATUS, AppConstants.SYNC_SYNCED);
        return db.update(TABLE_REPORTS, values, COL_R_CLIENT_UUID + " = ?", new String[]{clientUuid});
    }

    // Elimina tarea completada de la cola de sincronización
    public int deleteQueueItem(long queueId) {
        SQLiteDatabase db = this.getWritableDatabase();
        return db.delete(TABLE_SYNC_QUEUE, COL_Q_ID + " = ?", new String[]{String.valueOf(queueId)});
    }
}