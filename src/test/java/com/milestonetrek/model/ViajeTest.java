package com.milestonetrek.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.milestonetrek.model.EventoViaje.Tipo;
import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Pruebas de las reglas de HU-06 (sobrecarga) y del orden de eventos de HU-07/HU-08. No necesitan base de datos. */
class ViajeTest {

    private static Viaje viajeNuevo() {
        Usuario cliente = new Usuario("Ana", "ana@gmail.com", "x", Usuario.Tipo.PERSONAL, Usuario.Rol.CLIENTE, Usuario.Estado.ACTIVO);
        Usuario conductor = new Usuario("Luis", "luis@milestonetrek.com", "x", Usuario.Tipo.CORPORATIVO, Usuario.Rol.CONDUCTOR, Usuario.Estado.ACTIVO);
        Camion camion = new Camion("SXY123", new BigDecimal("32"), "Pedro");
        return new Viaje(cliente, camion, conductor, "Cemento", new BigDecimal("28.500"), "Pedro");
    }

    // HU-06: Given un camión de 32 t, When el peso declarado es 32 t, Then se admite; When es 32,001 t, Then se rechaza.
    @Test
    void camionAdmiteHastaSuCapacidadExacta() {
        Camion camion = new Camion("SXY123", new BigDecimal("32"), "Pedro");
        assertTrue(camion.admite(new BigDecimal("32.000")));
        assertTrue(camion.admite(new BigDecimal("31.999")));
        assertFalse(camion.admite(new BigDecimal("32.001")));
    }

    @Test
    void parsearToneladasAceptaComaYPunto() {
        assertEquals(new BigDecimal("28.500"), Viaje.parsearToneladas("28,5"));
        assertEquals(new BigDecimal("28.500"), Viaje.parsearToneladas(" 28.5 "));
        assertEquals(new BigDecimal("1.250"), Viaje.parsearToneladas("1.2500"));
        assertEquals(new BigDecimal("100.000"), Viaje.parsearToneladas("1e2"));
    }

    @Test
    void parsearToneladasRechazaValoresInvalidos() {
        assertNull(Viaje.parsearToneladas(null));
        assertNull(Viaje.parsearToneladas(""));
        assertNull(Viaje.parsearToneladas("abc"));
        assertNull(Viaje.parsearToneladas("0"));
        assertNull(Viaje.parsearToneladas("-5"));
        assertNull(Viaje.parsearToneladas("1.2345"));      // más de 3 decimales
        assertNull(Viaje.parsearToneladas("1e400000"));    // exponente absurdo
    }

    @Test
    void viajeNuevoEmpiezaDespachadoYSoloAdmiteElCargue() {
        Viaje v = viajeNuevo();
        assertEquals(Viaje.Estado.DESPACHADO, v.getEstado());
        Set<Tipo> ninguno = EnumSet.of(Tipo.DESPACHO);
        assertNull(v.motivoRechazo(Tipo.CARGUE, ninguno));
        assertNotNull(v.motivoRechazo(Tipo.PRECINTO, ninguno));
        assertNotNull(v.motivoRechazo(Tipo.PUNTO_CONTROL, ninguno));
        assertNotNull(v.motivoRechazo(Tipo.ENTREGA, ninguno));
        assertNotNull(v.motivoRechazo(Tipo.DESPACHO, ninguno)); // lo crea el sistema
    }

    @Test
    void despuesDelCargueElViajeEstaEnCursoYNoSeRepiteElCargue() {
        Viaje v = viajeNuevo();
        v.aplicar(Tipo.CARGUE);
        Set<Tipo> hechos = EnumSet.of(Tipo.DESPACHO, Tipo.CARGUE);
        assertEquals(Viaje.Estado.EN_CURSO, v.getEstado());
        assertNotNull(v.motivoRechazo(Tipo.CARGUE, hechos));
        assertNull(v.motivoRechazo(Tipo.PRECINTO, hechos));
        assertNull(v.motivoRechazo(Tipo.PUNTO_CONTROL, hechos));
        assertNull(v.motivoRechazo(Tipo.NOVEDAD, hechos));
    }

    @Test
    void puntosDeControlYNovedadesSePuedenRepetir() {
        Viaje v = viajeNuevo();
        v.aplicar(Tipo.CARGUE);
        Set<Tipo> hechos = EnumSet.of(Tipo.DESPACHO, Tipo.CARGUE, Tipo.PUNTO_CONTROL, Tipo.NOVEDAD);
        assertNull(v.motivoRechazo(Tipo.PUNTO_CONTROL, hechos));
        assertNull(v.motivoRechazo(Tipo.NOVEDAD, hechos));
    }

    @Test
    void precintoYPesajesSoloSeRegistranUnaVez() {
        Viaje v = viajeNuevo();
        v.aplicar(Tipo.CARGUE);
        Set<Tipo> hechos = EnumSet.of(Tipo.DESPACHO, Tipo.CARGUE, Tipo.PRECINTO, Tipo.PESAJE_ORIGEN);
        assertNotNull(v.motivoRechazo(Tipo.PRECINTO, hechos));
        assertNotNull(v.motivoRechazo(Tipo.PESAJE_ORIGEN, hechos));
    }

    @Test
    void elPesajeDeDestinoExigeElDeOrigenYLaConfirmacionExigeElPrecinto() {
        Viaje v = viajeNuevo();
        v.aplicar(Tipo.CARGUE);
        Set<Tipo> sinNada = EnumSet.of(Tipo.DESPACHO, Tipo.CARGUE);
        assertNotNull(v.motivoRechazo(Tipo.PESAJE_DESTINO, sinNada));
        assertNotNull(v.motivoRechazo(Tipo.PRECINTO_CONFIRMADO, sinNada));
        assertNull(v.motivoRechazo(Tipo.PESAJE_DESTINO, EnumSet.of(Tipo.DESPACHO, Tipo.CARGUE, Tipo.PESAJE_ORIGEN)));
        assertNull(v.motivoRechazo(Tipo.PRECINTO_CONFIRMADO, EnumSet.of(Tipo.DESPACHO, Tipo.CARGUE, Tipo.PRECINTO)));
    }

    @Test
    void laEntregaExigePesajeEnDestinoYPrecintoConfirmadoYCierraElViaje() {
        Viaje v = viajeNuevo();
        v.aplicar(Tipo.CARGUE);
        Set<Tipo> parcial = EnumSet.of(Tipo.DESPACHO, Tipo.CARGUE, Tipo.PRECINTO, Tipo.PESAJE_ORIGEN, Tipo.PESAJE_DESTINO);
        assertNotNull(v.motivoRechazo(Tipo.ENTREGA, parcial));

        Set<Tipo> completo = EnumSet.of(Tipo.DESPACHO, Tipo.CARGUE, Tipo.PRECINTO, Tipo.PESAJE_ORIGEN,
                Tipo.PESAJE_DESTINO, Tipo.PRECINTO_CONFIRMADO);
        assertNull(v.motivoRechazo(Tipo.ENTREGA, completo));

        v.aplicar(Tipo.ENTREGA);
        assertEquals(Viaje.Estado.ENTREGADO, v.getEstado());
        for (Tipo t : Tipo.values()) {
            assertNotNull(v.motivoRechazo(t, completo), "Un viaje entregado no admite " + t);
        }
    }

    @Test
    void cadaTipoPerteneceAUnSoloRol() {
        assertEquals(java.util.List.of(Tipo.CARGUE, Tipo.PRECINTO, Tipo.PUNTO_CONTROL, Tipo.NOVEDAD, Tipo.ENTREGA),
                Tipo.de(Usuario.Rol.CONDUCTOR));
        assertEquals(java.util.List.of(Tipo.PESAJE_ORIGEN, Tipo.PESAJE_DESTINO, Tipo.PRECINTO_CONFIRMADO),
                Tipo.de(Usuario.Rol.SUPERVISOR_BODEGA));
        assertTrue(Tipo.de(Usuario.Rol.AUDITOR).isEmpty());
        assertTrue(Tipo.de(Usuario.Rol.CLIENTE).isEmpty());
    }
}
