package com.example.redvecinalactiva;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.Gson;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Detalle de un reporte. Desde aquí se puede:
 * - confirmar que es útil o que ya se resolvió (cualquier usuario menos el autor);
 * - cambiar el estado (solo el autor o un administrador).
 * Todo se guarda primero en SQLite y se envía al servidor por la cola de sincronización.
 */
public class ReportDetailActivity extends AppCompatActivity {

    public static final String EXTRA_CLIENT_UUID = "client_uuid";

    private DatabaseHelper databaseHelper;
    private PrefsManager prefsManager;
    private String clientUuid;
    private ReportItem item;

    private TextView tvCategoria;
    private TextView tvEstado;
    private TextView tvDescripcion;
    private TextView tvMeta;
    private TextView tvUbicacion;
    private TextView tvValidaciones;
    private TextView tvSync;
    private ImageView ivFoto;
    private TextView tvFotoEstado;
    private boolean descargaIntentada = false; // la foto se intenta bajar una vez por pantalla
    private Button btnUtil;
    private Button btnResuelto;
    private Button btnCambiarEstado;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_detail);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootDetalle), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        clientUuid = getIntent().getStringExtra(EXTRA_CLIENT_UUID);
        if (clientUuid == null) {
            finish();
            return;
        }

        databaseHelper = new DatabaseHelper(this);
        prefsManager = new PrefsManager(this);

        tvCategoria = findViewById(R.id.tvDetCategoria);
        tvEstado = findViewById(R.id.tvDetEstado);
        tvDescripcion = findViewById(R.id.tvDetDescripcion);
        tvMeta = findViewById(R.id.tvDetMeta);
        tvUbicacion = findViewById(R.id.tvDetUbicacion);
        tvValidaciones = findViewById(R.id.tvDetValidaciones);
        tvSync = findViewById(R.id.tvDetSync);
        ivFoto = findViewById(R.id.ivDetFoto);
        tvFotoEstado = findViewById(R.id.tvDetFotoEstado);
        btnUtil = findViewById(R.id.btnUtil);
        btnResuelto = findViewById(R.id.btnResuelto);
        btnCambiarEstado = findViewById(R.id.btnCambiarEstado);

        btnUtil.setOnClickListener(v -> validar(AppConstants.VALIDATION_USEFUL));
        btnResuelto.setOnClickListener(v -> validar(AppConstants.VALIDATION_RESOLVED));
        btnCambiarEstado.setOnClickListener(v -> mostrarDialogoEstado());
        findViewById(R.id.btnMapa).setOnClickListener(v -> abrirMapa());
        findViewById(R.id.btnVolver).setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (databaseHelper != null) {
            cargar();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (databaseHelper != null) {
            databaseHelper.close();
        }
    }

    // Lee el reporte de SQLite y lo pinta en pantalla
    private void cargar() {
        item = null;
        Cursor cursor = databaseHelper.getReportByUuid(clientUuid);
        try {
            if (cursor.moveToFirst()) {
                item = ReportItem.fromCursor(cursor);
            }
        } finally {
            cursor.close();
        }

        if (item == null) {
            Toast.makeText(this, "No se encontró el reporte", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        pintar();
    }

    private void pintar() {
        int myId = prefsManager.getUserId();
        boolean esAutor = item.userId == myId;
        boolean esAdmin = AppConstants.ROLE_ADMIN.equals(prefsManager.getUserRole());

        tvCategoria.setText(item.category);
        tvEstado.setText("Estado: " + item.status);
        tvEstado.setTextColor(ReportAdapter.colorDeEstado(item.status));
        tvDescripcion.setText(item.description);

        String autor = esAutor ? "ti"
                : (item.authorName != null && !item.authorName.isEmpty() ? item.authorName : "un vecino");
        tvMeta.setText("Reportado por " + autor + " el " + item.reportDate);
        tvUbicacion.setText(String.format(Locale.US, "Ubicación: %.6f, %.6f",
                item.latitude, item.longitude));
        tvValidaciones.setText(item.usefulCount + " vecino(s) lo confirmaron como útil\n"
                + item.resolvedCount + " vecino(s) indican que ya se resolvió");

        if (AppConstants.SYNC_PENDING.equals(item.syncStatus)) {
            tvSync.setText("Hay cambios pendientes de enviar al servidor");
            tvSync.setVisibility(View.VISIBLE);
        } else if (AppConstants.SYNC_ERROR.equals(item.syncStatus)) {
            tvSync.setText("El servidor rechazó este reporte");
            tvSync.setVisibility(View.VISIBLE);
        } else {
            tvSync.setVisibility(View.GONE);
        }

        // La validación es comunitaria: el autor no valida su propio reporte
        configurarBotonValidacion(btnUtil, esAutor, myId, AppConstants.VALIDATION_USEFUL,
                "Confirmar que es útil", "Ya lo confirmaste como útil");
        configurarBotonValidacion(btnResuelto, esAutor, myId, AppConstants.VALIDATION_RESOLVED,
                "Confirmar que ya se resolvió", "Ya confirmaste que se resolvió");

        // Solo el autor o un administrador cambian el estado
        btnCambiarEstado.setVisibility(esAutor || esAdmin ? View.VISIBLE : View.GONE);

        mostrarFoto();
    }

    // Muestra la foto: primero la que ya está en el dispositivo; si no, la descarga del servidor
    private void mostrarFoto() {
        if (item.photoPath != null) {
            File local = new File(item.photoPath);
            if (local.exists()) {
                Bitmap imagen = PhotoManager.cargarReducida(local, 1024);
                if (imagen != null) {
                    ivFoto.setImageBitmap(imagen);
                    ivFoto.setVisibility(View.VISIBLE);
                    tvFotoEstado.setVisibility(View.GONE);
                    return;
                }
            }
        }

        if (item.photoUrl != null && !item.photoUrl.isEmpty() && !descargaIntentada) {
            descargaIntentada = true;
            tvFotoEstado.setText("Descargando foto...");
            tvFotoEstado.setVisibility(View.VISIBLE);
            PhotoManager.descargarFoto(this, item.photoUrl, item.clientUuid, archivo -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (archivo != null) {
                    cargar(); // vuelve a leer SQLite y ya encuentra la foto
                } else {
                    tvFotoEstado.setText("No se pudo descargar la foto. Revisa tu conexión.");
                }
            });
            return;
        }

        if (!descargaIntentada) {
            ivFoto.setVisibility(View.GONE);
            tvFotoEstado.setVisibility(View.GONE);
        }
    }

    private void configurarBotonValidacion(Button button, boolean esAutor, int myId, String type,
                                           String textoNormal, String textoHecho) {
        if (esAutor) {
            button.setVisibility(View.GONE);
            return;
        }
        button.setVisibility(View.VISIBLE);
        boolean yaValido = databaseHelper.hasValidated(clientUuid, myId, type);
        button.setEnabled(!yaValido);
        button.setText(yaValido ? textoHecho : textoNormal);
    }

    // ---------------------------------------------------------------
    // Acciones (se guardan en SQLite y se encolan para sincronizar)
    // ---------------------------------------------------------------

    private void validar(String type) {
        int myId = prefsManager.getUserId();

        if (!databaseHelper.addValidation(clientUuid, myId, type)) {
            Toast.makeText(this, "Ya habías confirmado este reporte", Toast.LENGTH_SHORT).show();
            return;
        }

        databaseHelper.enqueueSyncAction(AppConstants.ACTION_VALIDATE_REPORT, clientUuid,
                new Gson().toJson(new ValidationRequest(clientUuid, type)), ahora());
        Toast.makeText(this, "Confirmación guardada", Toast.LENGTH_SHORT).show();
        cargar();
        sincronizar();
    }

    private void mostrarDialogoEstado() {
        new AlertDialog.Builder(this)
                .setTitle("Cambiar estado")
                .setItems(AppConstants.ESTADOS, (dialog, which) ->
                        cambiarEstado(AppConstants.ESTADOS[which]))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void cambiarEstado(String nuevoEstado) {
        if (nuevoEstado.equals(item.status)) {
            return;
        }

        // PENDING protege el cambio local para que una descarga no lo pise antes de enviarlo
        databaseHelper.updateReportStatus(clientUuid, nuevoEstado, AppConstants.SYNC_PENDING);
        databaseHelper.enqueueSyncAction(AppConstants.ACTION_UPDATE_STATUS, clientUuid,
                new Gson().toJson(new StatusRequest(clientUuid, nuevoEstado)), ahora());
        Toast.makeText(this, "Estado actualizado", Toast.LENGTH_SHORT).show();
        cargar();
        sincronizar();
    }

    private void sincronizar() {
        SyncManager.syncPending(this, (synced, pending, error) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            }
            cargar(); // refresca la etiqueta de "pendiente de enviar"
        });
    }

    // Abre la ubicación del reporte en la app de mapas del dispositivo
    private void abrirMapa() {
        String coordenadas = String.format(Locale.US, "%.6f,%.6f", item.latitude, item.longitude);
        Uri uri = Uri.parse("geo:" + coordenadas + "?q=" + coordenadas + "(" + Uri.encode(item.category) + ")");
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No hay una app de mapas instalada", Toast.LENGTH_SHORT).show();
        }
    }

    private String ahora() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
    }
}