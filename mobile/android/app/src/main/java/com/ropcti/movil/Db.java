package com.ropcti.movil;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class Db extends SQLiteOpenHelper {

    public static final String ESTADO_PENDIENTE = "pendiente";
    public static final String ESTADO_ERROR = "error";
    public static final String ESTADO_SINCRONIZADO = "synced";

    public Db(Context context) {
        super(context, "optica_movil.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE pacientes (" +
            "uuid TEXT PRIMARY KEY, server_id INTEGER, nombres TEXT, apellidos TEXT, " +
            "tipo_documento TEXT, numero_documento TEXT, fecha_nacimiento TEXT, sexo TEXT, " +
            "telefono TEXT, email TEXT, direccion TEXT, alergias TEXT, observaciones TEXT, " +
            "activo INTEGER DEFAULT 1, sync_state TEXT DEFAULT 'synced', updated_at TEXT)");

        db.execSQL("CREATE TABLE marcos (" +
            "id INTEGER PRIMARY KEY, codigo TEXT, marca TEXT, modelo TEXT, nombre_completo TEXT, " +
            "color TEXT, precio REAL, stock INTEGER, foto_url TEXT)");

        db.execSQL("CREATE TABLE lunas (" +
            "id INTEGER PRIMARY KEY, nombre TEXT, tipo_label TEXT, precio REAL)");

        db.execSQL("CREATE TABLE protecciones (" +
            "id INTEGER PRIMARY KEY, nombre TEXT, precio REAL)");

        db.execSQL("CREATE TABLE ventas (" +
            "uuid TEXT PRIMARY KEY, paciente_uuid TEXT, paciente_nombre TEXT, " +
            "marco_id INTEGER, marco_nombre TEXT, luna_id INTEGER, luna_nombre TEXT, " +
            "protecciones_ids TEXT, protecciones_nombre TEXT, cantidad INTEGER, " +
            "subtotal REAL, descuento REAL, total REAL, metodo_pago TEXT, estado TEXT, " +
            "fecha TEXT, notas TEXT, codigo TEXT, numero_factura TEXT, " +
            "sync_state TEXT, error TEXT, created_at TEXT, updated_at TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Primera versión: no hay migraciones locales todavía.
    }

    public void guardarCatalogo(JSONArray marcos, JSONArray lunas, JSONArray protecciones) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();

        try {
            db.delete("marcos", null, null);
            db.delete("lunas", null, null);
            db.delete("protecciones", null, null);

            if (marcos != null) {
                for (int i = 0; i < marcos.length(); i++) {
                    JSONObject item = marcos.optJSONObject(i);
                    if (item == null) {
                        continue;
                    }
                    ContentValues values = new ContentValues();
                    values.put("id", item.optInt("id"));
                    values.put("codigo", item.optString("codigo", ""));
                    values.put("marca", item.optString("marca", ""));
                    values.put("modelo", item.optString("modelo", ""));
                    values.put("nombre_completo", item.optString("nombre_completo", ""));
                    values.put("color", item.optString("color", ""));
                    values.put("precio", item.optDouble("precio", 0));
                    values.put("stock", item.optInt("stock", 0));
                    values.put("foto_url", item.optString("foto_url", ""));
                    db.insert("marcos", null, values);
                }
            }

            if (lunas != null) {
                for (int i = 0; i < lunas.length(); i++) {
                    JSONObject item = lunas.optJSONObject(i);
                    if (item == null) {
                        continue;
                    }
                    ContentValues values = new ContentValues();
                    values.put("id", item.optInt("id"));
                    values.put("nombre", item.optString("nombre", ""));
                    values.put("tipo_label", item.optString("tipo_label", ""));
                    values.put("precio", item.optDouble("precio", 0));
                    db.insert("lunas", null, values);
                }
            }

            if (protecciones != null) {
                for (int i = 0; i < protecciones.length(); i++) {
                    JSONObject item = protecciones.optJSONObject(i);
                    if (item == null) {
                        continue;
                    }
                    ContentValues values = new ContentValues();
                    values.put("id", item.optInt("id"));
                    values.put("nombre", item.optString("nombre", ""));
                    values.put("precio", item.optDouble("precio", 0));
                    db.insert("protecciones", null, values);
                }
            }

            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void guardarPacientes(JSONArray pacientes) {
        if (pacientes == null) {
            return;
        }

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();

        try {
            for (int i = 0; i < pacientes.length(); i++) {
                JSONObject item = pacientes.optJSONObject(i);
                if (item == null) {
                    continue;
                }

                String uuid = item.optString("uuid", "");
                if (uuid.isEmpty()) {
                    continue;
                }

                String deletedAt = item.optString("deleted_at", "");
                if (!deletedAt.isEmpty() && !"null".equals(deletedAt)) {
                    db.delete("pacientes", "uuid = ? AND sync_state = ?", new String[]{uuid, ESTADO_SINCRONIZADO});
                    continue;
                }

                if (ESTADO_PENDIENTE.equals(obtenerEstado(db, "pacientes", uuid))) {
                    continue;
                }

                ContentValues values = patientValues(item);
                values.put("uuid", uuid);
                values.put("sync_state", ESTADO_SINCRONIZADO);
                db.insertWithOnConflict("pacientes", null, values, SQLiteDatabase.CONFLICT_REPLACE);
            }

            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void guardarVentas(JSONArray ventas) {
        if (ventas == null) {
            return;
        }

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();

        try {
            for (int i = 0; i < ventas.length(); i++) {
                JSONObject item = ventas.optJSONObject(i);
                if (item == null) {
                    continue;
                }

                String uuid = item.optString("uuid", "");
                if (uuid.isEmpty()) {
                    continue;
                }

                String estadoLocal = obtenerEstado(db, "ventas", uuid);
                if (ESTADO_PENDIENTE.equals(estadoLocal) || ESTADO_ERROR.equals(estadoLocal)) {
                    continue;
                }

                JSONArray protecciones = item.optJSONArray("protecciones");
                StringBuilder nombres = new StringBuilder();
                if (protecciones != null) {
                    for (int j = 0; j < protecciones.length(); j++) {
                        if (j > 0) {
                            nombres.append(", ");
                        }
                        nombres.append(protecciones.optString(j));
                    }
                }

                ContentValues values = new ContentValues();
                values.put("uuid", uuid);
                values.put("paciente_uuid", item.optString("paciente_uuid", ""));
                values.put("paciente_nombre", item.optString("paciente_nombre", ""));
                values.put("marco_nombre", item.optString("marco", ""));
                values.put("luna_nombre", item.optString("luna", ""));
                values.put("protecciones_nombre", nombres.toString());
                values.put("cantidad", item.optInt("cantidad", 1));
                values.put("subtotal", item.optDouble("subtotal", 0));
                values.put("descuento", item.optDouble("descuento", 0));
                values.put("total", item.optDouble("total", 0));
                values.put("metodo_pago", item.optString("metodo_pago", "efectivo"));
                values.put("estado", item.optString("estado", "pendiente"));
                values.put("fecha", item.optString("fecha", ""));
                values.put("notas", item.optString("notas", ""));
                values.put("codigo", item.optString("codigo", ""));
                values.put("numero_factura", item.optString("numero_factura", ""));
                values.put("sync_state", ESTADO_SINCRONIZADO);
                values.put("error", "");
                values.put("updated_at", item.optString("updated_at", ""));
                values.put("created_at", Formato.nowIso());
                db.insertWithOnConflict("ventas", null, values, SQLiteDatabase.CONFLICT_REPLACE);
            }

            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<Models.Paciente> pacientes() {
        List<Models.Paciente> lista = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
            "SELECT * FROM pacientes WHERE activo = 1 ORDER BY apellidos, nombres", null);

        while (cursor.moveToNext()) {
            lista.add(pacienteDesdeCursor(cursor));
        }
        cursor.close();

        return lista;
    }

    public List<Models.Marco> marcos() {
        List<Models.Marco> lista = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM marcos ORDER BY nombre_completo", null);

        while (cursor.moveToNext()) {
            Models.Marco marco = new Models.Marco();
            marco.id = cursor.getInt(cursor.getColumnIndexOrThrow("id"));
            marco.codigo = texto(cursor, "codigo");
            marco.marca = texto(cursor, "marca");
            marco.modelo = texto(cursor, "modelo");
            marco.nombreCompleto = texto(cursor, "nombre_completo");
            marco.color = texto(cursor, "color");
            marco.precio = cursor.getDouble(cursor.getColumnIndexOrThrow("precio"));
            marco.stock = cursor.getInt(cursor.getColumnIndexOrThrow("stock"));
            marco.fotoUrl = texto(cursor, "foto_url");
            lista.add(marco);
        }
        cursor.close();

        return lista;
    }

    public List<Models.Luna> lunas() {
        List<Models.Luna> lista = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM lunas ORDER BY nombre", null);

        while (cursor.moveToNext()) {
            Models.Luna luna = new Models.Luna();
            luna.id = cursor.getInt(cursor.getColumnIndexOrThrow("id"));
            luna.nombre = texto(cursor, "nombre");
            luna.tipoLabel = texto(cursor, "tipo_label");
            luna.precio = cursor.getDouble(cursor.getColumnIndexOrThrow("precio"));
            lista.add(luna);
        }
        cursor.close();

        return lista;
    }

    public List<Models.Proteccion> protecciones() {
        List<Models.Proteccion> lista = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM protecciones ORDER BY nombre", null);

        while (cursor.moveToNext()) {
            Models.Proteccion proteccion = new Models.Proteccion();
            proteccion.id = cursor.getInt(cursor.getColumnIndexOrThrow("id"));
            proteccion.nombre = texto(cursor, "nombre");
            proteccion.precio = cursor.getDouble(cursor.getColumnIndexOrThrow("precio"));
            lista.add(proteccion);
        }
        cursor.close();

        return lista;
    }

    public List<Models.Venta> ventas() {
        List<Models.Venta> lista = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM ventas ORDER BY fecha DESC, created_at DESC", null);

        while (cursor.moveToNext()) {
            lista.add(ventaDesdeCursor(cursor));
        }
        cursor.close();

        return lista;
    }

    public List<Models.Paciente> pacientesPendientes() {
        List<Models.Paciente> lista = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
            "SELECT * FROM pacientes WHERE sync_state = ? ORDER BY updated_at LIMIT 100",
            new String[]{ESTADO_PENDIENTE});

        while (cursor.moveToNext()) {
            lista.add(pacienteDesdeCursor(cursor));
        }
        cursor.close();

        return lista;
    }

    public List<Models.Venta> ventasPendientes() {
        List<Models.Venta> lista = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
            "SELECT * FROM ventas WHERE sync_state = ? ORDER BY created_at LIMIT 100",
            new String[]{ESTADO_PENDIENTE});

        while (cursor.moveToNext()) {
            lista.add(ventaDesdeCursor(cursor));
        }
        cursor.close();

        return lista;
    }

    public void insertarPaciente(Models.Paciente paciente) {
        ContentValues values = new ContentValues();
        values.put("uuid", paciente.uuid);
        values.put("server_id", paciente.serverId);
        values.put("nombres", paciente.nombres);
        values.put("apellidos", paciente.apellidos);
        values.put("tipo_documento", paciente.tipoDocumento);
        values.put("numero_documento", paciente.numeroDocumento);
        values.put("fecha_nacimiento", paciente.fechaNacimiento);
        values.put("sexo", paciente.sexo);
        values.put("telefono", paciente.telefono);
        values.put("email", paciente.email);
        values.put("direccion", paciente.direccion);
        values.put("alergias", paciente.alergias);
        values.put("observaciones", paciente.observaciones);
        values.put("activo", 1);
        values.put("sync_state", ESTADO_PENDIENTE);
        values.put("updated_at", Formato.nowIso());

        getWritableDatabase().insertWithOnConflict(
            "pacientes", null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void insertarVenta(Models.Venta venta) {
        ContentValues values = new ContentValues();
        values.put("uuid", venta.uuid);
        values.put("paciente_uuid", venta.pacienteUuid);
        values.put("paciente_nombre", venta.pacienteNombre);
        values.put("marco_id", venta.marcoId);
        values.put("marco_nombre", venta.marcoNombre);
        values.put("luna_id", venta.lunaId);
        values.put("luna_nombre", venta.lunaNombre);
        values.put("protecciones_ids", venta.proteccionesIds);
        values.put("protecciones_nombre", venta.proteccionesNombre);
        values.put("cantidad", venta.cantidad);
        values.put("subtotal", venta.subtotal);
        values.put("descuento", venta.descuento);
        values.put("total", venta.total);
        values.put("metodo_pago", venta.metodoPago);
        values.put("estado", venta.estado);
        values.put("fecha", venta.fecha);
        values.put("notas", venta.notas);
        values.put("codigo", "");
        values.put("numero_factura", "");
        values.put("sync_state", ESTADO_PENDIENTE);
        values.put("error", "");
        values.put("created_at", Formato.nowIso());
        values.put("updated_at", Formato.nowIso());

        getWritableDatabase().insertWithOnConflict(
            "ventas", null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void marcarPacienteSincronizado(String uuid, int serverId, String updatedAt) {
        ContentValues values = new ContentValues();
        values.put("server_id", serverId);
        values.put("sync_state", ESTADO_SINCRONIZADO);
        values.put("updated_at", updatedAt);
        getWritableDatabase().update("pacientes", values, "uuid = ?", new String[]{uuid});
    }

    public void adoptarPaciente(String localUuid, String serverUuid, int serverId, String updatedAt) {
        if (localUuid == null || localUuid.equals(serverUuid)) {
            marcarPacienteSincronizado(localUuid, serverId, updatedAt);
            return;
        }

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();

        try {
            db.delete("pacientes", "uuid = ?", new String[]{serverUuid});

            ContentValues values = new ContentValues();
            values.put("uuid", serverUuid);
            values.put("server_id", serverId);
            values.put("sync_state", ESTADO_SINCRONIZADO);
            values.put("updated_at", updatedAt);
            db.update("pacientes", values, "uuid = ?", new String[]{localUuid});

            ContentValues venta = new ContentValues();
            venta.put("paciente_uuid", serverUuid);
            db.update("ventas", venta, "paciente_uuid = ?", new String[]{localUuid});

            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void marcarVentaSincronizada(String uuid, String codigo, String factura, double total, String updatedAt) {
        ContentValues values = new ContentValues();
        values.put("codigo", codigo == null ? "" : codigo);
        values.put("numero_factura", factura == null ? "" : factura);
        values.put("total", total);
        values.put("sync_state", ESTADO_SINCRONIZADO);
        values.put("error", "");
        values.put("updated_at", updatedAt);
        getWritableDatabase().update("ventas", values, "uuid = ?", new String[]{uuid});
    }

    public void marcarVentaConError(String uuid, String error) {
        ContentValues values = new ContentValues();
        values.put("sync_state", ESTADO_ERROR);
        values.put("error", error == null ? "No se pudo subir la venta." : error);
        values.put("updated_at", Formato.nowIso());
        getWritableDatabase().update("ventas", values, "uuid = ?", new String[]{uuid});
    }

    public int contarPendientes() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
            "SELECT (SELECT COUNT(*) FROM pacientes WHERE sync_state = 'pendiente') + " +
                "(SELECT COUNT(*) FROM ventas WHERE sync_state = 'pendiente') AS total", null);
        int total = 0;
        if (cursor.moveToFirst()) {
            total = cursor.getInt(0);
        }
        cursor.close();

        return total;
    }

    private ContentValues patientValues(JSONObject item) {
        ContentValues values = new ContentValues();
        values.put("server_id", item.optInt("id", 0));
        values.put("nombres", item.optString("nombres", ""));
        values.put("apellidos", item.optString("apellidos", ""));
        values.put("tipo_documento", item.optString("tipo_documento", "Cédula de identidad"));
        values.put("numero_documento", item.optString("numero_documento", ""));
        values.put("fecha_nacimiento", item.optString("fecha_nacimiento", ""));
        values.put("sexo", item.optString("sexo", ""));
        values.put("telefono", item.optString("telefono", ""));
        values.put("email", item.optString("email", ""));
        values.put("direccion", item.optString("direccion", ""));
        values.put("alergias", item.optString("alergias", ""));
        values.put("observaciones", item.optString("observaciones", ""));
        values.put("activo", item.optBoolean("activo", true) ? 1 : 0);
        values.put("updated_at", item.optString("updated_at", ""));

        return values;
    }

    private Models.Paciente pacienteDesdeCursor(Cursor cursor) {
        Models.Paciente paciente = new Models.Paciente();
        paciente.uuid = texto(cursor, "uuid");
        paciente.serverId = cursor.getInt(cursor.getColumnIndexOrThrow("server_id"));
        paciente.nombres = texto(cursor, "nombres");
        paciente.apellidos = texto(cursor, "apellidos");
        paciente.nombreCompleto = (paciente.nombres + " " + paciente.apellidos).trim();
        paciente.tipoDocumento = texto(cursor, "tipo_documento");
        paciente.numeroDocumento = texto(cursor, "numero_documento");
        paciente.fechaNacimiento = texto(cursor, "fecha_nacimiento");
        paciente.sexo = texto(cursor, "sexo");
        paciente.telefono = texto(cursor, "telefono");
        paciente.email = texto(cursor, "email");
        paciente.direccion = texto(cursor, "direccion");
        paciente.alergias = texto(cursor, "alergias");
        paciente.observaciones = texto(cursor, "observaciones");
        paciente.syncState = texto(cursor, "sync_state");

        return paciente;
    }

    private Models.Venta ventaDesdeCursor(Cursor cursor) {
        Models.Venta venta = new Models.Venta();
        venta.uuid = texto(cursor, "uuid");
        venta.pacienteUuid = texto(cursor, "paciente_uuid");
        venta.pacienteNombre = texto(cursor, "paciente_nombre");
        venta.marcoId = cursor.getInt(cursor.getColumnIndexOrThrow("marco_id"));
        venta.marcoNombre = texto(cursor, "marco_nombre");
        venta.lunaId = cursor.getInt(cursor.getColumnIndexOrThrow("luna_id"));
        venta.lunaNombre = texto(cursor, "luna_nombre");
        venta.proteccionesIds = texto(cursor, "protecciones_ids");
        venta.proteccionesNombre = texto(cursor, "protecciones_nombre");
        venta.cantidad = cursor.getInt(cursor.getColumnIndexOrThrow("cantidad"));
        venta.subtotal = cursor.getDouble(cursor.getColumnIndexOrThrow("subtotal"));
        venta.descuento = cursor.getDouble(cursor.getColumnIndexOrThrow("descuento"));
        venta.total = cursor.getDouble(cursor.getColumnIndexOrThrow("total"));
        venta.metodoPago = texto(cursor, "metodo_pago");
        venta.estado = texto(cursor, "estado");
        venta.fecha = texto(cursor, "fecha");
        venta.notas = texto(cursor, "notas");
        venta.codigo = texto(cursor, "codigo");
        venta.numeroFactura = texto(cursor, "numero_factura");
        venta.syncState = texto(cursor, "sync_state");
        venta.error = texto(cursor, "error");

        return venta;
    }

    private String texto(Cursor cursor, String column) {
        int index = cursor.getColumnIndexOrThrow(column);
        String value = cursor.getString(index);

        return value == null ? "" : value;
    }

    private String obtenerEstado(SQLiteDatabase db, String table, String uuid) {
        Cursor cursor = db.rawQuery(
            "SELECT sync_state FROM " + table + " WHERE uuid = ?", new String[]{uuid});
        String estado = "";
        if (cursor.moveToFirst()) {
            estado = cursor.getString(0);
        }
        cursor.close();

        return estado == null ? "" : estado;
    }
}
