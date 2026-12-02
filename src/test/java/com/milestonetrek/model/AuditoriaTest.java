package com.milestonetrek.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.milestonetrek.model.Auditoria.Accion;
import org.junit.jupiter.api.Test;

/** Pruebas de HU-12: el registro de auditoría se arma bien y no se puede modificar ni borrar. */
class AuditoriaTest {

    @Test
    void registraUsuarioAccionYFecha() {
        Auditoria a = Auditoria.de("pedro@milestonetrek.com", Accion.CREAR_VIAJE, "VJ-0001 · SXY123");
        assertEquals("pedro@milestonetrek.com", a.getUsuario());
        assertEquals(Accion.CREAR_VIAJE, a.getAccion());
        assertEquals("VJ-0001 · SXY123", a.getDetalle());
        assertNotNull(a.getFechaHora());
    }

    @Test
    void sinCorreoQuedaComoSinCorreo() {
        assertEquals("(sin correo)", Auditoria.de("  ", Accion.SESION_FALLIDA, "x").getUsuario());
        assertEquals("(sin correo)", Auditoria.de(null, Accion.SESION_FALLIDA, "x").getUsuario());
    }

    @Test
    void recortaTextosLargosYQuitaSaltosDeLinea() {
        Auditoria a = Auditoria.de("a".repeat(500), Accion.SESION_FALLIDA, "x\ny".repeat(300));
        assertEquals(Auditoria.MAX_USUARIO, a.getUsuario().length());
        assertEquals(Auditoria.MAX_DETALLE, a.getDetalle().length());
        assertFalse(a.getDetalle().contains("\n"));
        assertTrue(a.getDetalle().endsWith("…"));
    }

    @Test
    void elRegistroRechazaActualizarYBorrar() {
        Auditoria a = Auditoria.de("x@y.com", Accion.INICIO_SESION, null);
        assertThrows(IllegalStateException.class, a::bloquearActualizacion);
        assertThrows(IllegalStateException.class, a::bloquearBorrado);
    }

    @Test
    void todaAccionTieneEtiqueta() {
        for (Accion a : Accion.values()) assertFalse(a.getEtiqueta().isBlank());
    }
}
