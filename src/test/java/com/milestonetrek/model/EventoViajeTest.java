package com.milestonetrek.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.milestonetrek.model.EventoViaje.Tipo;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Pruebas del hash SHA-256 encadenado (HU-07), del pesaje (HU-08) y de la inmutabilidad (HU-09). */
class EventoViajeTest {

    private final Usuario despachador = new Usuario("Pedro", "pedro@milestonetrek.com", "x", Usuario.Tipo.CORPORATIVO, Usuario.Rol.DESPACHADOR, Usuario.Estado.ACTIVO);
    private final Usuario conductor = new Usuario("Luis", "luis@milestonetrek.com", "x", Usuario.Tipo.CORPORATIVO, Usuario.Rol.CONDUCTOR, Usuario.Estado.ACTIVO);
    private final Usuario bodega = new Usuario("Marta", "marta@milestonetrek.com", "x", Usuario.Tipo.CORPORATIVO, Usuario.Rol.SUPERVISOR_BODEGA, Usuario.Estado.ACTIVO);
    private final Viaje viaje = new Viaje(
            new Usuario("Ana", "ana@gmail.com", "x", Usuario.Tipo.PERSONAL, Usuario.Rol.CLIENTE, Usuario.Estado.ACTIVO),
            new Camion("SXY123", new BigDecimal("32"), "Pedro"), conductor, "Cemento", new BigDecimal("28.500"), "Pedro");

    private EventoViaje despacho() {
        return EventoViaje.registrar(viaje, null, Tipo.DESPACHO, "Camión SXY123", new BigDecimal("28.500"), null, despachador);
    }

    // HU-07: Given un viaje sin eventos, When se registra el primero, Then su hash anterior es el inicial y la secuencia es 1.
    @Test
    void elPrimerEventoParteDelHashInicial() {
        EventoViaje e1 = despacho();
        assertEquals(1, e1.getSecuencia());
        assertEquals(EventoViaje.HASH_INICIAL, e1.getHashAnterior());
        assertEquals(64, e1.getHashEvento().length());
        assertTrue(e1.getHashEvento().matches("^[0-9a-f]{64}$"));
        assertTrue(e1.hashCorrecto());
    }

    // HU-07: Given un evento previo, When se registra otro, Then guarda el hash del anterior.
    @Test
    void cadaEventoGuardaElHashDelAnterior() {
        EventoViaje e1 = despacho();
        EventoViaje e2 = EventoViaje.registrar(viaje, e1, Tipo.CARGUE, "Bodega Girón", null, null, conductor);
        EventoViaje e3 = EventoViaje.registrar(viaje, e2, Tipo.PRECINTO, null, null, "PR-48213", conductor);
        assertEquals(2, e2.getSecuencia());
        assertEquals(3, e3.getSecuencia());
        assertEquals(e1.getHashEvento(), e2.getHashAnterior());
        assertEquals(e2.getHashEvento(), e3.getHashAnterior());
        assertNotEquals(e1.getHashEvento(), e2.getHashEvento());
        assertEquals(conductor.getNombre(), e2.getRegistradoPor());
        assertEquals(Usuario.Rol.CONDUCTOR, e2.getRolRegistrante());
    }

    // HU-09 / base del Sprint 3: si alguien edita un registro viejo, su hash ya no coincide y la cadena se rompe.
    @Test
    void editarUnEventoViejoRompeLaCadena() throws Exception {
        EventoViaje e1 = despacho();
        EventoViaje e2 = EventoViaje.registrar(viaje, e1, Tipo.CARGUE, "Bodega Girón", null, null, conductor);
        assertTrue(e1.hashCorrecto());
        assertEquals(e1.calcularHash(), e2.getHashAnterior());

        Field peso = EventoViaje.class.getDeclaredField("pesoTon");   // manipulación directa, como haría alguien en la base de datos
        peso.setAccessible(true);
        peso.set(e1, new BigDecimal("10.000"));

        assertFalse(e1.hashCorrecto());
        assertNotEquals(e1.calcularHash(), e2.getHashAnterior());
    }

    // HU-08: el peso y el precinto forman parte del hash.
    @Test
    void elPesoYElPrecintoEntranEnElHash() {
        EventoViaje e1 = despacho();
        EventoViaje a = EventoViaje.registrar(viaje, e1, Tipo.PESAJE_ORIGEN, null, new BigDecimal("28.450"), null, bodega);
        assertEquals(new BigDecimal("28.450"), a.getPesoTon());
        assertTrue(a.hashCorrecto());
        EventoViaje p = EventoViaje.registrar(viaje, e1, Tipo.PRECINTO_CONFIRMADO, null, null, "PR-48213", bodega);
        assertEquals("PR-48213", p.getNumeroPrecinto());
        assertTrue(p.hashCorrecto());
    }

    // HU-09: los eventos no se editan ni se borran.
    @Test
    void elEventoRechazaActualizarYBorrar() {
        EventoViaje e1 = despacho();
        assertThrows(IllegalStateException.class, e1::bloquearActualizacion);
        assertThrows(IllegalStateException.class, e1::bloquearBorrado);
    }

    @Test
    void validaLosDatosSegunElTipo() {
        // Punto de control y novedad: piden texto
        assertNotNull(EventoViaje.errorDeDatos(Tipo.PUNTO_CONTROL, null, null, null));
        assertNull(EventoViaje.errorDeDatos(Tipo.PUNTO_CONTROL, "Peaje Papiros", null, null));
        assertNotNull(EventoViaje.errorDeDatos(Tipo.NOVEDAD, "ab", null, null));
        assertNull(EventoViaje.errorDeDatos(Tipo.NOVEDAD, "Llanta baja", null, null));
        // Precintos: letras, números y guion
        assertNotNull(EventoViaje.errorDeDatos(Tipo.PRECINTO, null, null, null));
        assertNotNull(EventoViaje.errorDeDatos(Tipo.PRECINTO, null, null, "A B"));
        assertNull(EventoViaje.errorDeDatos(Tipo.PRECINTO, null, null, "PR-48213"));
        assertNotNull(EventoViaje.errorDeDatos(Tipo.PRECINTO_CONFIRMADO, null, null, "x"));
        assertNull(EventoViaje.errorDeDatos(Tipo.PRECINTO_CONFIRMADO, null, null, "PR-48213"));
        // Pesajes: piden peso
        assertNotNull(EventoViaje.errorDeDatos(Tipo.PESAJE_ORIGEN, null, null, null));
        assertNotNull(EventoViaje.errorDeDatos(Tipo.PESAJE_DESTINO, null, new BigDecimal("200.001"), null));
        assertNull(EventoViaje.errorDeDatos(Tipo.PESAJE_DESTINO, null, new BigDecimal("28.450"), null));
        // Cargue y entrega: el detalle es opcional pero con límite
        assertNull(EventoViaje.errorDeDatos(Tipo.CARGUE, null, null, null));
        assertNotNull(EventoViaje.errorDeDatos(Tipo.ENTREGA, "x".repeat(301), null, null));
    }

    @Test
    void limpiarQuitaSaltosDeLineaYEspacios() {
        assertEquals("a b c", EventoViaje.limpiar("  a\nb\tc  "));
        assertEquals("", EventoViaje.limpiar(null));
        assertFalse(EventoViaje.limpiar("x\u001Fy").contains("\u001F")); // el separador del hash no se puede colar
    }
}
