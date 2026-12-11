package com.ropcti.movil;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_VENTA = 1001;
    private static final int REQUEST_PACIENTE = 1002;
    private static final int MODULOS_POR_FILA = 3;

    private Session session;
    private Db db;

    private TextView userLabel;
    private TextView syncStatus;
    private TextView emptyView;
    private TextView btnVerVentas;
    private LinearLayout modulosContainer;
    private LinearLayout ventasContainer;
    private Button btnSync;

    private boolean sincronizando;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        session = new Session(this);

        if (!session.isLogged()) {
            volverAlLogin();
            return;
        }

        setContentView(R.layout.activity_main);
        db = new Db(this);

        userLabel = findViewById(R.id.userLabel);
        syncStatus = findViewById(R.id.syncStatus);
        emptyView = findViewById(R.id.emptyView);
        btnVerVentas = findViewById(R.id.btnVerVentas);
        modulosContainer = findViewById(R.id.modulosContainer);
        ventasContainer = findViewById(R.id.ventasContainer);
        btnSync = findViewById(R.id.btnSync);

        findViewById(R.id.btnNuevaVenta).setOnClickListener(view ->
            startActivityForResult(new Intent(this, VentaActivity.class), REQUEST_VENTA));

        findViewById(R.id.btnNuevoPaciente).setOnClickListener(view ->
            startActivityForResult(new Intent(this, PacienteActivity.class), REQUEST_PACIENTE));

        btnVerVentas.setOnClickListener(view ->
            startActivity(new Intent(this, VentasActivity.class)));

        btnSync.setOnClickListener(view -> sincronizar());
        findViewById(R.id.btnSalir).setOnClickListener(view -> cerrarSesion());

        mostrarUsuario();
        construirModulos();
        cargarUltimasVentas();
        sincronizar();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (session != null && session.isLogged()) {
            mostrarUsuario();
            cargarUltimasVentas();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode == RESULT_OK) {
            cargarUltimasVentas();
            sincronizar();
        }
    }

    private void mostrarUsuario() {
        String nombre = session.getUserName();
        String rol = session.getUserRole();
        String texto = nombre.isEmpty() ? "Sesión iniciada" : nombre;

        if (!rol.isEmpty()) {
            texto += " · " + rol;
        }

        userLabel.setText(texto);
    }

    private void construirModulos() {
        List<String[]> modulos = new ArrayList<>();
        modulos.add(new String[]{"Inicio", "/dashboard"});

        if (session.can("viewPatients")) {
            modulos.add(new String[]{"Pacientes", "/pacientes"});
        }

        if (session.can("viewSales")) {
            modulos.add(new String[]{"Ventas", "/ventas"});
        }

        if (session.can("viewCatalog")) {
            modulos.add(new String[]{"Marcos", "/marcos"});
            modulos.add(new String[]{"Lunas", "/lunas"});
            modulos.add(new String[]{"Protecciones", "/protecciones"});
        }

        if (session.can("viewRecetas") || session.can("manageRecetas")) {
            modulos.add(new String[]{"Recetas", "/recetas"});
        }

        if (session.can("viewReports")) {
            modulos.add(new String[]{"Reportes", "/reportes"});
        }

        if (session.can("manageUsers")) {
            modulos.add(new String[]{"Usuarios", "/usuarios"});
        }

        modulosContainer.removeAllViews();

        for (int i = 0; i < modulos.size(); i += MODULOS_POR_FILA) {
            LinearLayout fila = new LinearLayout(this);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            fila.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

            for (int j = i; j < i + MODULOS_POR_FILA; j++) {
                if (j < modulos.size()) {
                    fila.addView(crearModulo(modulos.get(j)[0], modulos.get(j)[1]));
                } else {
                    fila.addView(crearEspacio());
                }
            }

            modulosContainer.addView(fila);
        }
    }

    private TextView crearModulo(String titulo, String ruta) {
        TextView tarjeta = new TextView(this);
        tarjeta.setText(titulo);
        tarjeta.setGravity(Gravity.CENTER);
        tarjeta.setTextSize(13);
        tarjeta.setTextColor(getColor(R.color.slate_900));
        tarjeta.setBackgroundResource(R.drawable.bg_module);
        tarjeta.setMinHeight(dp(58));

        int padding = dp(10);
        tarjeta.setPadding(padding, padding, padding, padding);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        int margen = dp(4);
        params.setMargins(margen, margen, margen, margen);
        tarjeta.setLayoutParams(params);

        tarjeta.setOnClickListener(view -> abrirModulo(ruta, titulo));

        return tarjeta;
    }

    private View crearEspacio() {
        View espacio = new View(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        int margen = dp(4);
        params.setMargins(margen, margen, margen, margen);
        espacio.setLayoutParams(params);

        return espacio;
    }

    private void abrirModulo(String ruta, String titulo) {
        syncStatus.setText("Abriendo " + titulo + "...");

        new Thread(() -> {
            try {
                Api api = new Api(session.getServerUrl(), session.getToken());
                JSONObject body = new JSONObject();
                body.put("to", ruta);

                JSONObject response = api.post("/api/web-session", body);
                String url = response.optString("url", "");

                if (url.isEmpty()) {
                    throw new Exception("No se pudo abrir el módulo.");
                }

                runOnUiThread(() -> {
                    syncStatus.setText("Módulo abierto: " + titulo);

                    Intent intent = new Intent(this, WebViewActivity.class);
                    intent.putExtra(WebViewActivity.EXTRA_URL, url);
                    intent.putExtra(WebViewActivity.EXTRA_TITLE, titulo);
                    startActivity(intent);
                });
            } catch (Exception exception) {
                String message = exception.getMessage() == null
                    ? "No se pudo conectar con el servidor."
                    : exception.getMessage();

                runOnUiThread(() -> syncStatus.setText(message));
            }
        }).start();
    }

    private void cargarUltimasVentas() {
        ventasContainer.removeAllViews();

        List<Models.Venta> todas = db.ventas();
        int limite = Math.min(5, todas.size());

        for (int i = 0; i < limite; i++) {
            ventasContainer.addView(VentaItem.crear(getLayoutInflater(), ventasContainer, todas.get(i)));
        }

        boolean vacio = todas.isEmpty();
        emptyView.setVisibility(vacio ? View.VISIBLE : View.GONE);
        btnVerVentas.setVisibility(vacio ? View.GONE : View.VISIBLE);

        int pendientes = db.contarPendientes();
        if (!sincronizando && pendientes > 0) {
            syncStatus.setText(pendientes + " registro(s) esperando conexión.");
        }
    }

    private void sincronizar() {
        if (sincronizando) {
            return;
        }

        sincronizando = true;
        btnSync.setEnabled(false);
        btnSync.setText("Sincronizando...");
        syncStatus.setText("Conectando con el servidor...");

        SyncManager.sync(this, (ok, message) -> {
            sincronizando = false;

            if (isFinishing() || isDestroyed()) {
                return;
            }

            btnSync.setEnabled(true);
            btnSync.setText("Sincronizar");
            syncStatus.setText(message);

            if (!session.isLogged()) {
                volverAlLogin();
                return;
            }

            cargarUltimasVentas();
            mostrarUsuario();
        });
    }

    private void cerrarSesion() {
        int pendientes = db.contarPendientes();
        String mensaje = pendientes > 0
            ? "Quedan " + pendientes + " registro(s) sin subir. Se guardarán en el teléfono y se subirán cuando vuelvas a entrar con internet."
            : "¿Seguro que quieres cerrar sesión?";

        new AlertDialog.Builder(this)
            .setTitle("Cerrar sesión")
            .setMessage(mensaje)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Cerrar sesión", (dialog, which) -> {
                session.clear();
                volverAlLogin();
            })
            .show();
    }

    private void volverAlLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
