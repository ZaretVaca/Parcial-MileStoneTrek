package com.milestonetrek.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import org.hibernate.annotations.Immutable;

/**
 * HU-07, HU-08 y HU-09: evento del historial de un viaje.
 * Cada evento guarda el hash SHA-256 del anterior (calculado aquí con MessageDigest), así que editar un
 * registro viejo rompe la cadena. La entidad no tiene setters, es @Immutable y rechaza update y delete;
 * su repositorio tampoco expone métodos para modificar o borrar.
 */
@Entity
@Immutable
@Table(name = "eventos_viaje",
        uniqueConstraints = @UniqueConstraint(name = "uk_evento_viaje_secuencia", columnNames = {"viaje_id", "secuencia"}))
public class EventoViaje {

    /** Tipos de evento y el rol que puede registrarlos. DESPACHO lo genera el sistema al crear el viaje. */
    public enum Tipo {
        DESPACHO("Despacho", Usuario.Rol.DESPACHADOR),
        CARGUE("Cargue", Usuario.Rol.CONDUCTOR),
        PRECINTO("Precinto", Usuario.Rol.CONDUCTOR),
        PUNTO_CONTROL("Punto de control", Usuario.Rol.CONDUCTOR),
        NOVEDAD("Novedad", Usuario.Rol.CONDUCTOR),
        PESAJE_ORIGEN("Pesaje en origen", Usuario.Rol.SUPERVISOR_BODEGA),
        PESAJE_DESTINO("Pesaje en destino", Usuario.Rol.SUPERVISOR_BODEGA),
        PRECINTO_CONFIRMADO("Precinto confirmado", Usuario.Rol.SUPERVISOR_BODEGA),
        ENTREGA("Entrega", Usuario.Rol.CONDUCTOR);

        private final String etiqueta;
        private final Usuario.Rol rol;
        Tipo(String etiqueta, Usuario.Rol rol) { this.etiqueta = etiqueta; this.rol = rol; }
        public String getEtiqueta() { return etiqueta; }
        public Usuario.Rol getRol() { return rol; }

        /** Tipos que un rol puede registrar. */
        public static List<Tipo> de(Usuario.Rol rol) {
            return Arrays.stream(values()).filter(t -> t.rol == rol).toList();
        }
    }

    /** Hash "anterior" del primer evento de cada viaje. */
    public static final String HASH_INICIAL = "0".repeat(64);
    public static final int MAX_DETALLE = 300;
    public static final double MAX_PESAJE_TON = 200;
    private static final String SEP = "\u001F";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "viaje_id", nullable = false, updatable = false)
    private Viaje viaje;
    @Column(nullable = false, updatable = false)
    private int secuencia;
    @Enumerated(EnumType.STRING) @Column(nullable = false, updatable = false, length = 25)
    private Tipo tipo;
    @Column(updatable = false, length = 600)
    private String detalle;
    @Column(updatable = false, precision = 10, scale = 3)
    private BigDecimal pesoTon;
    @Column(updatable = false, length = 40)
    private String numeroPrecinto;
    @Column(nullable = false, updatable = false, length = 120)
    private String registradoPor;
    @Enumerated(EnumType.STRING) @Column(nullable = false, updatable = false, length = 30)
    private Usuario.Rol rolRegistrante;
    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaHora;
    @Column(nullable = false, updatable = false, length = 64)
    private String hashAnterior;
    @Column(nullable = false, updatable = false, length = 64)
    private String hashEvento;

    protected EventoViaje() { }

    private EventoViaje(Viaje viaje, int secuencia, Tipo tipo, String detalle, BigDecimal pesoTon,
                        String numeroPrecinto, Usuario autor, String hashAnterior) {
        this.viaje = viaje; this.secuencia = secuencia; this.tipo = tipo; this.detalle = detalle;
        this.pesoTon = pesoTon == null ? null : pesoTon.setScale(Viaje.MAX_DECIMALES_PESO);
        this.numeroPrecinto = numeroPrecinto;
        this.registradoPor = autor.getNombre(); this.rolRegistrante = autor.getRol();
        this.fechaHora = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        this.hashAnterior = hashAnterior;
        this.hashEvento = calcularHash();
    }

    // ---- Reglas de negocio (viven en la entidad, sin capa de servicio) ----

    /** Crea el siguiente evento de la cadena: toma el número y el hash del último evento del viaje (null si no hay). */
    public static EventoViaje registrar(Viaje viaje, EventoViaje ultimo, Tipo tipo, String detalle,
                                        BigDecimal pesoTon, String numeroPrecinto, Usuario autor) {
        int secuencia = ultimo == null ? 1 : ultimo.secuencia + 1;
        String previo = ultimo == null ? HASH_INICIAL : ultimo.hashEvento;
        return new EventoViaje(viaje, secuencia, tipo, detalle, pesoTon, numeroPrecinto, autor, previo);
    }

    /** SHA-256 de todos los campos del evento y del hash anterior, en hexadecimal (64 caracteres). */
    public String calcularHash() {
        String contenido = String.join(SEP,
                String.valueOf(viaje.getId()), String.valueOf(secuencia), tipo.name(), nz(detalle),
                pesoTon == null ? "" : pesoTon.setScale(Viaje.MAX_DECIMALES_PESO).toPlainString(),
                nz(numeroPrecinto), registradoPor, rolRegistrante.name(),
                fechaHora.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME), hashAnterior);
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(contenido.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(resumen);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e); // todo JRE lo incluye
        }
    }

    /** true si el hash guardado coincide con el que resulta de los datos actuales (lo usará la verificación del Sprint 3). */
    public boolean hashCorrecto() { return hashEvento.equals(calcularHash()); }

    /**
     * Valida los datos de un evento según su tipo. Devuelve el mensaje de error o null si están bien.
     * Los datos deben venir ya normalizados (detalle sin espacios sobrantes, peso ya convertido).
     */
    public static String errorDeDatos(Tipo tipo, String detalle, BigDecimal pesoTon, String numeroPrecinto) {
        if (detalle != null && detalle.length() > MAX_DETALLE) {
            return "El detalle admite máximo " + MAX_DETALLE + " caracteres.";
        }
        switch (tipo) {
            case PUNTO_CONTROL:
                if (detalle == null || detalle.length() < 3) return "Escribe la ubicación del punto de control, por ejemplo «Peaje Papiros».";
                break;
            case NOVEDAD:
                if (detalle == null || detalle.length() < 3) return "Describe la novedad (mínimo 3 caracteres).";
                break;
            case PRECINTO:
            case PRECINTO_CONFIRMADO:
                if (numeroPrecinto == null || !numeroPrecinto.matches("^[A-Z0-9-]{3,40}$")) {
                    return "El número de precinto debe tener entre 3 y 40 caracteres: letras, números o guion.";
                }
                break;
            case PESAJE_ORIGEN:
            case PESAJE_DESTINO:
                if (pesoTon == null) return "Escribe el peso en toneladas (mayor que 0 y con máximo 3 decimales).";
                if (pesoTon.doubleValue() > MAX_PESAJE_TON) return "El peso no puede superar " + (int) MAX_PESAJE_TON + " toneladas.";
                break;
            default:
                break;
        }
        return null;
    }

    /** Normaliza texto de entrada: cambia caracteres de control (saltos de línea, tabuladores) por espacios y recorta. */
    public static String limpiar(String texto) {
        return texto == null ? "" : texto.replaceAll("\\p{Cntrl}", " ").trim();
    }

    @PreUpdate
    void bloquearActualizacion() { throw new IllegalStateException("Los eventos del historial no se pueden modificar."); }

    @PreRemove
    void bloquearBorrado() { throw new IllegalStateException("Los eventos del historial no se pueden borrar."); }

    private static String nz(String s) { return s == null ? "" : s; }

    public Long getId() { return id; }
    public Viaje getViaje() { return viaje; }
    public int getSecuencia() { return secuencia; }
    public Tipo getTipo() { return tipo; }
    public String getDetalle() { return detalle; }
    public BigDecimal getPesoTon() { return pesoTon; }
    public String getNumeroPrecinto() { return numeroPrecinto; }
    public String getRegistradoPor() { return registradoPor; }
    public Usuario.Rol getRolRegistrante() { return rolRegistrante; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public String getHashAnterior() { return hashAnterior; }
    public String getHashEvento() { return hashEvento; }
}
