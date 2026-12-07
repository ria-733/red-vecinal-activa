package com.example.redvecinalactiva;

/**
 * Direcciones de la API REST (XAMPP en tu PC).
 * - Emulador de Android Studio: 10.0.2.2 es el "localhost" de tu PC.
 * - Celular físico: cambia por la IP de tu PC en la red actual (ej. 192.168.1.70).
 */
public class ApiConfig {

    public static final String BASE_URL = "http://10.46.80.214/red_vecinal/api/";

    public static final String REGISTER = BASE_URL + "register.php";
    public static final String LOGIN = BASE_URL + "login.php";

    private ApiConfig() {
        // Clase de constantes, no se instancia
    }
}