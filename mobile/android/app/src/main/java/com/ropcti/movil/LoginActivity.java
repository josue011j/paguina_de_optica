package com.ropcti.movil;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

public class LoginActivity extends AppCompatActivity {

    private EditText serverInput;
    private EditText emailInput;
    private EditText passwordInput;
    private Button btnLogin;
    private ProgressBar loginProgress;
    private TextView loginError;
    private Session session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        session = new Session(this);

        if (session.isLogged()) {
            abrirPrincipal();
            return;
        }

        setContentView(R.layout.activity_login);

        serverInput = findViewById(R.id.serverInput);
        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        btnLogin = findViewById(R.id.btnLogin);
        loginProgress = findViewById(R.id.loginProgress);
        loginError = findViewById(R.id.loginError);

        serverInput.setText(session.getServerUrl());

        btnLogin.setOnClickListener(view -> iniciarSesion());
    }

    private void iniciarSesion() {
        String server = servidorNormalizado(serverInput.getText().toString());
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (server.isEmpty()) {
            mostrarError("Escribe la dirección del servidor.");
            return;
        }

        if (TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
            mostrarError("Escribe tu correo y contraseña.");
            return;
        }

        btnLogin.setEnabled(false);
        loginProgress.setVisibility(View.VISIBLE);
        loginError.setVisibility(View.GONE);

        new Thread(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("email", email);
                body.put("password", password);
                body.put("device_name", "android");

                Api api = new Api(server, null);
                JSONObject response = api.post("/api/login", body);

                String token = response.optString("token", "");
                if (token.isEmpty()) {
                    throw new Exception("El servidor no devolvió un token.");
                }

                JSONObject user = response.optJSONObject("user");

                session.setServerUrl(server);
                session.setToken(token);
                session.setLastSync(null);
                if (user != null) {
                    String roleLabel = user.optString("role_label", user.optString("role", ""));
                    session.setUser(user.optString("name", ""), roleLabel);

                    JSONObject permissions = user.optJSONObject("permissions");
                    session.setPermissions(permissions == null ? "" : permissions.toString());
                }

                runOnUiThread(this::abrirPrincipal);
            } catch (Exception exception) {
                final String message = exception.getMessage() == null
                    ? "No se pudo conectar con el servidor."
                    : exception.getMessage();

                runOnUiThread(() -> {
                    loginProgress.setVisibility(View.GONE);
                    btnLogin.setEnabled(true);
                    mostrarError(message);
                });
            }
        }).start();
    }

    private String servidorNormalizado(String value) {
        String server = value == null ? "" : value.trim();

        if (server.isEmpty()) {
            return "";
        }

        if (!server.startsWith("http://") && !server.startsWith("https://")) {
            server = "https://" + server;
        }

        while (server.endsWith("/")) {
            server = server.substring(0, server.length() - 1);
        }

        return server;
    }

    private void mostrarError(String message) {
        loginError.setText(message);
        loginError.setVisibility(View.VISIBLE);
    }

    private void abrirPrincipal() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
