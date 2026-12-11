package com.ropcti.movil;

import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import java.util.List;

public class Ui {

    public static void ponerOpciones(Context context, Spinner spinner, List<String> opciones) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
            context, android.R.layout.simple_spinner_item, opciones);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }
}
