package com.example.redvecinalactiva;

/**
 * Cuerpo JSON que se envía a register.php y login.php.
 * Si "name" es null (login), Gson no lo incluye en el JSON.
 */
public class AuthRequest {
    private final String name;
    private final String email;
    private final String password;

    public AuthRequest(String name, String email, String password) {
        this.name = name;
        this.email = email;
        this.password = password;
    }
}