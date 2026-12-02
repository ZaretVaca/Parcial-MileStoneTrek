package com.milestonetrek.controller;

import com.milestonetrek.model.Analisis;
import com.milestonetrek.model.EventoViaje;
import com.milestonetrek.model.Usuario;
import com.milestonetrek.model.Viaje;
import com.milestonetrek.repository.EventoViajeRepository;
import com.milestonetrek.repository.UsuarioRepository;
import com.milestonetrek.repository.ViajeRepository;
import java.security.Principal;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * HU-10: el Cliente consulta únicamente sus propias cargas y el estado de cada viaje (solo lectura).
 * No ve nombres de otras personas, hashes ni alertas internas; el acceso por rol está en SecurityConfig.
 */
@Controller
public class ClienteController {

    private final ViajeRepository viajes;
    private final EventoViajeRepository eventos;
    private final UsuarioRepository usuarios;

    public ClienteController(ViajeRepository viajes, EventoViajeRepository eventos, UsuarioRepository usuarios) {
        this.viajes = viajes;
        this.eventos = eventos;
        this.usuarios = usuarios;
    }

    @GetMapping("/mis-cargas")
    String listar(Principal principal, Model model) {
        Usuario yo = usuarios.findByEmail(principal.getName()).orElseThrow();
        List<Viaje> lista = viajes.findByClienteIdOrderByIdDesc(yo.getId());
        model.addAttribute("lista", lista);
        model.addAttribute("analisis", Analisis.deTodos(lista, eventos.findAllByOrderByViajeIdAscSecuenciaAsc()));
        return "mis-cargas";
    }

    @GetMapping("/mis-cargas/{id}")
    String detalle(@PathVariable Long id, Principal principal, Model model, RedirectAttributes flash) {
        Usuario yo = usuarios.findByEmail(principal.getName()).orElseThrow();
        Viaje viaje = viajes.findById(id).filter(v -> v.getCliente().getId().equals(yo.getId())).orElse(null);
        if (viaje == null) {
            flash.addFlashAttribute("error", "Esa carga no existe o no es tuya.");
            return "redirect:/mis-cargas";
        }
        List<EventoViaje> historial = eventos.findByViajeIdOrderBySecuenciaAsc(id);
        model.addAttribute("viaje", viaje);
        model.addAttribute("historial", historial);
        model.addAttribute("analisis", viaje.analizar(historial));
        return "carga";
    }
}
