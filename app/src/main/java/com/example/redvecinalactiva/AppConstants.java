package com.example.redvecinalactiva;

/** Valores compartidos por varias pantallas (así no se repiten ni se desincronizan). */
public class AppConstants {

    // Debe coincidir con la lista $CATEGORIAS de create_report.php
    public static final String[] CATEGORIAS = {
            "Bache", "Luminaria apagada", "Basura acumulada",
            "Riesgo en vía pública", "Accesibilidad"
    };

    public static final String[] ESTADOS = {"ABIERTO", "EN_PROCESO", "RESUELTO"};

    // Estados de sincronización de un reporte local (columna sync_status)
    public static final String SYNC_PENDING = "PENDING";
    public static final String SYNC_SYNCED = "SYNCED";
    public static final String SYNC_ERROR = "ERROR";

    // Acciones de la cola sync_queue
    public static final String ACTION_CREATE_REPORT = "CREATE_REPORT";
    public static final String ACTION_VALIDATE_REPORT = "VALIDATE_REPORT";
    public static final String ACTION_UPDATE_STATUS = "UPDATE_STATUS";
    public static final String ACTION_UPLOAD_PHOTO = "UPLOAD_PHOTO";

    // Tipos de validación comunitaria
    public static final String VALIDATION_USEFUL = "UTIL";
    public static final String VALIDATION_RESOLVED = "RESUELTO";

    public static final String ROLE_ADMIN = "ADMIN";

    private AppConstants() {
    }
}