package com.ropcti.movil;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.List;

public class SyncManager {

    public interface Callback {
        void onDone(boolean ok, String message);
    }

    public static void sync(Context context, Callback callback) {
        Context app = context.getApplicationContext();

        new Thread(() -> {
            boolean ok = false;
            String message;
            Session session = new Session(app);

            try {
                if (!session.isLogged()) {
                    message = "Inicia sesión para sincronizar.";
                } else {
                    Api api = new Api(session.getServerUrl(), session.getToken());
                    Db db = new Db(app);

                    int pacientesSubidos = subirPacientes(api, db);
                    int ventasSubidas = subirVentas(api, db);

                    String since = session.getLastSync();
                    JSONObject data = since == null
                        ? api.get("/api/sync/bootstrap")
                        : api.get("/api/sync/cambios?since=" + URLEncoder.encode(since, "UTF-8"));

                    db.guardarCatalogo(
                        data.optJSONArray("marcos"),
                        data.optJSONArray("lunas"),
                        data.optJSONArray("protecciones"));
                    db.guardarPacientes(data.optJSONArray("pacientes"));
                    db.guardarVentas(data.optJSONArray("ventas"));

                    String serverTime = data.optString("server_time", "");
                    if (!serverTime.isEmpty()) {
                        session.setLastSync(serverTime);
                    }

                    int pendientes = db.contarPendientes();

                    StringBuilder texto = new StringBuilder("Sincronizado");
                    if (pacientesSubidos > 0) {
                        texto.append(" · ").append(pacientesSubidos).append(" paciente(s) subido(s)");
                    }
                    if (ventasSubidas > 0) {
                        texto.append(" · ").append(ventasSubidas).append(" venta(s) subida(s)");
                    }
                    if (pendientes > 0) {
                        texto.append(" · ").append(pendientes).append(" pendiente(s)");
                    }
                    if (pacientesSubidos == 0 && ventasSubidas == 0) {
                        texto.append(" · todo al día");
                    }

                    ok = true;
                    message = texto.toString();
                }
            } catch (Api.ApiException exception) {
                if (exception.code == 401) {
                    session.clear();
                }
                message = exception.getMessage();
            } catch (Exception exception) {
                message = "Sin conexión con el servidor. Los datos quedan guardados en el teléfono.";
            }

            final boolean resultOk = ok;
            final String resultMessage = message;

            if (callback != null) {
                new Handler(Looper.getMainLooper()).post(() -> callback.onDone(resultOk, resultMessage));
            }
        }).start();
    }

    private static int subirPacientes(Api api, Db db) throws Exception {
        List<Models.Paciente> pendientes = db.pacientesPendientes();
        if (pendientes.isEmpty()) {
            return 0;
        }

        JSONArray array = new JSONArray();

        for (Models.Paciente paciente : pendientes) {
            JSONObject item = new JSONObject();
            item.put("uuid", paciente.uuid);
            item.put("nombres", paciente.nombres);
            item.put("apellidos", paciente.apellidos);
            item.put("tipo_documento", paciente.tipoDocumento);
            item.put("numero_documento", paciente.numeroDocumento);
            if (!paciente.fechaNacimiento.isEmpty()) {
                item.put("fecha_nacimiento", paciente.fechaNacimiento);
            }
            item.put("sexo", paciente.sexo);
            item.put("telefono", paciente.telefono);
            item.put("email", paciente.email);
            item.put("direccion", paciente.direccion);
            item.put("alergias", paciente.alergias);
            item.put("observaciones", paciente.observaciones);
            array.put(item);
        }

        JSONObject body = new JSONObject();
        body.put("pacientes", array);

        JSONObject response = api.post("/api/sync/pacientes", body);
        JSONArray resultados = response.optJSONArray("resultados");
        int subidos = 0;

        if (resultados != null) {
            for (int i = 0; i < resultados.length(); i++) {
                JSONObject resultado = resultados.optJSONObject(i);
                if (resultado == null) {
                    continue;
                }

                String uuid = resultado.optString("uuid", "");
                String status = resultado.optString("status", "");

                if ("created".equals(status) || "exists".equals(status)) {
                    db.marcarPacienteSincronizado(uuid, resultado.optInt("id", 0), Formato.nowIso());
                    subidos++;
                } else if ("duplicate".equals(status)) {
                    db.adoptarPaciente(
                        uuid,
                        resultado.optString("exists_uuid", uuid),
                        resultado.optInt("id", 0),
                        Formato.nowIso());
                    subidos++;
                }
            }
        }

        return subidos;
    }

    private static int subirVentas(Api api, Db db) throws Exception {
        List<Models.Venta> pendientes = db.ventasPendientes();
        if (pendientes.isEmpty()) {
            return 0;
        }

        JSONArray array = new JSONArray();

        for (Models.Venta venta : pendientes) {
            JSONObject item = new JSONObject();
            item.put("uuid", venta.uuid);
            item.put("paciente_uuid", venta.pacienteUuid);
            if (venta.marcoId > 0) {
                item.put("marco_id", venta.marcoId);
            }
            item.put("luna_id", venta.lunaId);
            item.put("protecciones", idsProtecciones(venta.proteccionesIds));
            item.put("cantidad", venta.cantidad);
            item.put("descuento", venta.descuento);
            item.put("metodo_pago", venta.metodoPago);
            item.put("estado", venta.estado);
            item.put("fecha", venta.fecha);
            item.put("notas", venta.notas);
            array.put(item);
        }

        JSONObject body = new JSONObject();
        body.put("ventas", array);

        JSONObject response = api.post("/api/sync/ventas", body);
        JSONArray resultados = response.optJSONArray("resultados");
        int subidas = 0;

        if (resultados != null) {
            for (int i = 0; i < resultados.length(); i++) {
                JSONObject resultado = resultados.optJSONObject(i);
                if (resultado == null) {
                    continue;
                }

                String uuid = resultado.optString("uuid", "");
                String status = resultado.optString("status", "");

                if ("created".equals(status) || "exists".equals(status)) {
                    db.marcarVentaSincronizada(
                        uuid,
                        resultado.optString("codigo", ""),
                        resultado.optString("numero_factura", ""),
                        resultado.optDouble("total", 0),
                        Formato.nowIso());
                    subidas++;
                } else {
                    db.marcarVentaConError(uuid, resultado.optString("error", ""));
                }
            }
        }

        return subidas;
    }

    private static JSONArray idsProtecciones(String ids) throws Exception {
        JSONArray array = new JSONArray();

        if (ids == null || ids.trim().isEmpty()) {
            return array;
        }

        for (String part : ids.split(",")) {
            String limpio = part.trim();
            if (!limpio.isEmpty()) {
                array.put(Integer.parseInt(limpio));
            }
        }

        return array;
    }
}
