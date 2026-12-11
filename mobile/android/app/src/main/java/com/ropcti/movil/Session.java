package com.ropcti.movil;

import android.content.Context;
import android.content.SharedPreferences;

public class Session {

    private static final String PREFS = "optica_movil";

    private final SharedPreferences prefs;

    public Session(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public String getToken() {
        return prefs.getString("token", null);
    }

    public void setToken(String token) {
        prefs.edit().putString("token", token).apply();
    }

    public String getServerUrl() {
        return prefs.getString("server_url", "");
    }

    public void setServerUrl(String url) {
        prefs.edit().putString("server_url", url).apply();
    }

    public String getUserName() {
        return prefs.getString("user_name", "");
    }

    public String getUserRole() {
        return prefs.getString("user_role", "");
    }

    public void setUser(String name, String role) {
        prefs.edit().putString("user_name", name).putString("user_role", role).apply();
    }

    public void setPermissions(String json) {
        prefs.edit().putString("permissions", json == null ? "" : json).apply();
    }

    public boolean can(String permission) {
        String raw = prefs.getString("permissions", "");

        if (raw == null || raw.isEmpty()) {
            return true;
        }

        try {
            return new org.json.JSONObject(raw).optBoolean(permission, false);
        } catch (Exception exception) {
            return true;
        }
    }

    public String getLastSync() {
        String value = prefs.getString("last_sync", null);
        return value == null || value.isEmpty() ? null : value;
    }

    public void setLastSync(String isoDate) {
        prefs.edit().putString("last_sync", isoDate == null ? "" : isoDate).apply();
    }

    public boolean isLogged() {
        return getToken() != null;
    }

    public void clear() {
        prefs.edit()
            .remove("token")
            .remove("user_name")
            .remove("user_role")
            .remove("permissions")
            .remove("last_sync")
            .apply();
    }
}
