package com.example.redvecinalactiva;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Response;

/**
 * Sincronización con el servidor, siempre en un hilo secundario:
 * - syncPending: SUBE las acciones pendientes de la cola local (crear reporte,
 *   validar y cambiar estado), en el mismo orden en que ocurrieron.
 * - downloadReports: BAJA los reportes del servidor y los guarda en SQLite.
 */
public class SyncManager {

    public interface Listener {
        // Se llama en el hilo principal al terminar. "error" es null si no hubo problemas.
        void onFinished(int synced, int pending, String error);
    }

    public interface DownloadListener {
        void onFinished(int count, String error);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Gson GSON = new Gson();

    // Estado compartido, protegido con synchronized(SyncManager.class)
    private static boolean running = false;
    private static boolean rerun = false;
    private static final List<Listener> listeners = new ArrayList<>();

    // Pantallas que quieren enterarse cuando cambian los datos locales (por ejemplo, tras una
    // sincronización automática al volver el internet)
    private static final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();

    public static void agregarOyenteDeCambios(Runnable oyente) {
        if (!changeListeners.contains(oyente)) {
            changeListeners.add(oyente);
        }
    }

    public static void quitarOyenteDeCambios(Runnable oyente) {
        changeListeners.remove(oyente);
    }

    private static void notificarCambio() {
        for (Runnable oyente : changeListeners) {
            oyente.run();
        }
    }

    private static class QueueItem {
        long id;
        String action;
        String targetUuid;
        String payload;
    }

    private static class Result {
        int synced = 0;
        String error = null;
    }

    private SyncManager() {
    }

    // ---------------------------------------------------------------
    // SUBIR lo pendiente
    // ---------------------------------------------------------------

    public static void syncPending(Context context, Listener listener) {
        final Context app = context.getApplicationContext();

        synchronized (SyncManager.class) {
            if (listener != null) {
                listeners.add(listener);
            }
            if (running) {
                // Ya hay una sincronización en curso: se repite al terminar (por si llegó algo
                // nuevo a la cola) y este listener también recibirá el resultado.
                rerun = true;
                return;
            }
            running = true;
            rerun = false;
        }

        EXECUTOR.execute(() -> {
            Result result = new Result();
            List<Listener> toNotify;
            int pending;
            DatabaseHelper db = new DatabaseHelper(app);
            try {
                while (true) {
                    try {
                        procesarCola(db, result);
                    } catch (RuntimeException e) {
                        result.error = "Error inesperado al sincronizar: " + e.getMessage();
                    }
                    synchronized (SyncManager.class) {
                        if (rerun && result.error == null) {
                            rerun = false;
                            continue;
                        }
                        toNotify = new ArrayList<>(listeners);
                        listeners.clear();
                        running = false;
                        break;
                    }
                }
                pending = contarPendientes(db);
            } finally {
                db.close();
            }

            final int totalSynced = result.synced;
            final int totalPending = pending;
            final String error = result.error;
            final List<Listener> notify = toNotify;
            MAIN.post(() -> {
                for (Listener l : notify) {
                    l.onFinished(totalSynced, totalPending, error);
                }
                notificarCambio();
            });
        });
    }

    // Recorre la cola en orden y llena "result" con lo enviado y el motivo de cualquier falla.
    private static void procesarCola(DatabaseHelper db, Result result) {
        String token = db.getActiveToken();
        if (token == null) {
            result.error = "No hay sesión activa en este dispositivo. Cierra sesión y vuelve a entrar.";
            return;
        }

        for (QueueItem item : leerCola(db)) {
            // Si la foto ya no existe en el dispositivo, no hay nada que subir
            if (AppConstants.ACTION_UPLOAD_PHOTO.equals(item.action)) {
                String ruta = db.getPhotoPath(item.targetUuid);
                if (ruta == null || !new File(ruta).exists()) {
                    db.deleteQueueItem(item.id);
                    continue;
                }
            }

            Call<ReportResponse> call;
            try {
                call = construirLlamada(db, token, item);
            } catch (JsonParseException e) {
                db.deleteQueueItem(item.id); // el payload guardado está dañado
                continue;
            }
            if (call == null) {
                continue; // acción desconocida
            }

            try {
                Response<ReportResponse> response = call.execute();

                if (response.isSuccessful() && response.body() != null && response.body().success) {
                    aplicarExito(db, item, response.body());
                    db.deleteQueueItem(item.id);
                    result.synced++;
                } else if (response.code() == 401) {
                    result.error = "Tu sesión ya no es válida (por ejemplo, iniciaste sesión con la "
                            + "misma cuenta en otro lugar). Cierra sesión y vuelve a entrar.";
                    return;
                } else if (response.code() >= 500) {
                    result.error = "El servidor respondió con un error (código " + response.code()
                            + "). Revisa que Apache y MySQL estén encendidos y los archivos PHP.";
                    return;
                } else {
                    String motivo = leerMensajeJson(response);
                    if (motivo == null) {
                        // No es un rechazo del programa PHP: lo más probable es que falte el archivo
                        result.error = "El servidor respondió (código " + response.code()
                                + ") sin un JSON válido para la acción " + item.action
                                + ". Revisa que el archivo PHP exista con ese nombre en la carpeta api.";
                        return; // se queda en la cola para reintentar
                    }
                    // Rechazo real del servidor (JSON con mensaje): reintentar no sirve
                    aplicarRechazo(db, item);
                    db.deleteQueueItem(item.id);
                    if (result.error == null) {
                        result.error = "El servidor rechazó una acción (código " + response.code() + "): " + motivo;
                    }
                }
            } catch (IOException e) {
                result.error = "No se pudo conectar con el servidor. Revisa XAMPP, la IP en ApiConfig "
                        + "y que el celular y la PC estén en la misma red. Detalle: " + e.getMessage();
                return;
            } catch (JsonParseException e) {
                result.error = "El servidor respondió con un formato no válido. Revisa que los archivos PHP "
                        + "estén en UTF-8 sin BOM y que no impriman errores.";
                return;
            }
        }
    }

    // Devuelve el "message" del JSON de error del servidor, o null si la respuesta no es JSON
    private static String leerMensajeJson(Response<?> response) {
        try {
            if (response.errorBody() == null) {
                return null;
            }
            AuthResponse parsed = GSON.fromJson(response.errorBody().string(), AuthResponse.class);
            return parsed != null ? parsed.message : null;
        } catch (IOException | JsonParseException e) {
            return null;
        }
    }

    // Según la acción guardada en la cola, arma la petición HTTP correspondiente
    private static Call<ReportResponse> construirLlamada(DatabaseHelper db, String token, QueueItem item) {
        ApiService api = RetrofitClient.getApi();
        switch (item.action) {
            case AppConstants.ACTION_CREATE_REPORT:
                return api.createReport(token, GSON.fromJson(item.payload, ReportRequest.class));
            case AppConstants.ACTION_VALIDATE_REPORT:
                return api.validateReport(token, GSON.fromJson(item.payload, ValidationRequest.class));
            case AppConstants.ACTION_UPDATE_STATUS:
                return api.updateStatus(token, GSON.fromJson(item.payload, StatusRequest.class));
            case AppConstants.ACTION_UPLOAD_PHOTO: {
                // La foto se envía como multipart: un campo de texto (client_uuid) y el archivo
                File archivo = new File(db.getPhotoPath(item.targetUuid));
                RequestBody uuidParte = RequestBody.create(MediaType.parse("text/plain"), item.targetUuid);
                RequestBody archivoParte = RequestBody.create(MediaType.parse("image/jpeg"), archivo);
                MultipartBody.Part foto = MultipartBody.Part.createFormData("photo", archivo.getName(), archivoParte);
                return api.uploadPhoto(token, uuidParte, foto);
            }
            default:
                return null;
        }
    }

    // Qué hacer en SQLite cuando el servidor aceptó la acción
    private static void aplicarExito(DatabaseHelper db, QueueItem item, ReportResponse body) {
        boolean cambiaElReporte = AppConstants.ACTION_CREATE_REPORT.equals(item.action)
                || AppConstants.ACTION_UPDATE_STATUS.equals(item.action);
        if (cambiaElReporte && body.report != null) {
            db.markReportSynced(item.targetUuid, body.report.id);
        }
        if (AppConstants.ACTION_UPLOAD_PHOTO.equals(item.action)
                && body.report != null && body.report.photoUrl != null) {
            db.setPhotoUrl(item.targetUuid, body.report.photoUrl);
        }
        // Las validaciones no marcan nada extra: los contadores se refrescan al descargar
    }

    // Qué hacer en SQLite cuando el servidor rechazó la acción
    private static void aplicarRechazo(DatabaseHelper db, QueueItem item) {
        if (AppConstants.ACTION_CREATE_REPORT.equals(item.action)) {
            db.setSyncStatus(item.targetUuid, AppConstants.SYNC_ERROR);
        } else if (AppConstants.ACTION_UPDATE_STATUS.equals(item.action)) {
            // Se libera el reporte para que la próxima descarga restaure el estado real del servidor
            db.setSyncStatus(item.targetUuid, AppConstants.SYNC_SYNCED);
        }
    }

    // ---------------------------------------------------------------
    // BAJAR reportes del servidor
    // ---------------------------------------------------------------

    public static void downloadReports(Context context, DownloadListener listener) {
        final Context app = context.getApplicationContext();

        EXECUTOR.execute(() -> {
            int count = 0;
            String error = null;
            DatabaseHelper db = new DatabaseHelper(app);
            try {
                String token = db.getActiveToken();
                if (token == null) {
                    error = "No hay sesión activa en este dispositivo.";
                } else {
                    Response<ReportsListResponse> response =
                            RetrofitClient.getApi().listReports(token).execute();

                    if (response.isSuccessful() && response.body() != null
                            && response.body().success && response.body().reports != null) {
                        int myId = db.getActiveServerId();
                        boolean notificar = new PrefsManager(app).isNotificationsEnabled();
                        List<String[]> avisos = notificar ? new ArrayList<>() : null;

                        for (ReportsListResponse.ServerReport report : response.body().reports) {
                            if (guardarDelServidor(db, report, myId, avisos)) {
                                count++;
                            }
                        }

                        // Avisos sobre MIS reportes (cambio de estado o nuevas confirmaciones)
                        if (notificar) {
                            NotificationHelper.mostrarAvisos(app, avisos);
                        }
                    } else if (response.code() == 401) {
                        error = "Tu sesión ya no es válida. Cierra sesión y vuelve a entrar.";
                    } else {
                        error = "No se pudieron descargar los reportes (código " + response.code() + ").";
                    }
                }
            } catch (IOException e) {
                error = "No se pudo conectar con el servidor para descargar reportes.";
            } catch (RuntimeException e) {
                error = "Respuesta inesperada del servidor al descargar reportes.";
            } finally {
                db.close();
            }

            final int totalCount = count;
            final String finalError = error;
            MAIN.post(() -> {
                if (listener != null) {
                    listener.onFinished(totalCount, finalError);
                }
                notificarCambio();
            });
        });
    }

    // Guarda un reporte del servidor en SQLite. Devuelve false si se omitió.
    // Si "avisos" no es null, agrega ahí las novedades de los reportes del propio usuario.
    private static boolean guardarDelServidor(DatabaseHelper db, ReportsListResponse.ServerReport report,
                                              int myId, List<String[]> avisos) {
        // Si el reporte tiene cambios locales sin enviar, no se pisa con la versión del servidor
        String local = db.getSyncStatus(report.clientUuid);
        if (AppConstants.SYNC_PENDING.equals(local)) {
            return false;
        }

        // Estado anterior (solo de mis reportes) para detectar qué cambió
        ReportItem anterior = null;
        if (avisos != null && report.userId == myId) {
            anterior = leerLocal(db, report.clientUuid);
        }

        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_R_SERVER_ID, report.id);
        values.put(DatabaseHelper.COL_R_CLIENT_UUID, report.clientUuid);
        values.put(DatabaseHelper.COL_R_USER_ID, report.userId);
        values.put(DatabaseHelper.COL_R_CATEGORY, report.category);
        values.put(DatabaseHelper.COL_R_DESCRIPTION, report.description);
        values.put(DatabaseHelper.COL_R_REPORT_DATE, report.reportDate);
        values.put(DatabaseHelper.COL_R_LATITUDE, report.latitude);
        values.put(DatabaseHelper.COL_R_LONGITUDE, report.longitude);
        values.put(DatabaseHelper.COL_R_STATUS, report.status);
        values.put(DatabaseHelper.COL_R_USEFUL_COUNT, report.usefulCount);
        values.put(DatabaseHelper.COL_R_RESOLVED_COUNT, report.resolvedCount);
        values.put(DatabaseHelper.COL_R_SYNC_STATUS, AppConstants.SYNC_SYNCED);
        values.put(DatabaseHelper.COL_R_AUTHOR_NAME, report.author);
        values.put(DatabaseHelper.COL_R_PHOTO_URL, report.photoUrl);
        db.upsertReport(values);

        // Recuerda qué validó ya este usuario (aunque lo haya hecho desde otro dispositivo)
        if (myId > 0) {
            if (report.usefulByMe) {
                db.recordValidation(report.clientUuid, myId, AppConstants.VALIDATION_USEFUL);
            }
            if (report.resolvedByMe) {
                db.recordValidation(report.clientUuid, myId, AppConstants.VALIDATION_RESOLVED);
            }
        }

        // Novedades en mis reportes (no se avisa la primera vez que un reporte aparece en el celular)
        if (anterior != null) {
            String nombre = "\u00ab" + report.category + "\u00bb";
            if (anterior.status != null && !anterior.status.equals(report.status)) {
                avisos.add(new String[]{report.clientUuid + "-estado",
                        "Tu reporte cambió de estado",
                        "Tu reporte " + nombre + " ahora está " + report.status.replace('_', ' ') + "."});
            }
            if (report.usefulCount > anterior.usefulCount) {
                avisos.add(new String[]{report.clientUuid + "-util",
                        "Tu reporte fue confirmado",
                        "Un vecino confirmó que tu reporte " + nombre + " es útil."});
            }
            if (report.resolvedCount > anterior.resolvedCount) {
                avisos.add(new String[]{report.clientUuid + "-resuelto",
                        "Tu reporte podría estar resuelto",
                        "Un vecino indica que tu reporte " + nombre + " ya se resolvió."});
            }
        }
        return true;
    }

    private static ReportItem leerLocal(DatabaseHelper db, String clientUuid) {
        Cursor cursor = db.getReportByUuid(clientUuid);
        try {
            if (cursor.moveToFirst()) {
                return ReportItem.fromCursor(cursor);
            }
        } finally {
            cursor.close();
        }
        return null;
    }

    // ---------------------------------------------------------------
    // Utilidades
    // ---------------------------------------------------------------

    private static List<QueueItem> leerCola(DatabaseHelper db) {
        List<QueueItem> items = new ArrayList<>();
        Cursor cursor = db.getPendingSyncActions();
        try {
            while (cursor.moveToNext()) {
                QueueItem item = new QueueItem();
                item.id = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_Q_ID));
                item.action = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_Q_ACTION));
                item.targetUuid = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_Q_TARGET_UUID));
                item.payload = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_Q_PAYLOAD));
                items.add(item);
            }
        } finally {
            cursor.close();
        }
        return items;
    }

    private static int contarPendientes(DatabaseHelper db) {
        Cursor cursor = db.getPendingSyncActions();
        try {
            return cursor.getCount();
        } finally {
            cursor.close();
        }
    }
}