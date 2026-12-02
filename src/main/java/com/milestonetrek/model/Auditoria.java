package com.milestonetrek.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.hibernate.annotations.Immutable;

/**
 * HU-12: registro de auditoría. Cada operación relevante (sesión, cuentas, camiones, viajes, eventos,
 * verificaciones) deja una fila. Como el historial de eventos, no tiene setters, es @Immutable y rechaza update y delete.
 */
@Entity
@Immutable
@Table(name = "auditoria")
public class Auditoria {

    public enum Accion {
        INICIO_SESION("Inicio de sesión"), SESION_FALLIDA("Intento de sesión fallido"), CUENTA_BLOQUEADA("Cuenta bloqueada"),
        CIERRE_SESION("Cierre de sesión"), REGISTRO_CUENTA("Registro de cuenta"), ASIGNAR_ROL("Asignación de rol"),
        CAMBIO_ESTADO_CUENTA("Activar o desactivar cuenta"), RESTABLECER_CLAVE("Restablecimiento de contraseña"),
        CAMBIO_CLAVE("Cambio de contraseña"), REGISTRO_CAMION("Registro de camión"), CREAR_VIAJE("Creación de viaje"),
        REGISTRO_EVENTO("Registro de evento"), VERIFICAR_INTEGRIDAD("Verificación de integridad");

        private final String etiqueta;
        Accion(String etiqueta) { this.etiqueta = etiqueta; }
        public String getEtiqueta() { return etiqueta; }
    }

    static final int MAX_USUARIO = 160;
    static final int MAX_DETALLE = 400;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaHora;
    @Column(nullable = false, updatable = false, length = MAX_USUARIO)
    private String usuario;
    @Enumerated(EnumType.STRING) @Column(nullable = false, updatable = false, length = 30)
    private Accion accion;
    @Column(updatable = false, length = MAX_DETALLE)
    private String detalle;

    protected Auditoria() { }

    private Auditoria(String usuario, Accion accion, String detalle) {
        this.fechaHora = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        this.usuario = usuario; this.accion = accion; this.detalle = detalle;
    }

    /** Crea un registro. El usuario es el correo de quien actúa (o el que intentó iniciar sesión). */
    public static Auditoria de(String usuario, Accion accion, String detalle) {
        String u = usuario == null || usuario.isBlank() ? "(sin correo)" : usuario.trim();
        String d = detalle == null ? null : detalle.replaceAll("\\p{Cntrl}", " ").trim();
        return new Auditoria(recortar(u, MAX_USUARIO), accion, d == null ? null : recortar(d, MAX_DETALLE));
    }

    private static String recortar(String s, int max) { return s.length() <= max ? s : s.substring(0, max - 1) + "…"; }

    @PreUpdate
    void bloquearActualizacion() { throw new IllegalStateException("Los registros de auditoría no se pueden modificar."); }

    @PreRemove
    void bloquearBorrado() { throw new IllegalStateException("Los registros de auditoría no se pueden borrar."); }

    public Long getId() { return id; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public String getUsuario() { return usuario; }
    public Accion getAccion() { return accion; }
    public String getDetalle() { return detalle; }
}
