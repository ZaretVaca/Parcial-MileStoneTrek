package com.milestonetrek.controller;

import com.milestonetrek.model.Auditoria;
import com.milestonetrek.model.EventoViaje;
import com.milestonetrek.model.EventoViaje.Tipo;
import com.milestonetrek.model.Usuario;
import com.milestonetrek.model.Viaje;
import com.milestonetrek.repository.AuditoriaRepository;
import com.milestonetrek.repository.EventoViajeRepository;
import com.milestonetrek.repository.UsuarioRepository;
import com.milestonetrek.repository.ViajeRepository;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * HU-07: el Conductor registra cargue, precinto, puntos de control, novedades y entrega.
 * HU-08: el Supervisor de bodega registra el pesaje en origen y destino y confirma el precinto.
 * Ambos agregan un evento a la misma cadena de hashes. Solo hay POST: no existe editar ni borrar.
 */
@Controller
public class EventoController {

    private final ViajeRepository viajes;
    private final EventoViajeRepository eventos;
    private final UsuarioRepository usuarios;
    private final AuditoriaRepository auditoria;
    private final TransactionTemplate tx;

    public EventoController(ViajeRepository viajes, EventoViajeRepository eventos, UsuarioRepository usuarios,
                            AuditoriaRepository auditoria, PlatformTransactionManager tm) {
        this.viajes = viajes;
        this.eventos = eventos;
        this.usuarios = usuarios;
        this.auditoria = auditoria;
        this.tx = new TransactionTemplate(tm);
    }

    /** HU-07 (rol Conductor, validado en SecurityConfig). */
    @PostMapping("/viajes/{id}/eventos")
    String registrarEvento(@PathVariable Long id, @RequestParam Tipo tipo,
                           @RequestParam(defaultValue = "") String detalle,
                           @RequestParam(defaultValue = "") String precinto,
                           Principal principal, RedirectAttributes flash) {
        return responder(id, tipo, registrar(id, principal, tipo, detalle, "", precinto), flash);
    }

    /** HU-08 (rol Supervisor de bodega, validado en SecurityConfig). */
    @PostMapping("/viajes/{id}/pesaje")
    String registrarPesaje(@PathVariable Long id, @RequestParam Tipo tipo,
                           @RequestParam(defaultValue = "") String peso,
                           @RequestParam(defaultValue = "") String precinto,
                           @RequestParam(defaultValue = "") String detalle,
                           Principal principal, RedirectAttributes flash) {
        return responder(id, tipo, registrar(id, principal, tipo, detalle, peso, precinto), flash);
    }

    private String responder(Long id, Tipo tipo, String error, RedirectAttributes flash) {
        if (error == null) flash.addFlashAttribute("ok", tipo.getEtiqueta() + " registrado en el historial.");
        else flash.addFlashAttribute("error", error);
        return "redirect:/viajes/" + id;
    }

    /** Devuelve el mensaje de error, o null si el evento quedó guardado. */
    private String registrar(Long viajeId, Principal principal, Tipo tipo, String detalle, String pesoTexto, String precinto) {
        Usuario yo = usuarios.findByEmail(principal.getName()).orElseThrow();
        if (tipo.getRol() != yo.getRol()) {
            return "Tu rol no puede registrar eventos de tipo " + tipo.getEtiqueta() + ".";
        }
        // Solo se guarda el dato que corresponde a cada tipo de evento.
        String det = EventoViaje.limpiar(detalle);
        String detalleFinal = det.isEmpty() ? null : det;
        boolean conPeso = tipo == Tipo.PESAJE_ORIGEN || tipo == Tipo.PESAJE_DESTINO;
        boolean conPrecinto = tipo == Tipo.PRECINTO || tipo == Tipo.PRECINTO_CONFIRMADO;
        BigDecimal pesoFinal = conPeso ? Viaje.parsearToneladas(pesoTexto) : null;
        String precintoFinal = conPrecinto ? EventoViaje.limpiar(precinto).toUpperCase() : null;

        String errorDatos = EventoViaje.errorDeDatos(tipo, detalleFinal, pesoFinal, precintoFinal);
        if (errorDatos != null) return errorDatos;

        try {
            // Todo en una transacción: el evento y el cambio de estado del viaje se guardan juntos.
            return tx.execute(st -> {
                Viaje v = viajes.findById(viajeId).orElse(null);
                if (v == null) return "El viaje no existe.";
                if (yo.getRol() == Usuario.Rol.CONDUCTOR && !v.getConductor().getId().equals(yo.getId())) {
                    return "Este viaje no está asignado a ti.";
                }
                List<EventoViaje> historial = eventos.findByViajeIdOrderBySecuenciaAsc(viajeId);
                Set<Tipo> hechos = historial.stream().map(EventoViaje::getTipo).collect(Collectors.toSet());
                String motivo = v.motivoRechazo(tipo, hechos);
                if (motivo != null) return motivo;

                EventoViaje ultimo = historial.isEmpty() ? null : historial.get(historial.size() - 1);
                EventoViaje nuevo = eventos.save(EventoViaje.registrar(v, ultimo, tipo, detalleFinal, pesoFinal, precintoFinal, yo));
                v.aplicar(tipo);
                auditoria.save(Auditoria.de(yo.getEmail(), Auditoria.Accion.REGISTRO_EVENTO,
                        v.getCodigo() + " · " + tipo.getEtiqueta() + " (evento #" + nuevo.getSecuencia() + ")"));
                return null;
            });
        } catch (DataIntegrityViolationException e) {
            // La restricción (viaje, secuencia) impidió que dos eventos simultáneos ramificaran la cadena.
            return "Otra persona registró un evento al mismo tiempo. Revisa el historial e inténtalo de nuevo.";
        }
    }
}
