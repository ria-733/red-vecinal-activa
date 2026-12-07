package com.example.redvecinalactiva;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.Gson;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;

/**
 * Pantalla para crear un reporte.
 * - GPS: captura la ubicación (con permiso del usuario).
 * - Acelerómetro: indica si el dispositivo está estable o en movimiento.
 * - Foto opcional: cámara del sistema o galería, guardada en la carpeta privada de la app.
 * - El reporte se guarda primero en SQLite y luego se sincroniza con el servidor.
 */
public class NuevoReporteActivity extends AppCompatActivity {

    private static final String STATE_UUID = "report_uuid";

    // Qué tanto debe moverse el teléfono (m/s²) para considerarlo "en movimiento"
    private static final float UMBRAL_MOVIMIENTO = 0.6f;

    private PrefsManager prefsManager;
    private DatabaseHelper databaseHelper;

    private Spinner spCategoria;
    private EditText etDescripcion;
    private TextView tvUbicacion;
    private TextView tvSensor;
    private TextView tvFotoInfo;
    private ImageView ivFoto;
    private Button btnQuitarFoto;

    private LocationManager locationManager;
    private Location ubicacionActual;

    private SensorManager sensorManager;
    private Sensor acelerometro;
    private float movimientoSuavizado = 0f;
    private boolean enMovimiento = false;

    // El UUID se genera al abrir la pantalla: la foto se llama igual que el reporte
    private String reportUuid;
    private File fotoFile;
    private boolean procesandoFoto = false;
    private boolean guardado = false;

    // Pide el permiso de ubicación en tiempo de ejecución
    private final ActivityResultLauncher<String> permisoLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), concedido -> {
                if (concedido) {
                    iniciarGps();
                } else {
                    tvUbicacion.setText("Sin permiso de ubicación. Para crear un reporte necesitas "
                            + "permitirla (puedes activarla en los ajustes del sistema).");
                }
            });

    // Abre la cámara del sistema y le pide que guarde la foto en nuestro archivo
    private final ActivityResultLauncher<Uri> camaraLauncher = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), exito -> {
                if (exito) {
                    procesarFoto(() -> PhotoManager.comprimir(fotoFile));
                } else {
                    eliminarFoto(); // el usuario canceló
                }
            });

    // Selector de fotos del sistema: no requiere ningún permiso de almacenamiento
    private final ActivityResultLauncher<PickVisualMediaRequest> galeriaLauncher = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    procesarFoto(() -> PhotoManager.guardarDesdeUri(this, uri, fotoFile));
                }
            });

    private final LocationListener locationListener = new LocationListener() {
        @Override
        public void onLocationChanged(@NonNull Location location) {
            aceptarUbicacion(location);
        }

        @Override
        public void onProviderEnabled(@NonNull String provider) {
        }

        @Override
        public void onProviderDisabled(@NonNull String provider) {
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onStatusChanged(String provider, int status, Bundle extras) {
        }
    };

    private final SensorEventListener sensorListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent event) {
            float x = event.values[0];
            float y = event.values[1];
            float z = event.values[2];

            // En reposo la magnitud es ~9.81 (gravedad). Cualquier diferencia indica movimiento.
            float magnitud = (float) Math.sqrt(x * x + y * y + z * z);
            float diferencia = Math.abs(magnitud - SensorManager.GRAVITY_EARTH);

            // Suavizado para que un pequeño temblor no cambie el estado constantemente
            movimientoSuavizado = movimientoSuavizado * 0.8f + diferencia * 0.2f;

            boolean ahoraEnMovimiento = movimientoSuavizado > UMBRAL_MOVIMIENTO;
            if (ahoraEnMovimiento != enMovimiento) {
                enMovimiento = ahoraEnMovimiento;
                mostrarEstadoSensor();
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nuevo_reporte);

        // Respeta las barras del sistema y deja que el teclado empuje el contenido
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootNuevoReporte), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        prefsManager = new PrefsManager(this);
        databaseHelper = new DatabaseHelper(this);
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        acelerometro = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);

        spCategoria = findViewById(R.id.spCategoria);
        etDescripcion = findViewById(R.id.etDescripcion);
        tvUbicacion = findViewById(R.id.tvUbicacion);
        tvSensor = findViewById(R.id.tvSensor);
        tvFotoInfo = findViewById(R.id.tvFotoInfo);
        ivFoto = findViewById(R.id.ivFoto);
        btnQuitarFoto = findViewById(R.id.btnQuitarFoto);
        Button btnUbicacion = findViewById(R.id.btnUbicacion);
        Button btnTomarFoto = findViewById(R.id.btnTomarFoto);
        Button btnGaleria = findViewById(R.id.btnGaleria);

        spCategoria.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, AppConstants.CATEGORIAS));

        // Si Android recreó la pantalla (por ejemplo, mientras estaba la cámara), se conserva el UUID
        reportUuid = savedInstanceState != null
                ? savedInstanceState.getString(STATE_UUID) : null;
        if (reportUuid == null) {
            reportUuid = UUID.randomUUID().toString();
        }
        fotoFile = PhotoManager.archivoDeReporte(this, reportUuid);
        if (fotoFile.exists() && fotoFile.length() > 0) {
            mostrarFoto();
        }

        btnUbicacion.setOnClickListener(v -> verificarPermisoUbicacion());
        btnTomarFoto.setOnClickListener(v -> abrirCamara());
        btnGaleria.setOnClickListener(v -> abrirGaleria());
        btnQuitarFoto.setOnClickListener(v -> eliminarFoto());
        findViewById(R.id.btnGuardar).setOnClickListener(v -> intentarGuardar());
        findViewById(R.id.btnCancelar).setOnClickListener(v -> finish());

        verificarPermisoUbicacion();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_UUID, reportUuid);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (acelerometro != null) {
            sensorManager.registerListener(sensorListener, acelerometro, SensorManager.SENSOR_DELAY_UI);
        }
        mostrarEstadoSensor();

        // Si ya tenía permiso, se reanuda el GPS (se detiene en onPause para ahorrar batería)
        if (tienePermisoUbicacion()) {
            iniciarGps();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(sensorListener);
        detenerGps();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Si el usuario salió sin guardar, la foto no sirve: se borra
        if (isFinishing() && !guardado && fotoFile != null && fotoFile.exists()) {
            fotoFile.delete();
        }
        databaseHelper.close();
    }

    // ---------------------------------------------------------------
    // Foto
    // ---------------------------------------------------------------

    private void abrirCamara() {
        if (procesandoFoto) {
            return;
        }
        try {
            // La cámara del sistema escribe directamente en nuestro archivo privado
            camaraLauncher.launch(PhotoManager.uriParaCamara(this, fotoFile));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No hay una app de cámara en este dispositivo", Toast.LENGTH_LONG).show();
        }
    }

    private void abrirGaleria() {
        if (procesandoFoto) {
            return;
        }
        galeriaLauncher.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    // La compresión se hace en un hilo aparte para no congelar la pantalla
    private void procesarFoto(Callable<Boolean> trabajo) {
        procesandoFoto = true;
        tvFotoInfo.setText("Procesando foto...");

        new Thread(() -> {
            boolean ok;
            try {
                ok = trabajo.call();
            } catch (Exception e) {
                ok = false;
            }
            final boolean resultado = ok;
            runOnUiThread(() -> {
                procesandoFoto = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (resultado) {
                    mostrarFoto();
                } else {
                    eliminarFoto();
                    Toast.makeText(this, "No se pudo procesar la foto", Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    private void mostrarFoto() {
        Bitmap vista = PhotoManager.cargarReducida(fotoFile, 800);
        if (vista == null) {
            eliminarFoto();
            return;
        }
        ivFoto.setImageBitmap(vista);
        ivFoto.setVisibility(View.VISIBLE);
        btnQuitarFoto.setVisibility(View.VISIBLE);
        tvFotoInfo.setText("Foto lista (" + PhotoManager.formatearTamano(fotoFile.length()) + ")");
    }

    private void eliminarFoto() {
        if (fotoFile != null && fotoFile.exists()) {
            fotoFile.delete();
        }
        ivFoto.setImageDrawable(null);
        ivFoto.setVisibility(View.GONE);
        btnQuitarFoto.setVisibility(View.GONE);
        tvFotoInfo.setText("Sin foto");
    }

    private boolean hayFoto() {
        return fotoFile != null && fotoFile.exists() && fotoFile.length() > 0;
    }

    // ---------------------------------------------------------------
    // Permiso y GPS
    // ---------------------------------------------------------------

    private boolean tienePermisoUbicacion() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void verificarPermisoUbicacion() {
        if (tienePermisoUbicacion()) {
            iniciarGps();
            return;
        }

        // Se explica para qué se usa antes de pedir el permiso (consentimiento informado)
        new AlertDialog.Builder(this)
                .setTitle("Permiso de ubicación")
                .setMessage("Usamos tu ubicación únicamente para marcar dónde está el problema "
                        + "que vas a reportar.")
                .setPositiveButton("Continuar", (dialog, which) ->
                        permisoLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION))
                .setNegativeButton("Ahora no", (dialog, which) ->
                        tvUbicacion.setText("Sin ubicación. Pulsa \"Actualizar ubicación\" para intentarlo de nuevo."))
                .show();
    }

    private void iniciarGps() {
        boolean gpsActivo = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        boolean redActiva = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);

        if (!gpsActivo && !redActiva) {
            tvUbicacion.setText("La ubicación del dispositivo está apagada. Actívala en el panel "
                    + "de ajustes rápidos y pulsa \"Actualizar ubicación\".");
            return;
        }

        detenerGps();
        if (ubicacionActual == null) {
            tvUbicacion.setText("Buscando ubicación...");
        }

        try {
            if (gpsActivo) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000, 0,
                        locationListener, Looper.getMainLooper());
                Location ultima = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                if (ultima != null && ubicacionActual == null) {
                    aceptarUbicacion(ultima);
                }
            }
            if (redActiva) {
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000, 0,
                        locationListener, Looper.getMainLooper());
            }
        } catch (SecurityException e) {
            tvUbicacion.setText("No hay permiso para usar la ubicación.");
        }
    }

    private void detenerGps() {
        locationManager.removeUpdates(locationListener);
    }

    // Guarda la ubicación y la muestra. Una lectura de GPS no se reemplaza por una de red.
    private void aceptarUbicacion(Location nueva) {
        boolean nuevaEsGps = LocationManager.GPS_PROVIDER.equals(nueva.getProvider());
        boolean actualEsGps = ubicacionActual != null
                && LocationManager.GPS_PROVIDER.equals(ubicacionActual.getProvider());

        if (actualEsGps && !nuevaEsGps) {
            return;
        }

        ubicacionActual = nueva;
        tvUbicacion.setText(String.format(Locale.US,
                "Latitud: %.6f\nLongitud: %.6f\nPrecisión: ±%.0f m (%s)",
                nueva.getLatitude(), nueva.getLongitude(), nueva.getAccuracy(),
                nuevaEsGps ? "GPS" : "red"));
    }

    // ---------------------------------------------------------------
    // Sensor
    // ---------------------------------------------------------------

    private void mostrarEstadoSensor() {
        if (acelerometro == null) {
            tvSensor.setText("Este dispositivo no tiene acelerómetro.");
        } else if (enMovimiento) {
            tvSensor.setText("En movimiento: espera a estar quieto para una ubicación más precisa.");
        } else {
            tvSensor.setText("Dispositivo estable: buen momento para capturar la ubicación.");
        }
    }

    // ---------------------------------------------------------------
    // Guardado
    // ---------------------------------------------------------------

    private void intentarGuardar() {
        String descripcion = etDescripcion.getText().toString().trim();

        if (descripcion.length() < 10) {
            etDescripcion.setError("Describe el problema (mínimo 10 caracteres)");
            etDescripcion.requestFocus();
            return;
        }
        if (ubicacionActual == null) {
            Toast.makeText(this, "Aún no hay ubicación. Espera a que el GPS la encuentre.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (procesandoFoto) {
            Toast.makeText(this, "Espera a que termine de procesarse la foto", Toast.LENGTH_SHORT).show();
            return;
        }

        // El acelerómetro cumple una función real: avisar si la lectura puede ser imprecisa
        if (enMovimiento) {
            new AlertDialog.Builder(this)
                    .setTitle("Estás en movimiento")
                    .setMessage("La ubicación puede ser imprecisa. ¿Guardar el reporte de todas formas?")
                    .setPositiveButton("Guardar", (dialog, which) -> guardarReporte(descripcion))
                    .setNegativeButton("Esperar", null)
                    .show();
        } else {
            guardarReporte(descripcion);
        }
    }

    private void guardarReporte(String descripcion) {
        String categoria = (String) spCategoria.getSelectedItem();
        String fecha = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        double latitud = ubicacionActual.getLatitude();
        double longitud = ubicacionActual.getLongitude();
        boolean conFoto = hayFoto();

        // 1) Guardar en SQLite como pendiente de sincronizar
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_R_CLIENT_UUID, reportUuid);
        values.put(DatabaseHelper.COL_R_USER_ID, prefsManager.getUserId());
        values.put(DatabaseHelper.COL_R_CATEGORY, categoria);
        values.put(DatabaseHelper.COL_R_DESCRIPTION, descripcion);
        values.put(DatabaseHelper.COL_R_REPORT_DATE, fecha);
        values.put(DatabaseHelper.COL_R_LATITUDE, latitud);
        values.put(DatabaseHelper.COL_R_LONGITUDE, longitud);
        values.put(DatabaseHelper.COL_R_STATUS, "ABIERTO");
        values.put(DatabaseHelper.COL_R_USEFUL_COUNT, 0);
        values.put(DatabaseHelper.COL_R_SYNC_STATUS, AppConstants.SYNC_PENDING);
        if (conFoto) {
            values.put(DatabaseHelper.COL_R_PHOTO_PATH, fotoFile.getAbsolutePath());
        }
        databaseHelper.upsertReport(values);

        // 2) Poner las acciones en la cola, en orden: primero el reporte y después su foto
        ReportRequest request = new ReportRequest(reportUuid, categoria, descripcion, fecha, latitud, longitud);
        databaseHelper.enqueueSyncAction(AppConstants.ACTION_CREATE_REPORT, reportUuid,
                new Gson().toJson(request), fecha);
        if (conFoto) {
            databaseHelper.enqueueSyncAction(AppConstants.ACTION_UPLOAD_PHOTO, reportUuid,
                    "{\"client_uuid\":\"" + reportUuid + "\"}", fecha);
        }
        guardado = true;

        Toast.makeText(this, "Reporte guardado en el dispositivo", Toast.LENGTH_SHORT).show();

        // 3) Intentar enviarlo ya. Si no hay internet se queda en la cola para después.
        final Context app = getApplicationContext();
        SyncManager.syncPending(app, (synced, pending, error) -> {
            String msg;
            if (error != null) {
                msg = error;
            } else if (synced > 0 && pending == 0) {
                msg = "Reporte sincronizado con el servidor";
            } else {
                msg = "Reporte guardado; se enviará más tarde";
            }
            Toast.makeText(app, msg, Toast.LENGTH_LONG).show();
        });

        finish();
    }
}