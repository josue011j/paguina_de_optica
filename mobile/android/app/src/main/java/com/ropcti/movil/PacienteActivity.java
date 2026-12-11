package com.ropcti.movil;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Arrays;
import java.util.regex.Pattern;

public class PacienteActivity extends AppCompatActivity {

    private static final String[] TIPOS = {"Cédula de identidad", "Pasaporte", "RUC"};
    private static final String[] SEXOS = {"No especifica", "Masculino", "Femenino", "Otro"};
    private static final Pattern FECHA = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private Db db;

    private EditText nombresInput;
    private EditText apellidosInput;
    private EditText numeroInput;
    private EditText telefonoInput;
    private EditText emailInput;
    private EditText fechaInput;
    private EditText direccionInput;
    private EditText alergiasInput;
    private EditText observacionesInput;
    private Spinner tipoSpinner;
    private Spinner sexoSpinner;
    private TextView errorLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_paciente);

        db = new Db(this);

        nombresInput = findViewById(R.id.nombresInput);
        apellidosInput = findViewById(R.id.apellidosInput);
        numeroInput = findViewById(R.id.numeroInput);
        telefonoInput = findViewById(R.id.telefonoInput);
        emailInput = findViewById(R.id.emailInput);
        fechaInput = findViewById(R.id.fechaInput);
        direccionInput = findViewById(R.id.direccionInput);
        alergiasInput = findViewById(R.id.alergiasInput);
        observacionesInput = findViewById(R.id.observacionesInput);
        tipoSpinner = findViewById(R.id.tipoSpinner);
        sexoSpinner = findViewById(R.id.sexoSpinner);
        errorLabel = findViewById(R.id.errorLabel);

        Ui.ponerOpciones(this, tipoSpinner, Arrays.asList(TIPOS));
        Ui.ponerOpciones(this, sexoSpinner, Arrays.asList(SEXOS));

        findViewById(R.id.btnGuardar).setOnClickListener(view -> guardar());
    }

    private void guardar() {
        errorLabel.setVisibility(View.GONE);

        String nombres = nombresInput.getText().toString().trim();
        String apellidos = apellidosInput.getText().toString().trim();
        String numero = numeroInput.getText().toString().trim();

        if (nombres.isEmpty() || apellidos.isEmpty()) {
            mostrarError("Escribe nombres y apellidos.");
            return;
        }

        if (numero.isEmpty()) {
            mostrarError("Escribe el número de documento.");
            return;
        }

        String fecha = fechaInput.getText().toString().trim();
        if (!fecha.isEmpty() && !FECHA.matcher(fecha).matches()) {
            mostrarError("La fecha de nacimiento debe tener el formato AAAA-MM-DD.");
            return;
        }

        String email = emailInput.getText().toString().trim();
        if (!email.isEmpty() && !email.contains("@")) {
            mostrarError("El correo no parece válido.");
            return;
        }

        Models.Paciente paciente = new Models.Paciente();
        paciente.uuid = Formato.uuid();
        paciente.nombres = nombres;
        paciente.apellidos = apellidos;
        paciente.nombreCompleto = (nombres + " " + apellidos).trim();
        paciente.tipoDocumento = TIPOS[tipoSpinner.getSelectedItemPosition()];
        paciente.numeroDocumento = numero;
        paciente.fechaNacimiento = fecha;
        paciente.sexo = sexoSpinner.getSelectedItemPosition() == 0 ? "" : SEXOS[sexoSpinner.getSelectedItemPosition()];
        paciente.telefono = telefonoInput.getText().toString().trim();
        paciente.email = email;
        paciente.direccion = direccionInput.getText().toString().trim();
        paciente.alergias = alergiasInput.getText().toString().trim();
        paciente.observaciones = observacionesInput.getText().toString().trim();
        paciente.syncState = Db.ESTADO_PENDIENTE;

        db.insertarPaciente(paciente);

        Toast.makeText(this, "Paciente guardado. Se subirá al sincronizar.", Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    private void mostrarError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisibility(View.VISIBLE);
    }
}
