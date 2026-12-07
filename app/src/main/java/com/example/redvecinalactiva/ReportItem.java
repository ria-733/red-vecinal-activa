package com.example.redvecinalactiva;

import android.database.Cursor;

/** Un reporte tal como se muestra en la lista y el detalle (leído de SQLite). */
public class ReportItem {

    public long localId;
    public String clientUuid;
    public int userId;
    public String category;
    public String description;
    public String reportDate;
    public double latitude;
    public double longitude;
    public String status;
    public int usefulCount;
    public int resolvedCount;
    public String syncStatus;
    public String authorName;
    public String photoPath; // archivo de la foto en este dispositivo (puede ser null)
    public String photoUrl;  // ruta de la foto en el servidor (puede ser null)

    // Distancia al usuario en km (solo se calcula en el modo "Cercanos"; -1 = no calculada)
    public double distanceKm = -1;

    public boolean tieneFoto() {
        return (photoPath != null && !photoPath.isEmpty()) || (photoUrl != null && !photoUrl.isEmpty());
    }

    // Convierte la fila actual del Cursor en un ReportItem
    public static ReportItem fromCursor(Cursor c) {
        ReportItem item = new ReportItem();
        item.localId = c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_LOCAL_ID));
        item.clientUuid = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_CLIENT_UUID));
        item.userId = c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_USER_ID));
        item.category = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_CATEGORY));
        item.description = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_DESCRIPTION));
        item.reportDate = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_REPORT_DATE));
        item.latitude = c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_LATITUDE));
        item.longitude = c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_LONGITUDE));
        item.status = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_STATUS));
        item.usefulCount = c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_USEFUL_COUNT));
        item.resolvedCount = c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_RESOLVED_COUNT));
        item.syncStatus = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_SYNC_STATUS));
        item.authorName = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_AUTHOR_NAME));
        item.photoPath = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_PHOTO_PATH));
        item.photoUrl = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_R_PHOTO_URL));
        return item;
    }
}