package com.ropcti.movil;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

public class VentaActivity extends AppCompatActivity {

    private static final String[] METODOS = {"efectivo", "tarjeta", "transferencia", "yape_plin"};
    private static final String[] METODOS_LABEL = {"Efectivo", "Tarjeta", "Transferencia", "Yape / Plin"};
    private static final String[] ESTADOS = {"pendiente", "en_proceso", "entregado", "cancelado"};
    private static final String[] ESTADOS_LABEL = {"Pendiente", "En proceso", "Entregado", "Cancelado"};

    private Db db;

    private Spinner pacienteSpinner;
    private Spinner marcoSpinner;
    private Spinner lunaSpinner;
    private Spinner metodoSpinner;
    private Spinner estadoSpinner;

    private LinearLayout proteccionesContainer;
    private EditText cantidadInput;
    private EditText descuentoInput;
    private EditText notasInput;
    private TextView totalLabel;
    private TextView baseLabel;
    private TextView ivaLabel;
    private TextView errorLabel;

    private final List<Models.Paciente> pacientes = new ArrayList<>();
    private final List<Models.Marco> marcos = new ArrayList<>();
    private final List<Models.Luna> lunas = new ArrayList<>();
    private final List<Models.Proteccion> protecciones = new ArrayList<>();
    private final List<CheckBox> checks = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_venta);

        db = new Db(this);

        pacienteSpinner = findViewById(R.id.pacienteSpinner);
        marcoSpinner = findViewById(R.id.marcoSpinner);
        lunaSpinner = findViewById(R.id.lunaSpinner);
        metodoSpinner = findViewById(R.id.metodoSpinner);
        estadoSpinner = findViewById(R.id.estadoSpinner);
        proteccionesContainer = findViewById(R.id.proteccionesContainer);
        cantidadInput = findViewById(R.id.cantidadInput);
        descuentoInput = findViewById(R.id.descuentoInput);
        notasInput = findViewById(R.id.notasInput);
        totalLabel = findViewById(R.id.totalLabel);
        baseLabel = findViewById(R.id.baseLabel);
        ivaLabel = findViewById(R.id.ivaLabel);
        errorLabel = findViewById(R.id.errorLabel);

        cargarDatos();
        configurarListeners();

        findViewById(R.id.btnGuardar).setOnClickListener(view -> guardar());
    }

    private void cargarDatos() {
        pacientes.addAll(db.pacientes());

        List<String> etiquetasPacientes = new ArrayList<>();
        for (Models.Paciente paciente : pacientes) {
            etiquetasPacientes.add(paciente.nombreCompleto + " · " + paciente.numeroDocumento);
        }
        if (etiquetasPacientes.isEmpty()) {
            etiquetasPacientes.add("No hay pacientes registrados");
        }
        Ui.ponerOpciones(this, pacienteSpinner, etiquetasPacientes);

        marcos.addAll(db.marcos());
        marcos.removeIf(marco -> marco.stock <= 0);

        List<String> etiquetasMarcos = new ArrayList<>();
        etiquetasMarcos.add("— Sin marco (solo luna) —");
        for (Models.Marco marco : marcos) {
            etiquetasMarcos.add(marco.nombreCompleto + " · " + Formato.money(marco.precio) + " · stock " + marco.stock);
        }
        Ui.ponerOpciones(this, marcoSpinner, etiquetasMarcos);

        lunas.addAll(db.lunas());
        List<String> etiquetasLunas = new ArrayList<>();
        for (Models.Luna luna : lunas) {
            etiquetasLunas.add(luna.nombre + " · " + Formato.money(luna.precio));
        }
        if (etiquetasLunas.isEmpty()) {
            etiquetasLunas.add("Sin lunas: sincroniza primero");
        }
        Ui.ponerOpciones(this, lunaSpinner, etiquetasLunas);

        protecciones.addAll(db.protecciones());

        if (protecciones.isEmpty()) {
            TextView vacio = new TextView(this);
            vacio.setText("No hay protecciones registradas.");
            vacio.setTextColor(getColor(R.color.slate_600));
            vacio.setTextSize(13);
            proteccionesContainer.addView(vacio);
        }

        for (Models.Proteccion proteccion : protecciones) {
            CheckBox check = new CheckBox(this);
            check.setText(proteccion.nombre + " · " + Formato.money(proteccion.precio));
            check.setTextColor(getColor(R.color.slate_900));
            check.setTextSize(14);
            check.setPadding(0, 6, 0, 6);
            checks.add(check);
            proteccionesContainer.addView(check);
        }

        Ui.ponerOpciones(this, metodoSpinner, java.util.Arrays.asList(METODOS_LABEL));
        Ui.ponerOpciones(this, estadoSpinner, java.util.Arrays.asList(ESTADOS_LABEL));

        actualizarTotal();
    }

    private void configurarListeners() {
        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                actualizarTotal();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };

        marcoSpinner.setOnItemSelectedListener(listener);
        lunaSpinner.setOnItemSelectedListener(listener);

        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                actualizarTotal();
            }

            @Override
            public void afterTextChanged(Editable editable) {
            }
        };

        cantidadInput.addTextChangedListener(watcher);
        descuentoInput.addTextChangedListener(watcher);

        for (CheckBox check : checks) {
            check.setOnCheckedChangeListener((buttonView, isChecked) -> actualizarTotal());
        }
    }

    private void actualizarTotal() {
        double unitario = 0;

        int marcoPos = marcoSpinner.getSelectedItemPosition();
        if (marcoPos > 0 && marcoPos - 1 < marcos.size()) {
            unitario += marcos.get(marcoPos - 1).precio;
        }

        int lunaPos = lunaSpinner.getSelectedItemPosition();
        if (lunaPos >= 0 && lunaPos < lunas.size()) {
            unitario += lunas.get(lunaPos).precio;
        }

        for (int i = 0; i < checks.size(); i++) {
            if (checks.get(i).isChecked()) {
                unitario += protecciones.get(i).precio;
            }
        }

        int cantidad = entero(cantidadInput.getText().toString(), 1);
        if (cantidad < 1) {
            cantidad = 1;
        }

        double subtotal = unitario * cantidad;
        double descuento = decimal(descuentoInput.getText().toString(), 0);
        if (descuento < 0) {
            descuento = 0;
        }
        if (descuento > subtotal) {
            descuento = subtotal;
        }

        double total = Math.max(0, subtotal - descuento);
        double base = Math.round((total / 1.15) * 100) / 100.0;
        double iva = Math.round((total - base) * 100) / 100.0;

        totalLabel.setText(Formato.money(total));
        baseLabel.setText("Base imponible (sin IVA): " + Formato.money(base));
        ivaLabel.setText("IVA 15% incluido: " + Formato.money(iva));
    }

    private void guardar() {
        errorLabel.setVisibility(View.GONE);

        if (pacientes.isEmpty()) {
            mostrarError("Primero registra un paciente con el botón «Nuevo paciente».");
            return;
        }

        if (lunas.isEmpty()) {
            mostrarError("No hay lunas cargadas. Toca «Sincronizar» y vuelve a intentar.");
            return;
        }

        int pacientePos = pacienteSpinner.getSelectedItemPosition();
        int lunaPos = lunaSpinner.getSelectedItemPosition();

        if (pacientePos < 0 || pacientePos >= pacientes.size()) {
            mostrarError("Selecciona un paciente.");
            return;
        }

        if (lunaPos < 0 || lunaPos >= lunas.size()) {
            mostrarError("Selecciona una luna.");
            return;
        }

        Models.Paciente paciente = pacientes.get(pacientePos);
        Models.Luna luna = lunas.get(lunaPos);

        Models.Marco marco = null;
        int marcoPos = marcoSpinner.getSelectedItemPosition();
        if (marcoPos > 0 && marcoPos - 1 < marcos.size()) {
            marco = marcos.get(marcoPos - 1);
        }

        StringBuilder ids = new StringBuilder();
        StringBuilder nombres = new StringBuilder();

        for (int i = 0; i < checks.size(); i++) {
            if (checks.get(i).isChecked()) {
                if (ids.length() > 0) {
                    ids.append(",");
                    nombres.append(", ");
                }
                ids.append(protecciones.get(i).id);
                nombres.append(protecciones.get(i).nombre);
            }
        }

        int cantidad = entero(cantidadInput.getText().toString(), 1);
        if (cantidad < 1) {
            cantidad = 1;
        }

        double unitario = (marco == null ? 0 : marco.precio) + luna.precio;
        for (int i = 0; i < checks.size(); i++) {
            if (checks.get(i).isChecked()) {
                unitario += protecciones.get(i).precio;
            }
        }

        double subtotal = unitario * cantidad;
        double descuento = decimal(descuentoInput.getText().toString(), 0);
        if (descuento < 0) {
            descuento = 0;
        }
        if (descuento > subtotal) {
            descuento = subtotal;
        }

        Models.Venta venta = new Models.Venta();
        venta.uuid = Formato.uuid();
        venta.pacienteUuid = paciente.uuid;
        venta.pacienteNombre = paciente.nombreCompleto;
        venta.marcoId = marco == null ? 0 : marco.id;
        venta.marcoNombre = marco == null ? "" : marco.nombreCompleto;
        venta.lunaId = luna.id;
        venta.lunaNombre = luna.nombre;
        venta.proteccionesIds = ids.toString();
        venta.proteccionesNombre = nombres.toString();
        venta.cantidad = cantidad;
        venta.subtotal = subtotal;
        venta.descuento = descuento;
        venta.total = Math.max(0, subtotal - descuento);
        venta.metodoPago = METODOS[metodoSpinner.getSelectedItemPosition()];
        venta.estado = ESTADOS[estadoSpinner.getSelectedItemPosition()];
        venta.fecha = Formato.hoy();
        venta.notas = notasInput.getText().toString().trim();
        venta.syncState = Db.ESTADO_PENDIENTE;

        db.insertarVenta(venta);

        Toast.makeText(this, "Venta guardada. Se subirá al sincronizar.", Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    private void mostrarError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisibility(View.VISIBLE);
    }

    private int entero(String value, int defecto) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception exception) {
            return defecto;
        }
    }

    private double decimal(String value, double defecto) {
        try {
            return Double.parseDouble(value.trim().replace(",", "."));
        } catch (Exception exception) {
            return defecto;
        }
    }
}
