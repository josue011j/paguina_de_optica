package com.ropcti.movil;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;

import java.util.List;

public class VentaListAdapter extends BaseAdapter {

    private final List<Models.Venta> ventas;
    private final LayoutInflater inflater;

    public VentaListAdapter(Context context, List<Models.Venta> ventas) {
        this.ventas = ventas;
        this.inflater = LayoutInflater.from(context);
    }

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
            view = inflater.inflate(R.layout.item_venta, parent, false);
        }

        VentaItem.bind(view, ventas.get(position));

        return view;
    }
}
