package com.ropcti.movil;

public class Models {

    public static class Paciente {
        public String uuid = "";
        public int serverId;
        public String nombres = "";
        public String apellidos = "";
        public String nombreCompleto = "";
        public String tipoDocumento = "Cédula de identidad";
        public String numeroDocumento = "";
        public String fechaNacimiento = "";
        public String sexo = "";
        public String telefono = "";
        public String email = "";
        public String direccion = "";
        public String alergias = "";
        public String observaciones = "";
        public String syncState = "synced";
    }

    public static class Marco {
        public int id;
        public String codigo = "";
        public String marca = "";
        public String modelo = "";
        public String nombreCompleto = "";
        public String color = "";
        public double precio;
        public int stock;
        public String fotoUrl = "";
    }

    public static class Luna {
        public int id;
        public String nombre = "";
        public String tipoLabel = "";
        public double precio;
    }

    public static class Proteccion {
        public int id;
        public String nombre = "";
        public double precio;
    }

    public static class Venta {
        public String uuid = "";
        public String pacienteUuid = "";
        public String pacienteNombre = "";
        public int marcoId;
        public String marcoNombre = "";
        public int lunaId;
        public String lunaNombre = "";
        public String proteccionesIds = "";
        public String proteccionesNombre = "";
        public int cantidad = 1;
        public double subtotal;
        public double descuento;
        public double total;
        public String metodoPago = "efectivo";
        public String estado = "pendiente";
        public String fecha = "";
        public String notas = "";
        public String codigo = "";
        public String numeroFactura = "";
        public String syncState = "pendiente";
        public String error = "";
    }
}
