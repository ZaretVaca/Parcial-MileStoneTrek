package com.milestonetrek.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "usuarios")
public class Usuario {

    public enum Rol {
        ADMINISTRADOR("Administrador"), DESPACHADOR("Despachador"), CONDUCTOR("Conductor"),
        SUPERVISOR_BODEGA("Supervisor de bodega"), CLIENTE("Cliente"), AUDITOR("Auditor");

        private final String etiqueta;
        Rol(String etiqueta) { this.etiqueta = etiqueta; }
        public String getEtiqueta() { return etiqueta; }

        /** Roles que el Administrador puede asignar a cuentas corporativas. */
        public static List<Rol> asignables() { return List.of(DESPACHADOR, CONDUCTOR, SUPERVISOR_BODEGA, AUDITOR); }
    }

    public enum Estado { PENDIENTE, ACTIVO, INACTIVO }

    public enum Tipo { CORPORATIVO, PERSONAL }

    public static final int MAX_INTENTOS = 5;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 120)
    private String nombre;
    @Column(nullable = false, unique = true, length = 160)
    private String email;
    @Column(nullable = false)
    private String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private Tipo tipo;
    @Enumerated(EnumType.STRING) @Column(length = 30)
    private Rol rol;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private Estado estado;
    private int intentosFallidos;
    private boolean bloqueada;
    private boolean debeCambiarClave;
    private LocalDateTime creadoEn = LocalDateTime.now();

    protected Usuario() { }

    public Usuario(String nombre, String email, String passwordHash, Tipo tipo, Rol rol, Estado estado) {
        this.nombre = nombre; this.email = email; this.passwordHash = passwordHash;
        this.tipo = tipo; this.rol = rol; this.estado = estado;
    }

    // ---- Reglas de negocio (viven en la entidad, sin capa de servicio) ----
    public void registrarFallo() { if (++intentosFallidos >= MAX_INTENTOS) bloqueada = true; }
    public void reiniciarIntentos() { intentosFallidos = 0; }
    public void asignarRol(Rol nuevo) { this.rol = nuevo; if (estado == Estado.PENDIENTE) estado = Estado.ACTIVO; }
    public void alternarActivo() {
        if (rol == null) return; // una cuenta sin rol sigue pendiente
        estado = (estado == Estado.ACTIVO) ? Estado.INACTIVO : Estado.ACTIVO;
    }
    public void restablecerClave(String hash) {
        passwordHash = hash; debeCambiarClave = true; bloqueada = false; intentosFallidos = 0;
    }
    public void cambiarClave(String hash) { passwordHash = hash; debeCambiarClave = false; }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Tipo getTipo() { return tipo; }
    public Rol getRol() { return rol; }
    public Estado getEstado() { return estado; }
    public int getIntentosFallidos() { return intentosFallidos; }
    public boolean isBloqueada() { return bloqueada; }
    public boolean isDebeCambiarClave() { return debeCambiarClave; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
