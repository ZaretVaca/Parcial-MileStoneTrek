package com.milestonetrek.controller;

import com.milestonetrek.model.Usuario;
import com.milestonetrek.repository.CamionRepository;
import com.milestonetrek.repository.UsuarioRepository;
import com.milestonetrek.repository.ViajeRepository;
import com.milestonetrek.model.Viaje;
import java.security.Principal;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** HU-04: pantalla de inicio; el menú por rol se arma en la plantilla según la autoridad. */
@Controller
public class InicioController {

    private final UsuarioRepository usuarios;
    private final CamionRepository camiones;
    private final ViajeRepository viajes;

    public InicioController(UsuarioRepository usuarios, CamionRepository camiones, ViajeRepository viajes) {
        this.usuarios = usuarios;
        this.camiones = camiones;
        this.viajes = viajes;
    }

    /** Página de presentación pública; quien ya inició sesión pasa directo a su inicio. */
    @GetMapping("/")
    String raiz(Authentication auth) {
        boolean conSesion = auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
        return conSesion ? "redirect:/inicio" : "landing";
    }

    @GetMapping("/inicio")
    String inicio(Model model, Principal principal) {
        Usuario yo = usuarios.findByEmail(principal.getName()).orElseThrow();
        // Viajes sin entregar: el Conductor cuenta solo los suyos.
        model.addAttribute("viajesActivos", yo.getRol() == Usuario.Rol.CONDUCTOR
                ? viajes.countByConductorIdAndEstadoNot(yo.getId(), Viaje.Estado.ENTREGADO)
                : viajes.countByEstadoNot(Viaje.Estado.ENTREGADO));
        model.addAttribute("totalCamiones", camiones.count());
        model.addAttribute("totalUsuarios", usuarios.count());
        model.addAttribute("pendientes", usuarios.countByEstado(Usuario.Estado.PENDIENTE));
        return "index";
    }
}
