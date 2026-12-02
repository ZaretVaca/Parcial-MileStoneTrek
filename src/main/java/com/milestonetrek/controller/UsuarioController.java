package com.milestonetrek.controller;

import com.milestonetrek.model.Auditoria;
import com.milestonetrek.model.Usuario;
import com.milestonetrek.repository.AuditoriaRepository;
import com.milestonetrek.repository.UsuarioRepository;
import java.security.Principal;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** HU-03: el Administrador asigna roles, restablece contraseñas y desactiva cuentas. */
@Controller
public class UsuarioController {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final AuditoriaRepository auditoria;

    public UsuarioController(UsuarioRepository usuarios, PasswordEncoder encoder, AuditoriaRepository auditoria) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.auditoria = auditoria;
    }

    @GetMapping("/usuarios")
    String listar(Model model) {
        model.addAttribute("lista", usuarios.findAll(Sort.by("id")));
        model.addAttribute("roles", Usuario.Rol.asignables());
        return "usuarios";
    }

    @PostMapping("/usuarios/{id}/rol")
    String asignarRol(@PathVariable Long id, @RequestParam Usuario.Rol rol, Principal yo, RedirectAttributes flash) {
        Usuario u = usuarios.findById(id).orElseThrow();
        if (u.getTipo() != Usuario.Tipo.CORPORATIVO || u.getRol() == Usuario.Rol.ADMINISTRADOR
                || !Usuario.Rol.asignables().contains(rol)) {
            flash.addFlashAttribute("error", "Solo se asigna Despachador, Conductor, Supervisor de bodega o Auditor a cuentas corporativas.");
        } else {
            u.asignarRol(rol);
            usuarios.save(u);
            auditoria.save(Auditoria.de(yo.getName(), Auditoria.Accion.ASIGNAR_ROL, "Rol " + rol.getEtiqueta() + " a " + u.getEmail()));
            flash.addFlashAttribute("ok", "Rol " + rol.getEtiqueta() + " asignado a " + u.getNombre() + ".");
        }
        return "redirect:/usuarios";
    }

    @PostMapping("/usuarios/{id}/estado")
    String alternarEstado(@PathVariable Long id, Principal yo, RedirectAttributes flash) {
        Usuario u = usuarios.findById(id).orElseThrow();
        if (u.getEmail().equals(yo.getName())) {
            flash.addFlashAttribute("error", "No puedes desactivar tu propia cuenta.");
        } else if (u.getRol() == null) {
            flash.addFlashAttribute("error", "Asigna un rol antes de activar esta cuenta.");
        } else {
            u.alternarActivo();
            usuarios.save(u);
            auditoria.save(Auditoria.de(yo.getName(), Auditoria.Accion.CAMBIO_ESTADO_CUENTA, u.getEmail() + " quedó " + u.getEstado().name().toLowerCase()));
            flash.addFlashAttribute("ok", "Cuenta de " + u.getNombre() + ": " + u.getEstado().name().toLowerCase() + ".");
        }
        return "redirect:/usuarios";
    }

    @PostMapping("/usuarios/{id}/reset")
    String restablecer(@PathVariable Long id, @RequestParam String clave, Principal yo, RedirectAttributes flash) {
        if (!AuthController.CLAVE.matcher(clave).matches()) {
            flash.addFlashAttribute("error", AuthController.MSG_CLAVE);
            return "redirect:/usuarios";
        }
        Usuario u = usuarios.findById(id).orElseThrow();
        u.restablecerClave(encoder.encode(clave));
        usuarios.save(u);
        auditoria.save(Auditoria.de(yo.getName(), Auditoria.Accion.RESTABLECER_CLAVE, "Contraseña de " + u.getEmail()));
        flash.addFlashAttribute("ok", "Contraseña restablecida. " + u.getNombre() + " deberá cambiarla en su siguiente inicio de sesión.");
        return "redirect:/usuarios";
    }
}
