package com.example.redvecinalactiva;

import android.content.Context;

/** Guarda y borra la sesión en SharedPreferences y en SQLite en un solo lugar. */
public class SessionHelper {

    private SessionHelper() {
    }

    public static void startSession(Context context, AuthResponse response) {
        if (response.user == null) {
            return;
        }
        PrefsManager prefs = new PrefsManager(context);
        prefs.saveSession(response.user.id, response.user.name, response.user.role);

        DatabaseHelper db = new DatabaseHelper(context);
        db.saveActiveUser(response.user.id, response.user.name,
                response.user.email, response.user.role, response.token);
        db.close();
    }

    public static void endSession(Context context) {
        new PrefsManager(context).clearSession();

        DatabaseHelper db = new DatabaseHelper(context);
        db.clearActiveUser();
        db.close();
    }
}