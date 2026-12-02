package com.milestonetrek.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * HU-06: viaje de carga pesada. Sus reglas de negocio (estado y orden de los eventos) viven aquí,
 * sin capa de servicio. El historial inmodificable está en {@link EventoViaje}.
 */
@Entity
@Table(name = "viajes")
public class Viaje {

    public enum Estado {
        DESPACHADO("Despachado"), EN_CURSO("En curso"), ENTREGADO("Entregado");

        private final String etiqueta;
        Estado(String etiqueta) { this.etiqueta = etiqueta; }
        public String getEtiqueta() { return etiqueta; }
    }

    public static final int MAX_DECIMALES_PESO = 3;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "cliente_id")
    private Usuario cliente;
    @ManyToOne(optional = false) @JoinColumn(name = "camion_id")
    private Camion camion;
    @ManyToOne(optional = false) @JoinColumn(name = "conductor_id")
    private Usuario conductor;
    @Column(nullable = false, length = 80)
    private String tipoCarga;
    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal pesoDeclaradoTon;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private Estado estado = Estado.DESPACHADO;
    @Column(nullable = false, length = 120)
    private String creadoPor;
    private LocalDateTime creadoEn = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    /** HU-10: código aleatorio e imposible de adivinar que va en el QR; permite consultar el estado sin iniciar sesión. */
    @Column(unique = true, length = 36)
    private String codigoPublico = UUID.randomUUID().toString();

    protected Viaje() { }

    public Viaje(Usuario cliente, Camion camion, Usuario conductor, String tipoCarga,
                 BigDecimal pesoDeclaradoTon, String creadoPor) {
        this.cliente = cliente; this.camion = camion; this.conductor = conductor;
        this.tipoCarga = tipoCarga; this.pesoDeclaradoTon = pesoDeclaradoTon; this.creadoPor = creadoPor;
    }

    // ---- Reglas de negocio (viven en la entidad, sin capa de servicio) ----

    /**
     * Convierte el texto de un peso en toneladas (admite coma o punto). Devuelve null si está vacío,
     * no es un número, es menor o igual que 0 o tiene más de 3 decimales.
     */
    public static BigDecimal parsearToneladas(String texto) {
        if (texto == null || texto.isBlank()) return null;
        try {
            BigDecimal v = new BigDecimal(texto.trim().replace(',', '.'));
            if (v.signum() <= 0 || v.precision() - v.scale() > 7
                    || v.stripTrailingZeros().scale() > MAX_DECIMALES_PESO) return null;
            return v.setScale(MAX_DECIMALES_PESO, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    /**
     * Devuelve el motivo por el que el evento no se puede registrar ahora, o null si se puede.
     * Orden del viaje: despacho (automático) → cargue → eventos de ruta → pesaje en destino y precinto
     * confirmado → entrega (cierra el historial).
     *
     * @param hechos tipos de evento que el viaje ya tiene registrados
     */
    public String motivoRechazo(EventoViaje.Tipo tipo, Set<EventoViaje.Tipo> hechos) {
        if (estado == Estado.ENTREGADO) return "El viaje ya fue entregado: su historial está cerrado.";
        if (tipo == EventoViaje.Tipo.DESPACHO) return "El despacho se registra automáticamente al crear el viaje.";
        if (tipo == EventoViaje.Tipo.CARGUE) {
            return estado == Estado.DESPACHADO ? null : "El cargue ya fue registrado.";
        }
        if (estado == Estado.DESPACHADO) return "Primero el Conductor debe registrar el cargue.";

        boolean unaVez = tipo == EventoViaje.Tipo.PRECINTO || tipo == EventoViaje.Tipo.PESAJE_ORIGEN
                || tipo == EventoViaje.Tipo.PESAJE_DESTINO || tipo == EventoViaje.Tipo.PRECINTO_CONFIRMADO;
        if (unaVez && hechos.contains(tipo)) {
            return "Ya se registró: " + tipo.getEtiqueta().toLowerCase() + ".";
        }
        if (tipo == EventoViaje.Tipo.PESAJE_DESTINO && !hechos.contains(EventoViaje.Tipo.PESAJE_ORIGEN)) {
            return "Falta el pesaje en origen para poder registrar el de destino.";
        }
        if (tipo == EventoViaje.Tipo.PRECINTO_CONFIRMADO && !hechos.contains(EventoViaje.Tipo.PRECINTO)) {
            return "El Conductor aún no registró el precinto.";
        }
        if (tipo == EventoViaje.Tipo.ENTREGA && !(hechos.contains(EventoViaje.Tipo.PESAJE_DESTINO)
                && hechos.contains(EventoViaje.Tipo.PRECINTO_CONFIRMADO))) {
            return "Para registrar la entrega, bodega debe registrar el pesaje en destino y confirmar el precinto.";
        }
        return null;
    }

    /** Actualiza el estado del viaje según el evento que se acaba de registrar. */
    public void aplicar(EventoViaje.Tipo tipo) {
        if (tipo == EventoViaje.Tipo.CARGUE) estado = Estado.EN_CURSO;
        else if (tipo == EventoViaje.Tipo.ENTREGA) estado = Estado.ENTREGADO;
    }

    /** Los viajes del Sprint 2 no tenían código público: se les asigna uno al arrancar. */
    public void asegurarCodigoPublico() {
        if (codigoPublico == null) codigoPublico = UUID.randomUUID().toString();
    }

    /**
     * HU-11: verifica la cadena de hashes del historial (ordenado por número de evento).
     * Detecta contenido alterado, eventos intermedios borrados, enlaces rotos y un estado del viaje que no
     * corresponde a su historial (por ejemplo, una entrega borrada).
     */
    public Analisis.Integridad verificarIntegridad(List<EventoViaje> historial) {
        if (historial.isEmpty()) return Analisis.Integridad.rota(0, 0, "El viaje no tiene eventos: falta el despacho.");
        String previo = EventoViaje.HASH_INICIAL;
        int esperada = 1;
        Set<EventoViaje.Tipo> hechos = EnumSet.noneOf(EventoViaje.Tipo.class);
        for (EventoViaje e : historial) {
            int n = e.getSecuencia();
            if (n != esperada) {
                return Analisis.Integridad.rota(esperada - 1, esperada,
                        "Falta el evento #" + esperada + " (el siguiente encontrado es el #" + n + ").");
            }
            if (!e.hashCorrecto()) {
                return Analisis.Integridad.rota(esperada - 1, n,
                        "El contenido del evento #" + n + " fue alterado: su hash no coincide.");
            }
            if (!e.getHashAnterior().equals(previo)) {
                return Analisis.Integridad.rota(esperada - 1, n, n == 1
                        ? "El evento #1 no parte del hash inicial."
                        : "El evento #" + n + " no enlaza con el #" + (n - 1) + ": ese evento fue modificado.");
            }
            previo = e.getHashEvento();
            hechos.add(e.getTipo());
            esperada++;
        }
        Estado segunHistorial = hechos.contains(EventoViaje.Tipo.ENTREGA) ? Estado.ENTREGADO
                : hechos.contains(EventoViaje.Tipo.CARGUE) ? Estado.EN_CURSO : Estado.DESPACHADO;
        if (segunHistorial != estado) {
            return Analisis.Integridad.rota(historial.size(), 0, "El estado del viaje (" + estado.getEtiqueta()
                    + ") no coincide con su historial (" + segunHistorial.getEtiqueta() + "): puede faltar un evento.");
        }
        return Analisis.Integridad.correcta(historial.size());
    }

    /**
     * HU-11: integridad + alertas + semáforo del viaje.
     * Alertas: diferencia de peso entre destino y origen mayor al 1 % (rojo), precinto confirmado distinto del
     * registrado al cargar (rojo), cada novedad registrada (amarillo) y cadena de hashes rota (rojo).
     */
    public Analisis analizar(List<EventoViaje> historial) {
        Analisis.Integridad integridad = verificarIntegridad(historial);
        List<Analisis.Alerta> alertas = new ArrayList<>();
        if (!integridad.isValida()) {
            alertas.add(new Analisis.Alerta(Analisis.Alerta.Tipo.INTEGRIDAD, Analisis.Semaforo.ROJO, integridad.getMotivo()));
        }
        BigDecimal origen = null, destino = null;
        String precinto = null, confirmado = null;
        List<Analisis.Alerta> novedades = new ArrayList<>();
        for (EventoViaje e : historial) {
            switch (e.getTipo()) {
                case PESAJE_ORIGEN: if (origen == null) origen = e.getPesoTon(); break;
                case PESAJE_DESTINO: if (destino == null) destino = e.getPesoTon(); break;
                case PRECINTO: if (precinto == null) precinto = e.getNumeroPrecinto(); break;
                case PRECINTO_CONFIRMADO: if (confirmado == null) confirmado = e.getNumeroPrecinto(); break;
                case NOVEDAD:
                    novedades.add(new Analisis.Alerta(Analisis.Alerta.Tipo.NOVEDAD, Analisis.Semaforo.AMARILLO,
                            "Novedad #" + e.getSecuencia() + ": " + e.getDetalle()));
                    break;
                default: break;
            }
        }
        if (origen != null && destino != null && origen.signum() > 0) {
            BigDecimal diferencia = destino.subtract(origen).abs();
            // diferencia / origen > 1 %  <=>  diferencia * 100 > origen
            if (diferencia.multiply(BigDecimal.valueOf(100)).compareTo(origen) > 0) {
                BigDecimal porcentaje = diferencia.multiply(BigDecimal.valueOf(100)).divide(origen, 2, RoundingMode.HALF_UP);
                alertas.add(new Analisis.Alerta(Analisis.Alerta.Tipo.DIFERENCIA_PESO, Analisis.Semaforo.ROJO,
                        "El peso en destino (" + destino.toPlainString() + " t) difiere " + porcentaje.toPlainString()
                                + " % del de origen (" + origen.toPlainString() + " t): supera el 1 % permitido."));
            }
        }
        if (precinto != null && confirmado != null && !precinto.equalsIgnoreCase(confirmado)) {
            alertas.add(new Analisis.Alerta(Analisis.Alerta.Tipo.PRECINTO_DISTINTO, Analisis.Semaforo.ROJO,
                    "El precinto confirmado en destino (" + confirmado + ") no coincide con el registrado al cargar (" + precinto + ")."));
        }
        alertas.addAll(novedades);
        return new Analisis(integridad, alertas);
    }

    public Long getId() { return id; }
    public String getCodigo() { return String.format("VJ-%04d", id); }
    public Usuario getCliente() { return cliente; }
    public Camion getCamion() { return camion; }
    public Usuario getConductor() { return conductor; }
    public String getTipoCarga() { return tipoCarga; }
    public BigDecimal getPesoDeclaradoTon() { return pesoDeclaradoTon; }
    public Estado getEstado() { return estado; }
    public String getCreadoPor() { return creadoPor; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public String getCodigoPublico() { return codigoPublico; }
}
