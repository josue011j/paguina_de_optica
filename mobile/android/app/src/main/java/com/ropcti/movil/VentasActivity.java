package com.ropcti.movil;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

public class VentasActivity extends AppCompatActivity {

    private final List<Models.Venta> ventas = new ArrayList<>();
    private VentaListAdapter adapter;
    private TextView emptyView;
    private TextView resumen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ventas);

        emptyView = findViewById(R.id.emptyView);
        resumen = findViewById(R.id.ventasResumen);

        ListView listVentas = findViewById(R.id.listVentas);
        adapter = new VentaListAdapter(this, ventas);
        listVentas.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar();
    }

    private void cargar() {
        ventas.clear();
        ventas.addAll(new Db(this).ventas());
        adapter.notifyDataSetChanged();

        emptyView.setVisibility(ventas.isEmpty() ? View.VISIBLE : View.GONE);

        double total = 0;
        int pendientes = 0;

        for (Models.Venta venta : ventas) {
            total += venta.total;
            if (!Db.ESTADO_SINCRONIZADO.equals(venta.syncState)) {
                pendientes++;
            }
        }

        resumen.setText(ventas.size() + " venta(s) · " + Formato.money(total)
            + (pendientes > 0 ? " · " + pendientes + " sin subir" : ""));
    }
}
