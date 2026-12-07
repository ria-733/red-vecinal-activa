package com.example.redvecinalactiva;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.ResponseBody;
import retrofit2.Response;

/**
 * Manejo de las fotos de evidencia:
 * - carpeta propia de la app (almacenamiento autorizado: no necesita permisos de almacenamiento);
 * - reducción y compresión a JPEG antes de guardar y subir;
 * - descarga de fotos de otros usuarios;
 * - limpieza de archivos que ya no sirven.
 */
public class PhotoManager {

    private static final int LADO_MAXIMO = 1280;        // píxeles del lado mayor
    private static final int CALIDAD_JPEG = 80;
    private static final long DIAS_EN_CACHE = 7;        // fotos ajenas de reportes resueltos
    private static final long UNA_HORA_MS = 60L * 60 * 1000;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface DescargaListener {
        // En el hilo principal. "archivo" es null si falló la descarga.
        void onFinished(File archivo);
    }

    private PhotoManager() {
    }

    // ---------------------------------------------------------------
    // Archivos
    // ---------------------------------------------------------------

    // Carpeta privada de la app: Android/data/<paquete>/files/Pictures/reportes
    public static File carpetaFotos(Context context) {
        File base = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (base == null) {
            base = new File(context.getFilesDir(), "Pictures"); // respaldo: almacenamiento interno
        }
        File carpeta = new File(base, "reportes");
        if (!carpeta.exists()) {
            carpeta.mkdirs();
        }
        return carpeta;
    }

    // El nombre de la foto es el UUID del reporte
    public static File archivoDeReporte(Context context, String clientUuid) {
        return new File(carpetaFotos(context), clientUuid + ".jpg");
    }

    // Dirección content:// que se le da a la app de cámara para que escriba la foto
    public static Uri uriParaCamara(Context context, File archivo) {
        return FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", archivo);
    }

    // ---------------------------------------------------------------
    // Guardar y comprimir
    // ---------------------------------------------------------------

    // Copia la imagen elegida en la galería a nuestro archivo y la comprime
    public static boolean guardarDesdeUri(Context context, Uri origen, File destino) {
        try (InputStream entrada = context.getContentResolver().openInputStream(origen);
             OutputStream salida = new FileOutputStream(destino)) {
            if (entrada == null) {
                return false;
            }
            copiar(entrada, salida);
        } catch (IOException e) {
            return false;
        }
        return comprimir(destino);
    }

    // Reduce la foto a 1280 px, corrige su rotación y la reescribe como JPEG de calidad 80
    public static boolean comprimir(File archivo) {
        String ruta = archivo.getAbsolutePath();

        BitmapFactory.Options limites = new BitmapFactory.Options();
        limites.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(ruta, limites);
        if (limites.outWidth <= 0 || limites.outHeight <= 0) {
            return false;
        }

        // Se carga ya reducida (potencias de 2) para no gastar memoria con fotos de 12 MP
        int ladoMayor = Math.max(limites.outWidth, limites.outHeight);
        int muestreo = 1;
        while (ladoMayor / (muestreo * 2) >= LADO_MAXIMO) {
            muestreo *= 2;
        }
        BitmapFactory.Options opciones = new BitmapFactory.Options();
        opciones.inSampleSize = muestreo;
        Bitmap original = BitmapFactory.decodeFile(ruta, opciones);
        if (original == null) {
            return false;
        }

        // La cámara guarda la orientación en los metadatos EXIF: aquí se aplica a los píxeles
        int rotacion = 0;
        try {
            ExifInterface exif = new ExifInterface(ruta);
            int orientacion = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL);
            if (orientacion == ExifInterface.ORIENTATION_ROTATE_90) {
                rotacion = 90;
            } else if (orientacion == ExifInterface.ORIENTATION_ROTATE_180) {
                rotacion = 180;
            } else if (orientacion == ExifInterface.ORIENTATION_ROTATE_270) {
                rotacion = 270;
            }
        } catch (IOException ignorado) {
            // sin EXIF se deja como está
        }

        Matrix matriz = new Matrix();
        if (rotacion != 0) {
            matriz.postRotate(rotacion);
        }
        float escala = (float) LADO_MAXIMO / Math.max(original.getWidth(), original.getHeight());
        if (escala < 1f) {
            matriz.postScale(escala, escala);
        }

        Bitmap resultado = original;
        if (rotacion != 0 || escala < 1f) {
            resultado = Bitmap.createBitmap(original, 0, 0,
                    original.getWidth(), original.getHeight(), matriz, true);
        }

        // Se escribe en un archivo temporal y luego reemplaza al original
        File temporal = new File(archivo.getParentFile(), archivo.getName() + ".tmp");
        boolean correcto;
        try (OutputStream salida = new FileOutputStream(temporal)) {
            correcto = resultado.compress(Bitmap.CompressFormat.JPEG, CALIDAD_JPEG, salida);
        } catch (IOException e) {
            correcto = false;
        }

        if (resultado != original) {
            resultado.recycle();
        }
        original.recycle();

        if (!correcto) {
            temporal.delete();
            return false;
        }
        return archivo.delete() && temporal.renameTo(archivo);
    }

    // Carga una versión pequeña para mostrarla en pantalla sin gastar memoria
    public static Bitmap cargarReducida(File archivo, int ladoMax) {
        String ruta = archivo.getAbsolutePath();
        BitmapFactory.Options limites = new BitmapFactory.Options();
        limites.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(ruta, limites);
        if (limites.outWidth <= 0 || limites.outHeight <= 0) {
            return null;
        }

        int ladoMayor = Math.max(limites.outWidth, limites.outHeight);
        int muestreo = 1;
        while (ladoMayor / (muestreo * 2) >= ladoMax) {
            muestreo *= 2;
        }
        BitmapFactory.Options opciones = new BitmapFactory.Options();
        opciones.inSampleSize = muestreo;
        return BitmapFactory.decodeFile(ruta, opciones);
    }

    // ---------------------------------------------------------------
    // Descarga de fotos de otros usuarios
    // ---------------------------------------------------------------

    // Descarga la foto (en segundo plano) a la carpeta de la app y guarda su ruta en SQLite
    public static void descargarFoto(Context context, String fotoUrl, String clientUuid,
                                     DescargaListener listener) {
        final Context app = context.getApplicationContext();

        EXECUTOR.execute(() -> {
            File resultado = null;
            DatabaseHelper db = new DatabaseHelper(app);
            try {
                String url = ApiConfig.BASE_URL + fotoUrl;
                Response<ResponseBody> respuesta = RetrofitClient.getApi().downloadPhoto(url).execute();

                if (respuesta.isSuccessful() && respuesta.body() != null) {
                    File destino = archivoDeReporte(app, clientUuid);
                    try (InputStream entrada = respuesta.body().byteStream();
                         OutputStream salida = new FileOutputStream(destino)) {
                        copiar(entrada, salida);
                    }
                    db.setPhotoPath(clientUuid, destino.getAbsolutePath());
                    resultado = destino;
                }
            } catch (IOException | RuntimeException e) {
                resultado = null;
            } finally {
                db.close();
            }

            final File archivo = resultado;
            MAIN.post(() -> {
                if (listener != null) {
                    listener.onFinished(archivo);
                }
            });
        });
    }

    // ---------------------------------------------------------------
    // Limpieza de archivos que ya no sirven
    // ---------------------------------------------------------------

    // Devuelve {cantidad de archivos, bytes} de la carpeta de fotos
    public static long[] estadisticas(Context context) {
        long cantidad = 0;
        long bytes = 0;
        File[] archivos = carpetaFotos(context).listFiles();
        if (archivos != null) {
            for (File archivo : archivos) {
                if (archivo.isFile()) {
                    cantidad++;
                    bytes += archivo.length();
                }
            }
        }
        return new long[]{cantidad, bytes};
    }

    /**
     * Borra fotos que ya no hacen falta. Nunca borra las fotos propias.
     * Se borran:
     *  1) fotos de reportes de OTROS que ya están resueltos y tienen más de 7 días
     *     (o TODAS las de otros si "forzar" es true; se pueden volver a descargar);
     *  2) archivos "huérfanos": no pertenecen a ningún reporte (por ejemplo, una captura cancelada).
     * Debe llamarse en un hilo secundario. Devuelve {archivos borrados, bytes liberados}.
     */
    public static long[] limpiar(Context context, boolean forzar) {
        final Context app = context.getApplicationContext();
        int miId = new PrefsManager(app).getUserId();
        long ahora = System.currentTimeMillis();
        long borrados = 0;
        long bytes = 0;
        Set<String> enUso = new HashSet<>();

        DatabaseHelper db = new DatabaseHelper(app);
        try {
            // Primero se lee todo; después se modifica (no se toca la BD con un Cursor abierto)
            List<String[]> fotos = new ArrayList<>(); // {uuid, ruta, userId, estado}
            Cursor cursor = db.getReportsWithLocalPhoto();
            try {
                while (cursor.moveToNext()) {
                    fotos.add(new String[]{cursor.getString(0), cursor.getString(1),
                            String.valueOf(cursor.getInt(2)), cursor.getString(3)});
                }
            } finally {
                cursor.close();
            }

            for (String[] foto : fotos) {
                File archivo = new File(foto[1]);
                if (!archivo.exists()) {
                    db.setPhotoPath(foto[0], null); // la BD apuntaba a un archivo que ya no está
                    continue;
                }

                boolean ajena = Integer.parseInt(foto[2]) != miId;
                boolean resuelta = "RESUELTO".equals(foto[3]);
                boolean vieja = ahora - archivo.lastModified() > DIAS_EN_CACHE * 24L * 60 * 60 * 1000;

                if (ajena && (forzar || (resuelta && vieja))) {
                    long tamano = archivo.length();
                    if (archivo.delete()) {
                        borrados++;
                        bytes += tamano;
                        db.setPhotoPath(foto[0], null); // se podrá volver a descargar al abrir el reporte
                        continue;
                    }
                }
                enUso.add(archivo.getAbsolutePath());
            }

            // Archivos huérfanos. Los de la última hora se respetan (pueden ser una captura en curso),
            // salvo en la limpieza manual, donde el usuario está en Ajustes y no capturando.
            File[] archivos = carpetaFotos(app).listFiles();
            if (archivos != null) {
                for (File archivo : archivos) {
                    if (!archivo.isFile() || enUso.contains(archivo.getAbsolutePath())) {
                        continue;
                    }
                    if (!forzar && ahora - archivo.lastModified() < UNA_HORA_MS) {
                        continue;
                    }
                    long tamano = archivo.length();
                    if (archivo.delete()) {
                        borrados++;
                        bytes += tamano;
                    }
                }
            }
        } finally {
            db.close();
        }
        return new long[]{borrados, bytes};
    }

    // ---------------------------------------------------------------
    // Utilidades
    // ---------------------------------------------------------------

    public static String formatearTamano(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format(Locale.US, "%.0f KB", bytes / 1024.0);
        }
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static void copiar(InputStream entrada, OutputStream salida) throws IOException {
        byte[] buffer = new byte[8192];
        int leidos;
        while ((leidos = entrada.read(buffer)) != -1) {
            salida.write(buffer, 0, leidos);
        }
    }
}
