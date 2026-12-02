package com.milestonetrek.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.milestonetrek.model.Analisis.Alerta;
import com.milestonetrek.model.Analisis.Semaforo;
import com.milestonetrek.model.EventoViaje.Tipo;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Pruebas de HU-11: integridad de la cadena, alertas y semáforo. No necesitan base de datos. */
class AnalisisTest {

    private final Usuario despachador = new Usuario("Pedro", "pedro@milestonetrek.com", "x", Usuario.Tipo.CORPORATIVO, Usuario.Rol.DESPACHADOR, Usuario.Estado.ACTIVO);
    private final Usuario conductor = new Usuario("Luis", "luis@milestonetrek.com", "x", Usuario.Tipo.CORPORATIVO, Usuario.Rol.CONDUCTOR, Usuario.Estado.ACTIVO);
    private final Usuario bodega = new Usuario("Marta", "marta@milestonetrek.com", "x", Usuario.Tipo.CORPORATIVO, Usuario.Rol.SUPERVISOR_BODEGA, Usuario.Estado.ACTIVO);
    private Viaje viaje;
    private final List<EventoViaje> historial = new ArrayList<>();

    private void nuevoViaje(long id) throws Exception {
        viaje = new Viaje(new Usuario("Ana", "ana@gmail.com", "x", Usuario.Tipo.PERSONAL, Usuario.Rol.CLIENTE, Usuario.Estado.ACTIVO),
                new Camion("SXY123", new BigDecimal("32"), "Pedro"), conductor, "Cemento", new BigDecimal("28.500"), "Pedro");
        poner(viaje, "id", id);
        historial.clear();
        agregar(Tipo.DESPACHO, "Camión SXY123", "28.500", null);
    }

    private void agregar(Tipo tipo, String detalle, String peso, String precinto) {
        Usuario autor = tipo == Tipo.DESPACHO ? despachador : (tipo.getRol() == Usuario.Rol.CONDUCTOR ? conductor : bodega);
        EventoViaje ultimo = historial.isEmpty() ? null : historial.get(historial.size() - 1);
        historial.add(EventoViaje.registrar(viaje, ultimo, tipo, detalle, peso == null ? null : new BigDecimal(peso), precinto, autor));
        viaje.aplicar(tipo);
    }

    /** Viaje completo y sin problemas: pesos casi iguales y el mismo precinto. */
    private void recorridoNormal(String pesoOrigen, String pesoDestino, String precintoDestino) throws Exception {
        nuevoViaje(7L);
        agregar(Tipo.CARGUE, "Bodega Girón", null, null);
        agregar(Tipo.PRECINTO, null, null, "PR-48213");
        agregar(Tipo.PUNTO_CONTROL, "Peaje Papiros", null, null);
        agregar(Tipo.PESAJE_ORIGEN, null, pesoOrigen, null);
        agregar(Tipo.PESAJE_DESTINO, null, pesoDestino, null);
        agregar(Tipo.PRECINTO_CONFIRMADO, null, null, precintoDestino);
        agregar(Tipo.ENTREGA, "Bodega destino", null, null);
    }

    private static void poner(Object o, String campo, Object valor) throws Exception {
        Field f = o.getClass().getDeclaredField(campo);
        f.setAccessible(true);
        f.set(o, valor);
    }

    private static boolean hay(Analisis a, Alerta.Tipo tipo) {
        return a.getAlertas().stream().anyMatch(x -> x.getTipo() == tipo);
    }

    // ---------------- semáforo y alertas ----------------

    @Test
    void viajeSinProblemasEsVerde() throws Exception {
        recorridoNormal("28.450", "28.400", "PR-48213");   // 0,18 %
        Analisis a = viaje.analizar(historial);
        assertTrue(a.getIntegridad().isValida());
        assertEquals(8, a.getIntegridad().getEventosVerificados());
        assertTrue(a.getAlertas().isEmpty());
        assertEquals(Semaforo.VERDE, a.getSemaforo());
    }

    @Test
    void unaDiferenciaDeExactamenteUnoPorCientoNoGeneraAlerta() throws Exception {
        recorridoNormal("20.000", "19.800", "PR-48213");   // exactamente 1 %
        assertEquals(Semaforo.VERDE, viaje.analizar(historial).getSemaforo());
        recorridoNormal("20.000", "20.200", "PR-48213");   // exactamente 1 % hacia arriba
        assertEquals(Semaforo.VERDE, viaje.analizar(historial).getSemaforo());
    }

    @Test
    void masDeUnoPorCientoDeDiferenciaEsRojo() throws Exception {
        recorridoNormal("20.000", "19.799", "PR-48213");   // 1,005 %
        Analisis a = viaje.analizar(historial);
        assertTrue(hay(a, Alerta.Tipo.DIFERENCIA_PESO));
        assertEquals(Semaforo.ROJO, a.getSemaforo());
        assertTrue(a.getIntegridad().isValida());          // el viaje sigue íntegro; la alerta es por el peso
        String mensaje = a.getAlertas().get(0).getMensaje();
        assertTrue(mensaje.contains("1.01 %"), mensaje);   // 0,201 / 20 = 1,005 % → 1,01
    }

    @Test
    void masPesoEnDestinoTambienGeneraAlerta() throws Exception {
        recorridoNormal("20.000", "20.201", "PR-48213");
        assertTrue(hay(viaje.analizar(historial), Alerta.Tipo.DIFERENCIA_PESO));
    }

    @Test
    void unPrecintoDistintoEsRojo() throws Exception {
        recorridoNormal("28.450", "28.450", "PR-99999");
        Analisis a = viaje.analizar(historial);
        assertTrue(hay(a, Alerta.Tipo.PRECINTO_DISTINTO));
        assertEquals(Semaforo.ROJO, a.getSemaforo());
    }

    @Test
    void lasNovedadesSonAmarillasYCadaUnaGeneraUnaAlerta() throws Exception {
        nuevoViaje(8L);
        agregar(Tipo.CARGUE, null, null, null);
        agregar(Tipo.NOVEDAD, "Llanta baja", null, null);
        agregar(Tipo.NOVEDAD, "Retén de tránsito", null, null);
        Analisis a = viaje.analizar(historial);
        assertEquals(2, a.getAlertas().size());
        assertTrue(a.getAlertas().get(0).getMensaje().contains("Llanta baja"));
        assertEquals(Semaforo.AMARILLO, a.getSemaforo());
    }

    @Test
    void unaAlertaRojaPrevaleceSobreLasNovedades() throws Exception {
        nuevoViaje(9L);
        agregar(Tipo.CARGUE, null, null, null);
        agregar(Tipo.NOVEDAD, "Llanta baja", null, null);
        agregar(Tipo.PRECINTO, null, null, "PR-1");
        agregar(Tipo.PRECINTO_CONFIRMADO, null, null, "PR-2");
        Analisis a = viaje.analizar(historial);
        assertEquals(Semaforo.ROJO, a.getSemaforo());
        assertEquals(Alerta.Tipo.PRECINTO_DISTINTO, a.getAlertas().get(0).getTipo()); // las rojas van primero
        assertEquals(Alerta.Tipo.NOVEDAD, a.getAlertas().get(1).getTipo());
    }

    @Test
    void sinPesajeDeDestinoTodaviaNoHayAlertaDePeso() throws Exception {
        nuevoViaje(10L);
        agregar(Tipo.CARGUE, null, null, null);
        agregar(Tipo.PESAJE_ORIGEN, null, "28.450", null);
        assertEquals(Semaforo.VERDE, viaje.analizar(historial).getSemaforo());
    }

    // ---------------- integridad ----------------

    @Test
    void alterarElContenidoDeUnEventoMarcaElViajeEnRojo() throws Exception {
        recorridoNormal("28.450", "28.400", "PR-48213");
        poner(historial.get(4), "pesoTon", new BigDecimal("10.000"));      // evento #5: pesaje en origen
        Analisis a = viaje.analizar(historial);
        assertFalse(a.getIntegridad().isValida());
        assertEquals(5, a.getIntegridad().getEventoRoto());
        assertTrue(a.getIntegridad().getMotivo().contains("#5"));
        assertEquals(Semaforo.ROJO, a.getSemaforo());
        assertTrue(hay(a, Alerta.Tipo.INTEGRIDAD));
    }

    @Test
    void alterarUnEventoYRecalcularSuHashRompeElEnlaceConElSiguiente() throws Exception {
        recorridoNormal("28.450", "28.400", "PR-48213");
        EventoViaje e3 = historial.get(2);                                  // evento #3: precinto
        poner(e3, "numeroPrecinto", "PR-00000");
        poner(e3, "hashEvento", e3.calcularHash());                         // el atacante recalcula el hash de ese evento
        assertTrue(e3.hashCorrecto());
        Analisis a = viaje.analizar(historial);
        assertFalse(a.getIntegridad().isValida());
        assertEquals(4, a.getIntegridad().getEventoRoto());                 // se nota en el siguiente
        assertTrue(a.getIntegridad().getMotivo().contains("no enlaza con el #3"));
    }

    @Test
    void borrarUnEventoIntermedioSeDetecta() throws Exception {
        recorridoNormal("28.450", "28.400", "PR-48213");
        historial.remove(2);
        Analisis a = viaje.analizar(historial);
        assertFalse(a.getIntegridad().isValida());
        assertTrue(a.getIntegridad().getMotivo().contains("Falta el evento #3"));
    }

    @Test
    void borrarLaEntregaSeDetectaPorElEstadoDelViaje() throws Exception {
        recorridoNormal("28.450", "28.400", "PR-48213");
        historial.remove(historial.size() - 1);                             // el viaje sigue marcado como Entregado
        Analisis a = viaje.analizar(historial);
        assertFalse(a.getIntegridad().isValida());
        assertTrue(a.getIntegridad().getMotivo().contains("estado del viaje"));
    }

    @Test
    void unViajeSinEventosNoEsValido() throws Exception {
        nuevoViaje(11L);
        historial.clear();
        assertFalse(viaje.analizar(historial).getIntegridad().isValida());
    }

    @Test
    void unEventoCopiadoDeOtroViajeSeDetecta() throws Exception {
        recorridoNormal("28.450", "28.400", "PR-48213");
        Viaje otro = new Viaje(viaje.getCliente(), viaje.getCamion(), conductor, "Arroz", new BigDecimal("10.000"), "Pedro");
        poner(otro, "id", 99L);
        poner(historial.get(1), "viaje", otro);                             // el hash incluye el id del viaje
        assertFalse(viaje.analizar(historial).getIntegridad().isValida());
    }

    // ---------------- varios viajes y código público ----------------

    @Test
    void analizaVariosViajesConUnaSolaListaDeEventos() throws Exception {
        recorridoNormal("28.450", "28.400", "PR-48213");
        Viaje v1 = viaje;
        List<EventoViaje> eventos1 = new ArrayList<>(historial);
        recorridoNormal("20.000", "19.000", "PR-48213");                    // 5 % de diferencia
        poner(viaje, "id", 8L);                                              // viaje distinto; se rehacen sus eventos con ese id
        historial.clear();
        agregar(Tipo.DESPACHO, "x", "28.500", null);
        agregar(Tipo.CARGUE, null, null, null);
        agregar(Tipo.PESAJE_ORIGEN, null, "20.000", null);
        agregar(Tipo.PESAJE_DESTINO, null, "19.000", null);
        Viaje v2 = viaje;
        List<EventoViaje> todos = new ArrayList<>(eventos1);
        todos.addAll(historial);

        Map<Long, Analisis> mapa = Analisis.deTodos(List.of(v1, v2), todos);
        assertEquals(Semaforo.VERDE, mapa.get(7L).getSemaforo());
        assertEquals(Semaforo.ROJO, mapa.get(8L).getSemaforo());
    }

    @Test
    void cadaViajeTieneUnCodigoPublicoAleatorioYSePuedeCompletarEnLosAntiguos() throws Exception {
        nuevoViaje(1L);
        Viaje otro = new Viaje(viaje.getCliente(), viaje.getCamion(), conductor, "Arroz", new BigDecimal("1.000"), "Pedro");
        assertNotNull(viaje.getCodigoPublico());
        assertEquals(36, viaje.getCodigoPublico().length());
        assertFalse(viaje.getCodigoPublico().equals(otro.getCodigoPublico()));

        poner(viaje, "codigoPublico", null);                                 // viaje creado en el Sprint 2
        viaje.asegurarCodigoPublico();
        assertNotNull(viaje.getCodigoPublico());
        String codigo = viaje.getCodigoPublico();
        viaje.asegurarCodigoPublico();                                       // no lo cambia si ya existe
        assertEquals(codigo, viaje.getCodigoPublico());
    }
}
