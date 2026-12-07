package com.example.redvecinalactiva;

import android.app.Application;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;

/**
 * Se ejecuta una sola vez al iniciar la app, antes de cualquier pantalla:
 * - aplica el tema guardado (claro/oscuro) en TODAS las pantallas;
 * - crea el canal de notificaciones;
 * - sincroniza solo cuando vuelve la conexión a internet.
 */
public class RedVecinalApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();

        PrefsManager prefs = new PrefsManager(this);
        AppCompatDelegate.setDefaultNightMode(
                prefs.isDarkMode()
                        ? AppCompatDelegate.MODE_NIGHT_YES
                        : AppCompatDelegate.MODE_NIGHT_NO);

        NotificationHelper.createChannel(this);
        registrarSincronizacionAutomatica();
    }

    // Cuando Android avisa que hay red disponible, se envía lo pendiente y se descargan novedades
    private void registrarSincronizacionAutomatica() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return; // en versiones muy antiguas solo se sincroniza al abrir la pantalla principal
        }

        ConnectivityManager manager =
                (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) {
            return;
        }

        try {
            manager.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(@NonNull Network network) {
                    if (!new PrefsManager(RedVecinalApp.this).isLoggedIn()) {
                        return; // sin sesión no hay nada que sincronizar
                    }
                    SyncManager.syncPending(RedVecinalApp.this, (synced, pending, error) -> {
                        if (error == null) {
                            SyncManager.downloadReports(RedVecinalApp.this, null);
                        }
                    });
                }
            });
        } catch (RuntimeException e) {
            // Sin el permiso ACCESS_NETWORK_STATE no se registra; la app sigue funcionando normal
        }
    }
}