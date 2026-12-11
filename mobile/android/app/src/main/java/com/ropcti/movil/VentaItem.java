package com.ropcti.movil;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

public class VentaItem {

    public static View crear(LayoutInflater inflater, ViewGroup parent, Models.Venta venta) {
        View view = inflater.inflate(R.layout.item_venta, parent, false);
        bind(view, venta);

        return view;
    }

    public static void bind(View view, Models.Venta venta) {
        Context context = view.getContext();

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
            estado.setTextColor(context.getColor(R.color.amber));
        } else if (Db.ESTADO_ERROR.equals(venta.syncState)) {
            estado.setText("No se subió: " + venta.error);
            estado.setTextColor(context.getColor(R.color.red));
        } else {
            String factura = venta.numeroFactura == null ? "" : venta.numeroFactura;
            estado.setText(factura.isEmpty() ? "Sincronizada" : "Sincronizada · " + factura);
            estado.setTextColor(context.getColor(R.color.green));
        }
    }
}
