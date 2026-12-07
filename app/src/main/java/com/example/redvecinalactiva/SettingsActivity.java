package com.example.redvecinalactiva;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Preferencias del usuario (se guardan en SharedPreferences y persisten al reiniciar la app):
 * radio de consulta, categoría preferida, tema y notificaciones. También cierra la sesión.
 */
public class SettingsActivity extends AppCompatActivity {

    private PrefsManager prefsManager;
    private SeekBar sbRadio;
    private TextView tvRadio;
    private Spinner spCategoria;
    private SwitchCompat swTema;
    private SwitchCompat swNotificaciones;
    private TextView tvAlmacenamiento;

    private final List<String> categorias = new ArrayList<>();

    // Android 13+ pide permiso para mostrar notificaciones
    private final ActivityResultLauncher<String> permisoNotificaciones = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), concedido -> {
                if (!concedido) {
                    swNotificaciones.setChecked(false);
                    Toast.makeText(this, "Sin el permiso, las notificaciones quedan desactivadas",
                            Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootAjustes), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        prefsManager = new PrefsManager(this);

        TextView tvUsuario = findViewById(R.id.tvAjUsuario);
        tvRadio = findViewById(R.id.tvAjRadio);
        sbRadio = findViewById(R.id.sbRadio);
        spCategoria = findViewById(R.id.spAjCategoria);
        swTema = findViewById(R.id.swTema);
        swNotificaciones = findViewById(R.id.swNotificaciones);
        Button btnGuardar = findViewById(R.id.btnGuardarAjustes);
        Button btnCerrarSesion = findViewById(R.id.btnCerrarSesion);
        Button btnCancelar = findViewById(R.id.btnCancelarAjustes);
        tvAlmacenamiento = findViewById(R.id.tvAlmacenamiento);
        Button btnLimpiarFotos = findViewById(R.id.btnLimpiarFotos);

        tvUsuario.setText("Sesión de: " + prefsManager.getUserName());

        // Radio: de 1 a 20 km (progreso 0 a 19)
        int progreso = Math.round(prefsManager.getSearchRadiusKm()) - 1;
        sbRadio.setProgress(Math.max(0, Math.min(19, progreso)));
        actualizarTextoRadio();
        sbRadio.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                actualizarTextoRadio();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        // Categoría preferida
        categorias.add("Todas");
        categorias.addAll(Arrays.asList(AppConstants.CATEGORIAS));
        spCategoria.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, categorias));
        int posicion = categorias.indexOf(prefsManager.getPreferredCategory());
        if (posicion >= 0) {
            spCategoria.setSelection(posicion);
        }

        // Tema y notificaciones
        swTema.setChecked(prefsManager.isDarkMode());
        swNotificaciones.setChecked(prefsManager.isNotificationsEnabled());
        swNotificaciones.setOnCheckedChangeListener((boton, activado) -> {
            if (activado && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        });

        btnGuardar.setOnClickListener(v -> guardar());
        btnCerrarSesion.setOnClickListener(v -> confirmarCierreDeSesion());
        btnCancelar.setOnClickListener(v -> finish());
        btnLimpiarFotos.setOnClickListener(v -> limpiarFotos());
        actualizarAlmacenamiento();
    }

    // Muestra cuántas fotos hay guardadas en el dispositivo y cuánto ocupan
    private void actualizarAlmacenamiento() {
        long[] datos = PhotoManager.estadisticas(this);
        tvAlmacenamiento.setText("Fotos guardadas en este dispositivo: " + datos[0]
                + " (" + PhotoManager.formatearTamano(datos[1]) + ")");
    }

    // Borra las fotos descargadas de otros usuarios y los archivos huérfanos. Las propias no se tocan.
    private void limpiarFotos() {
        new Thread(() -> {
            long[] resultado = PhotoManager.limpiar(getApplicationContext(), true);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(this, "Se borraron " + resultado[0] + " archivo(s) y se liberaron "
                        + PhotoManager.formatearTamano(resultado[1]), Toast.LENGTH_LONG).show();
                actualizarAlmacenamiento();
            });
        }).start();
    }

    private void actualizarTextoRadio() {
        tvRadio.setText("Radio de consulta: " + (sbRadio.getProgress() + 1) + " km");
    }

    private void guardar() {
        float radioKm = sbRadio.getProgress() + 1;
        prefsManager.saveSettings(radioKm,
                (String) spCategoria.getSelectedItem(),
                swTema.isChecked(),
                swNotificaciones.isChecked());

        // El tema se aplica de inmediato en toda la app
        AppCompatDelegate.setDefaultNightMode(
                swTema.isChecked()
                        ? AppCompatDelegate.MODE_NIGHT_YES
                        : AppCompatDelegate.MODE_NIGHT_NO);

        Toast.makeText(this, "Ajustes guardados", Toast.LENGTH_SHORT).show();
        finish();
    }

    // Avisa si hay acciones sin enviar: al cerrar sesión se quedarían guardadas en el celular
    private void confirmarCierreDeSesion() {
        int pendientes;
        DatabaseHelper db = new DatabaseHelper(this);
        Cursor cola = db.getPendingSyncActions();
        try {
            pendientes = cola.getCount();
        } finally {
            cola.close();
            db.close();
        }

        String mensaje = pendientes > 0
                ? "Tienes " + pendientes + " acción(es) sin enviar al servidor. Conéctate a internet y "
                  + "abre la pantalla principal para enviarlas antes de cerrar sesión."
                : "¿Quieres cerrar tu sesión?";

        new AlertDialog.Builder(this)
                .setTitle("Cerrar sesión")
                .setMessage(mensaje)
                .setPositiveButton(pendientes > 0 ? "Cerrar de todos modos" : "Cerrar sesión",
                        (dialog, which) -> cerrarSesion())
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void cerrarSesion() {
        SessionHelper.endSession(this);
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}