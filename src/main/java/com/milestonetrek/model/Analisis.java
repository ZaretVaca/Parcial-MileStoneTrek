package com.milestonetrek.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * HU-11: resultado de analizar el historial de un viaje: integridad de la cadena de hashes, alertas y semáforo.
 * No se guarda en la base de datos: siempre se calcula a partir de los eventos, así no puede desincronizarse de ellos.
 * Lo produce {@link Viaje#analizar(List)}.
 */
public class Analisis {

    /** Semáforo del viaje: rojo si la integridad falla, el peso difiere más del 1 % o el precinto no coincide; amarillo si solo hay novedades. */
    public enum Semaforo {
        VERDE("Verde", "Sin alertas"), AMARILLO("Amarillo", "Con novedades"), ROJO("Rojo", "Requiere revisión");

        private final String etiqueta;
        private final String descripcion;
        Semaforo(String etiqueta, String descripcion) { this.etiqueta = etiqueta; this.descripcion = descripcion; }
        public String getEtiqueta() { return etiqueta; }
        public String getDescripcion() { return descripcion; }
    }

    /** Resultado de recorrer la cadena de hashes. */
    public static class Integridad {
        private final boolean valida;
        private final int eventosVerificados;
        private final int eventoRoto;
        private final String motivo;

        private Integridad(boolean valida, int eventosVerificados, int eventoRoto, String motivo) {
            this.valida = valida; this.eventosVerificados = eventosVerificados; this.eventoRoto = eventoRoto; this.motivo = motivo;
        }

        static Integridad correcta(int eventos) { return new Integridad(true, eventos, 0, null); }
        static Integridad rota(int verificados, int eventoRoto, String motivo) { return new Integridad(false, verificados, eventoRoto, motivo); }

        public boolean isValida() { return valida; }
        public int getEventosVerificados() { return eventosVerificados; }
        /** Número del primer evento donde se detectó el problema; 0 si no aplica a un evento concreto. */
        public int getEventoRoto() { return eventoRoto; }
        public String getMotivo() { return motivo; }
        public String getResumen() {
            return valida ? "Cadena íntegra: " + eventosVerificados + " eventos verificados." : motivo;
        }
    }

    public static class Alerta {
        public enum Tipo {
            DIFERENCIA_PESO("Diferencia de peso"), PRECINTO_DISTINTO("Precinto distinto"),
            NOVEDAD("Novedad"), INTEGRIDAD("Integridad");

            private final String etiqueta;
            Tipo(String etiqueta) { this.etiqueta = etiqueta; }
            public String getEtiqueta() { return etiqueta; }
        }

        private final Tipo tipo;
        private final Semaforo nivel;
        private final String mensaje;

        Alerta(Tipo tipo, Semaforo nivel, String mensaje) { this.tipo = tipo; this.nivel = nivel; this.mensaje = mensaje; }
        public Tipo getTipo() { return tipo; }
        public Semaforo getNivel() { return nivel; }
        public String getMensaje() { return mensaje; }
    }

    private final Integridad integridad;
    private final List<Alerta> alertas;
    private final Semaforo semaforo;

    Analisis(Integridad integridad, List<Alerta> alertas) {
        this.integridad = integridad;
        this.alertas = List.copyOf(alertas);
        Semaforo s = Semaforo.VERDE;
        for (Alerta a : alertas) {
            if (a.getNivel() == Semaforo.ROJO) { s = Semaforo.ROJO; break; }
            s = Semaforo.AMARILLO;
        }
        this.semaforo = s;
    }

    public Integridad getIntegridad() { return integridad; }
    public List<Alerta> getAlertas() { return alertas; }
    public Semaforo getSemaforo() { return semaforo; }

    /**
     * Analiza varios viajes con una sola consulta de eventos.
     * @param eventosOrdenados eventos de todos los viajes, ordenados por viaje y por número de evento
     */
    public static Map<Long, Analisis> deTodos(List<Viaje> viajes, List<EventoViaje> eventosOrdenados) {
        Map<Long, List<EventoViaje>> porViaje = new HashMap<>();
        for (EventoViaje e : eventosOrdenados) {
            porViaje.computeIfAbsent(e.getViaje().getId(), k -> new ArrayList<>()).add(e);
        }
        Map<Long, Analisis> resultado = new HashMap<>();
        for (Viaje v : viajes) {
            resultado.put(v.getId(), v.analizar(porViaje.getOrDefault(v.getId(), List.of())));
        }
        return resultado;
    }
}
