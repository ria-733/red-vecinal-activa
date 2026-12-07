package com.example.redvecinalactiva;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import java.util.List;

/** Notificaciones locales sobre los reportes del usuario. */
public class NotificationHelper {

    public static final String CHANNEL_ID = "reportes";

    private NotificationHelper() {
    }

    // Desde Android 8 las notificaciones necesitan un "canal"
    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Novedades de tus reportes", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Avisos cuando tu reporte cambia de estado o recibe confirmaciones");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    // Desde Android 13 hay que tener el permiso POST_NOTIFICATIONS
    public static boolean puedeNotificar(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    // Cada aviso es {clave, título, texto}. La clave evita duplicados: repetir la clave actualiza el aviso.
    @SuppressLint("MissingPermission") // el permiso se comprueba en puedeNotificar()
    public static void mostrarAvisos(Context context, List<String[]> avisos) {
        if (avisos == null || avisos.isEmpty() || !puedeNotificar(context)) {
            return;
        }

        Intent intent = new Intent(context, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        for (String[] aviso : avisos) {
            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(aviso[1])
                    .setContentText(aviso[2])
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(aviso[2]))
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true);
            NotificationManagerCompat.from(context).notify(aviso[0].hashCode(), builder.build());
        }
    }
}