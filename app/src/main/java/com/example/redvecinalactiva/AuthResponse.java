package com.example.redvecinalactiva;

import com.google.gson.Gson;

import okhttp3.ResponseBody;

/**
 * Respuesta JSON de register.php y login.php.
 * Los nombres de los campos coinciden con las claves que devuelve PHP.
 */
public class AuthResponse {

    public boolean success;
    public String message;
    public String token;
    public User user;

    public static class User {
        public int id;
        public String name;
        public String email;
        public String role;
    }

    // Convierte el cuerpo de un error HTTP (400, 401, 409...) en un AuthResponse
    public static AuthResponse fromError(ResponseBody body) {
        try {
            if (body != null) {
                AuthResponse parsed = new Gson().fromJson(body.string(), AuthResponse.class);
                if (parsed != null && parsed.message != null) {
                    return parsed;
                }
            }
        } catch (Exception ignored) {
            // Si no se puede leer, devolvemos el mensaje genérico de abajo
        }
        AuthResponse generic = new AuthResponse();
        generic.success = false;
        generic.message = "Error inesperado del servidor";
        return generic;
    }
}