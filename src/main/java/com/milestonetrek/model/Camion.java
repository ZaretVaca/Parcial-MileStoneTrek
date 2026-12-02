package com.milestonetrek.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "camiones")
public class Camion {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 6)
    private String placa;
    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal capacidadTon;
    @Column(nullable = false, length = 120)
    private String registradoPor;
    private LocalDateTime creadoEn = LocalDateTime.now();

    protected Camion() { }

    public Camion(String placa, BigDecimal capacidadTon, String registradoPor) {
        this.placa = placa; this.capacidadTon = capacidadTon; this.registradoPor = registradoPor;
    }

    /** Regla de HU-06: un viaje no puede declarar más peso que la capacidad del camión (igual sí se admite). */
    public boolean admite(BigDecimal pesoTon) { return pesoTon.compareTo(capacidadTon) <= 0; }

    public Long getId() { return id; }
    public String getPlaca() { return placa; }
    public BigDecimal getCapacidadTon() { return capacidadTon; }
    public String getRegistradoPor() { return registradoPor; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
