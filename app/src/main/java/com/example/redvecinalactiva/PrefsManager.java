package com.example.redvecinalactiva;


import android.content.Context;
import android.content.SharedPreferences;

public class PrefsManager {

    private static final String PREF_NAME = "red_vecinal_prefs";

    private static final String KEY_LOGGED_IN = "logged_in";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_ROLE = "user_role";
    private static final String KEY_RADIUS_KM = "search_radius_km";
    private static final String KEY_PREFERRED_CATEGORY = "preferred_category";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_NOTIFICATIONS = "notifications_enabled";

    private final SharedPreferences prefs;

    public PrefsManager(Context context) {
        this.prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveSession(int userId, String name, String role) {
        prefs.edit()
                .putBoolean(KEY_LOGGED_IN, true)
                .putInt(KEY_USER_ID, userId)
                .putString(KEY_USER_NAME, name)
                .putString(KEY_USER_ROLE, role)
                .apply();
    }

    public void clearSession() {
        prefs.edit()
                .putBoolean(KEY_LOGGED_IN, false)
                .remove(KEY_USER_ID)
                .remove(KEY_USER_NAME)
                .remove(KEY_USER_ROLE)
                .apply();
    }

    public boolean isLoggedIn() {
        return prefs.getBoolean(KEY_LOGGED_IN, false);
    }

    public int getUserId() {
        return prefs.getInt(KEY_USER_ID, -1);
    }

    public String getUserName() {
        return prefs.getString(KEY_USER_NAME, "Vecino");
    }

    public String getUserRole() {
        return prefs.getString(KEY_USER_ROLE, "USER");
    }

    public void saveSettings(float radiusKm, String preferredCategory, boolean darkMode, boolean notificationsEnabled) {
        prefs.edit()
                .putFloat(KEY_RADIUS_KM, radiusKm)
                .putString(KEY_PREFERRED_CATEGORY, preferredCategory)
                .putBoolean(KEY_DARK_MODE, darkMode)
                .putBoolean(KEY_NOTIFICATIONS, notificationsEnabled)
                .apply();
    }

    public float getSearchRadiusKm() {
        return prefs.getFloat(KEY_RADIUS_KM, 2.0f);
    }

    public String getPreferredCategory() {
        return prefs.getString(KEY_PREFERRED_CATEGORY, "Todas");
    }

    public boolean isDarkMode() {
        return prefs.getBoolean(KEY_DARK_MODE, false);
    }

    public boolean isNotificationsEnabled() {
        return prefs.getBoolean(KEY_NOTIFICATIONS, true);
    }
}