package com.ropcti.movil;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_VENTA = 1001;
    private static final int REQUEST_PACIENTE = 1002;

    private Session session;
    private Db db;

    private TextView userLabel;
    private TextView syncStatus;
    private TextView emptyView;
    private ListView listVentas;
    private Button btnSync;

    private final List<Models.Venta> ventas = new ArrayList<>();
    private VentaAdapter adapter;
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
        listVentas = findViewById(R.id.listVentas);
        btnSync = findViewById(R.id.btnSync);

        adapter = new VentaAdapter();
        listVentas.setAdapter(adapter);

        findViewById(R.id.btnNuevaVenta).setOnClickListener(view ->
            startActivityForResult(new Intent(this, VentaActivity.class), REQUEST_VENTA));

        findViewById(R.id.btnNuevoPaciente).setOnClickListener(view ->
            startActivityForResult(new Intent(this, PacienteActivity.class), REQUEST_PACIENTE));

        btnSync.setOnClickListener(view -> sincronizar());
        findViewById(R.id.btnSalir).setOnClickListener(view -> cerrarSesion());

        mostrarUsuario();
        cargarVentas();
        sincronizar();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (session != null && session.isLogged()) {
            mostrarUsuario();
            cargarVentas();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode == RESULT_OK) {
            cargarVentas();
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

    private void cargarVentas() {
        ventas.clear();
        ventas.addAll(db.ventas());
        adapter.notifyDataSetChanged();

        emptyView.setVisibility(ventas.isEmpty() ? View.VISIBLE : View.GONE);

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

            cargarVentas();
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

    private class VentaAdapter extends BaseAdapter {

        @Override
        public int getCount() {
            return ventas.size();
        }

        @Override
        public Object getItem(int position) {
            return ventas.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;

            if (view == null) {
                view = getLayoutInflater().inflate(R.layout.item_venta, parent, false);
            }

            Models.Venta venta = ventas.get(position);

            TextView titulo = view.findViewById(R.id.ventaTitulo);
            TextView total = view.findViewById(R.id.ventaTotal);
            TextView detalle = view.findViewById(R.id.ventaDetalle);
            TextView estado = view.findViewById(R.id.ventaEstado);

            titulo.setText(venta.pacienteNombre.isEmpty() ? "Paciente" : venta.pacienteNombre);
            total.setText(Formato.money(venta.total));

            StringBuilder linea = new StringBuilder();
            linea.append(Formato.fechaBonita(venta.fecha));

            if (!venta.lunaNombre.isEmpty()) {
                linea.append(" · ").append(venta.lunaNombre);
            }

            if (!venta.marcoNombre.isEmpty()) {
                linea.append(" · ").append(venta.marcoNombre);
            }

            linea.append(" · x").append(venta.cantidad);
            detalle.setText(linea.toString());

            if (Db.ESTADO_PENDIENTE.equals(venta.syncState)) {
                estado.setText("Pendiente de subir");
                estado.setTextColor(getColor(R.color.amber));
            } else if (Db.ESTADO_ERROR.equals(venta.syncState)) {
                estado.setText("No se subió: " + venta.error);
                estado.setTextColor(getColor(R.color.red));
            } else {
                String factura = venta.numeroFactura == null ? "" : venta.numeroFactura;
                estado.setText(factura.isEmpty() ? "Sincronizada" : "Sincronizada · " + factura);
                estado.setTextColor(getColor(R.color.green));
            }

            return view;
        }
    }
}
