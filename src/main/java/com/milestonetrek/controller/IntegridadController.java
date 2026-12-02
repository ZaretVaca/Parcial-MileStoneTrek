package com.milestonetrek.controller;

import com.milestonetrek.model.Analisis;
import com.milestonetrek.model.Auditoria;
import com.milestonetrek.model.EventoViaje;
import com.milestonetrek.model.Viaje;
import com.milestonetrek.repository.AuditoriaRepository;
import com.milestonetrek.repository.EventoViajeRepository;
import com.milestonetrek.repository.ViajeRepository;
import java.security.Principal;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * HU-11: el Auditor ve todos los viajes con su semáforo y verifica la integridad de la cadena de hashes.
 * El semáforo se calcula siempre en vivo; el botón «Verificar integridad» deja la verificación en la auditoría
 * y muestra el resultado detallado. Solo rol Auditor (SecurityConfig).
 */
@Controller
public class IntegridadController {

    private final ViajeRepository viajes;
    private final EventoViajeRepository eventos;
    private final AuditoriaRepository auditoria;

    public IntegridadController(ViajeRepository viajes, EventoViajeRepository eventos, AuditoriaRepository auditoria) {
        this.viajes = viajes;
        this.eventos = eventos;
        this.auditoria = auditoria;
    }

    @GetMapping("/integridad")
    String listar(Model model) {
        List<Viaje> lista = viajes.findAllByOrderByIdDesc();
        model.addAttribute("lista", lista);
        model.addAttribute("analisis", Analisis.deTodos(lista, eventos.findAllByOrderByViajeIdAscSecuenciaAsc()));
        return "integridad";
    }

    @PostMapping("/viajes/{id}/integridad")
    String verificar(@PathVariable Long id, Principal principal, RedirectAttributes flash) {
        Viaje viaje = viajes.findById(id).orElse(null);
        if (viaje == null) {
            flash.addFlashAttribute("error", "El viaje no existe.");
            return "redirect:/integridad";
        }
        List<EventoViaje> historial = eventos.findByViajeIdOrderBySecuenciaAsc(id);
        Analisis.Integridad r = viaje.verificarIntegridad(historial);
        auditoria.save(Auditoria.de(principal.getName(), Auditoria.Accion.VERIFICAR_INTEGRIDAD,
                viaje.getCodigo() + ": " + (r.isValida() ? "íntegro (" + r.getEventosVerificados() + " eventos)" : "CADENA ROTA — " + r.getMotivo())));
        flash.addFlashAttribute(r.isValida() ? "ok" : "error", viaje.getCodigo() + " — " + r.getResumen());
        return "redirect:/viajes/" + id;
    }
}
