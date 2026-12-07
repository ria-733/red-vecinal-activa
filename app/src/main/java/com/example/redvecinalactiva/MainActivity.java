package com.example.redvecinalactiva;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private final List<String> categoriasFiltro = new ArrayList<>();
    private final List<String> estadosFiltro = new ArrayList<>();

    private PrefsManager prefsManager;
    private DatabaseHelper databaseHelper;
    private ReportAdapter adapter;

    private TextView tvResumen;
    private TextView tvVacio;
    private Spinner spCategoriaFiltro;
    private Spinner spEstadoFiltro;
    private RadioButton rbTodos;
    private RadioButton rbMios;
    private RadioButton rbCercanos;

    private LocationManager locationManager;
    private Location ubicacionActual;

    // Se ejecuta cuando una sincronización termina (incluida la automática al volver el internet)
    private final Runnable alCambiarLosDatos = this::cargarLista;

    // Pide el permiso de ubicación (solo cuando el usuario elige "Cercanos")
    private final ActivityResultLauncher<String> permisoUbicacion = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), concedido -> {
                if (concedido) {
                    buscarUbicacion();
                } else {
                    Toast.makeText(this, "Sin permiso de ubicación no se pueden mostrar reportes cercanos",
                            Toast.LENGTH_LONG).show();
                    rbTodos.setChecked(true);
                }
            });

    private final LocationListener locationListener = new LocationListener() {
        @Override
        public void onLocationChanged(@NonNull Location location) {
            ubicacionActual = location;
            detenerUbicacion(); // una lectura fresca basta; así no se gasta batería
            cargarLista();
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefsManager = new PrefsManager(this);

        // Sin sesión iniciada -> pantalla de login
        if (!prefsManager.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        databaseHelper = new DatabaseHelper(this);
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        // Limpieza automática de fotos que ya no sirven (en segundo plano)
        new Thread(() -> PhotoManager.limpiar(getApplicationContext(), false)).start();

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // Respeta las barras del sistema y conserva el margen de 16dp del diseño
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            int pad = (int) (16 * getResources().getDisplayMetrics().density);
            v.setPadding(systemBars.left + pad, systemBars.top + pad,
                    systemBars.right + pad, systemBars.bottom + pad);
            return insets;
        });

        tvResumen = findViewById(R.id.tvResumen);
        tvVacio = findViewById(R.id.tvVacio);
        spCategoriaFiltro = findViewById(R.id.spCategoriaFiltro);
        spEstadoFiltro = findViewById(R.id.spEstadoFiltro);
        rbTodos = findViewById(R.id.rbTodos);
        rbMios = findViewById(R.id.rbMios);
        rbCercanos = findViewById(R.id.rbCercanos);
        RadioGroup rgAlcance = findViewById(R.id.rgAlcance);

        // Lista de reportes (el adaptador debe existir antes de configurar los filtros)
        adapter = new ReportAdapter(prefsManager.getUserId(), item -> {
            Intent intent = new Intent(this, ReportDetailActivity.class);
            intent.putExtra(ReportDetailActivity.EXTRA_CLIENT_UUID, item.clientUuid);
            startActivity(intent);
        });
        RecyclerView rvReportes = findViewById(R.id.rvReportes);
        rvReportes.setLayoutManager(new LinearLayoutManager(this));
        rvReportes.setAdapter(adapter);

        configurarFiltros();

        rgAlcance.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbCercanos) {
                verificarPermisoUbicacion();
            } else {
                detenerUbicacion();
            }
            cargarLista();
        });

        findViewById(R.id.btnAjustes).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.btnNuevoReporte).setOnClickListener(v ->
                startActivity(new Intent(this, NuevoReporteActivity.class)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        SyncManager.agregarOyenteDeCambios(alCambiarLosDatos);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (databaseHelper == null) {
            return; // no hay sesión: se está redirigiendo al login
        }

        if (rbCercanos.isChecked() && tienePermisoUbicacion()) {
            buscarUbicacion();
        }
        cargarLista();   // muestra de inmediato lo que hay guardado en el dispositivo
        sincronizar();   // sube lo pendiente y luego descarga lo nuevo del servidor
    }

    @Override
    protected void onPause() {
        super.onPause();
        detenerUbicacion();
    }

    @Override
    protected void onStop() {
        super.onStop();
        SyncManager.quitarOyenteDeCambios(alCambiarLosDatos);
    }

    // 1) Sube lo pendiente. 2) Si no hubo error, descarga los reportes del servidor.
    private void sincronizar() {
        SyncManager.syncPending(this, (synced, pending, error) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            cargarLista();
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                return;
            }

            SyncManager.downloadReports(this, (count, downloadError) -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                cargarLista();
                if (downloadError != null) {
                    Toast.makeText(this, downloadError, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    // ---------------------------------------------------------------
    // Ubicación para el modo "Cercanos"
    // ---------------------------------------------------------------

    private boolean tienePermisoUbicacion() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void verificarPermisoUbicacion() {
        if (tienePermisoUbicacion()) {
            buscarUbicacion();
            return;
        }

        // Se explica para qué se usa antes de pedir el permiso
        new AlertDialog.Builder(this)
                .setTitle("Permiso de ubicación")
                .setMessage("Usamos tu ubicación solo para mostrarte los reportes que están cerca de ti.")
                .setPositiveButton("Continuar", (dialog, which) ->
                        permisoUbicacion.launch(Manifest.permission.ACCESS_FINE_LOCATION))
                .setNegativeButton("Ahora no", (dialog, which) -> rbTodos.setChecked(true))
                .show();
    }

    private void buscarUbicacion() {
        if (locationManager == null || !tienePermisoUbicacion()) {
            return;
        }

        try {
            // 1) La última ubicación conocida sirve de inmediato (incluso sin internet)
            Location mejor = null;
            for (String proveedor : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
                Location ultima = locationManager.getLastKnownLocation(proveedor);
                if (ultima != null && (mejor == null || ultima.getTime() > mejor.getTime())) {
                    mejor = ultima;
                }
            }
            if (mejor != null) {
                ubicacionActual = mejor;
            }

            // 2) Se pide una lectura fresca, que reemplaza a la anterior cuando llegue
            detenerUbicacion();
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0,
                        locationListener, Looper.getMainLooper());
            } else if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0, 0,
                        locationListener, Looper.getMainLooper());
            }
        } catch (SecurityException e) {
            // Sin permiso: se maneja en verificarPermisoUbicacion()
        }
        cargarLista();
    }

    private void detenerUbicacion() {
        if (locationManager != null) {
            locationManager.removeUpdates(locationListener);
        }
    }

    // ---------------------------------------------------------------
    // Filtros y lista
    // ---------------------------------------------------------------

    private void configurarFiltros() {
        categoriasFiltro.add("Todas");
        categoriasFiltro.addAll(Arrays.asList(AppConstants.CATEGORIAS));
        estadosFiltro.add("Todos");
        estadosFiltro.addAll(Arrays.asList(AppConstants.ESTADOS));

        spCategoriaFiltro.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, categoriasFiltro));
        spEstadoFiltro.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, estadosFiltro));

        // Selecciona la categoría preferida guardada en Ajustes
        int posicion = categoriasFiltro.indexOf(prefsManager.getPreferredCategory());
        if (posicion >= 0) {
            spCategoriaFiltro.setSelection(posicion);
        }

        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                cargarLista();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };
        spCategoriaFiltro.setOnItemSelectedListener(listener);
        spEstadoFiltro.setOnItemSelectedListener(listener);
    }

    // Lee de SQLite con los filtros actuales y actualiza la lista y el resumen
    private void cargarLista() {
        if (databaseHelper == null || adapter == null) {
            return;
        }

        String categoria = (String) spCategoriaFiltro.getSelectedItem();
        String estado = (String) spEstadoFiltro.getSelectedItem();
        int userId = rbMios.isChecked() ? prefsManager.getUserId() : -1;

        List<ReportItem> reportes = new ArrayList<>();
        Cursor cursor = databaseHelper.getFilteredReports(categoria, estado, userId);
        try {
            while (cursor.moveToNext()) {
                reportes.add(ReportItem.fromCursor(cursor));
            }
        } finally {
            cursor.close();
        }

        String mensajeVacio = "No hay reportes con estos filtros.";

        // Modo "Cercanos": se filtra por el radio de Ajustes usando la ubicación actual.
        // Se hace sobre SQLite, así que también funciona sin internet.
        if (rbCercanos.isChecked()) {
            float radioKm = prefsManager.getSearchRadiusKm();
            if (ubicacionActual == null) {
                reportes.clear();
                mensajeVacio = "Buscando tu ubicación...\nSi no aparece, activa la ubicación del dispositivo.";
            } else {
                List<ReportItem> cercanos = new ArrayList<>();
                float[] resultado = new float[1];
                for (ReportItem reporte : reportes) {
                    Location.distanceBetween(ubicacionActual.getLatitude(), ubicacionActual.getLongitude(),
                            reporte.latitude, reporte.longitude, resultado);
                    double km = resultado[0] / 1000.0;
                    if (km <= radioKm) {
                        reporte.distanceKm = km;
                        cercanos.add(reporte);
                    }
                }
                Collections.sort(cercanos, (a, b) -> Double.compare(a.distanceKm, b.distanceKm));
                reportes = cercanos;
                mensajeVacio = String.format(Locale.US,
                        "No hay reportes a menos de %.0f km de tu ubicación.", radioKm);
            }
        }

        adapter.setItems(reportes);
        tvVacio.setText(mensajeVacio);
        tvVacio.setVisibility(reportes.isEmpty() ? View.VISIBLE : View.GONE);
        actualizarResumen(reportes.size());
    }

    private void actualizarResumen(int mostrados) {
        int pendientes;
        Cursor cola = databaseHelper.getPendingSyncActions();
        try {
            pendientes = cola.getCount();
        } finally {
            cola.close();
        }

        String info = "Usuario: " + prefsManager.getUserName() + "\n"
                + "Radio de consulta: " + prefsManager.getSearchRadiusKm() + " km\n"
                + "Reportes mostrados: " + mostrados + "\n"
                + "Pendientes de sincronizar: " + pendientes;
        tvResumen.setText(info);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        detenerUbicacion();
        if (databaseHelper != null) {
            databaseHelper.close();
        }
    }
}