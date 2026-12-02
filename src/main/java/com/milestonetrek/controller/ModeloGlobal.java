package com.milestonetrek.controller;

import com.milestonetrek.model.Usuario;
import com.milestonetrek.repository.UsuarioRepository;
import java.security.Principal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Expone el usuario autenticado ("yo") a todas las vistas para el menú. */
@ControllerAdvice
public class ModeloGlobal {

    private final UsuarioRepository usuarios;

    public ModeloGlobal(UsuarioRepository usuarios) { this.usuarios = usuarios; }

    @ModelAttribute("yo")
    Usuario yo(Principal principal) {
        return principal == null ? null : usuarios.findByEmail(principal.getName()).orElse(null);
    }
}
