package com.ropcti.movil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

public class Api {

    private final String baseUrl;
    private final String token;

    public Api(String baseUrl, String token) {
        String base = baseUrl == null ? "" : baseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        this.baseUrl = base;
        this.token = token;
    }

    public JSONObject get(String path) throws Exception {
        return request("GET", path, null);
    }

    public JSONObject post(String path, JSONObject body) throws Exception {
        return request("POST", path, body);
    }

    private JSONObject request(String method, String path, JSONObject body) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("Accept", "application/json");

        if (token != null) {
            connection.setRequestProperty("Authorization", "Bearer " + token);
        }

        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }

        int code = connection.getResponseCode();
        InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
        String text = read(stream);

        JSONObject json;
        try {
            json = text == null || text.isEmpty() ? new JSONObject() : new JSONObject(text);
        } catch (Exception ignored) {
            json = new JSONObject();
        }

        if (code >= 400) {
            throw new ApiException(code, message(code, json));
        }

        return json;
    }

    private String read(InputStream stream) throws Exception {
        if (stream == null) {
            return "";
        }

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read;
        while ((read = stream.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        stream.close();

        return buffer.toString("UTF-8");
    }

    private String message(int code, JSONObject json) {
        JSONObject errors = json.optJSONObject("errors");
        if (errors != null) {
            Iterator<String> keys = errors.keys();
            if (keys.hasNext()) {
                JSONArray list = errors.optJSONArray(keys.next());
                if (list != null && list.length() > 0) {
                    return list.optString(0, "Datos inválidos.");
                }
            }
        }

        String message = json.optString("message", "");
        if (!message.isEmpty()) {
            return message;
        }

        if (code == 401) {
            return "Tu sesión expiró. Vuelve a iniciar sesión.";
        }

        return "Error del servidor (" + code + ").";
    }

    public static class ApiException extends Exception {

        public final int code;

        public ApiException(int code, String message) {
            super(message);
            this.code = code;
        }
    }
}
