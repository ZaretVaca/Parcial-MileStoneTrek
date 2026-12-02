package com.milestonetrek.controller;

import com.milestonetrek.model.Auditoria;
import com.milestonetrek.model.Usuario;
import com.milestonetrek.repository.AuditoriaRepository;
import com.milestonetrek.repository.UsuarioRepository;
import java.security.Principal;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** HU-01: registro según el tipo de correo. HU-02: cambio de clave obligatorio tras restablecimiento. */
@Controller
public class AuthController {

    static final String CORPORATIVO = "milestonetrek.com";
    static final Set<String> PERSONALES = Set.of("gmail.com", "hotmail.com", "outlook.com");
    static final Pattern CLAVE = Pattern.compile("^(?=.*[A-Z])(?=.*\\d).{8,}$");
    static final String MSG_CLAVE = "La contraseña debe tener mínimo 8 caracteres, una mayúscula y un número.";

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final AuditoriaRepository auditoria;

    public AuthController(UsuarioRepository usuarios, PasswordEncoder encoder, AuditoriaRepository auditoria) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.auditoria = auditoria;
    }

    @GetMapping("/login")
    String login() { return "login"; }

    @GetMapping("/registro")
    String registro() { return "registro"; }

    @PostMapping("/registro")
    String registrar(@RequestParam String nombre, @RequestParam String email, @RequestParam String clave,
                     Model model, RedirectAttributes flash) {
        String nom = nombre.trim();
        String correo = email.trim().toLowerCase();
        model.addAttribute("nombre", nom);
        model.addAttribute("email", correo);

        if (nom.isEmpty()) return error(model, "Escribe tu nombre completo.");
        if (!correo.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) return error(model, "Escribe un correo válido.");
        if (!CLAVE.matcher(clave).matches()) return error(model, MSG_CLAVE);

        String dominio = correo.substring(correo.indexOf('@') + 1);
        boolean corporativo = dominio.equals(CORPORATIVO);
        if (!corporativo && !PERSONALES.contains(dominio)) {
            return error(model, "Dominio no permitido. Usa un correo @" + CORPORATIVO
                    + ", @gmail.com, @hotmail.com o @outlook.com.");
        }
        if (usuarios.existsByEmail(correo)) return error(model, "Ese correo ya está registrado.");

        String hash = encoder.encode(clave);
        if (corporativo) {
            usuarios.save(new Usuario(nom, correo, hash, Usuario.Tipo.CORPORATIVO, null, Usuario.Estado.PENDIENTE));
            auditoria.save(Auditoria.de(correo, Auditoria.Accion.REGISTRO_CUENTA, "Cuenta corporativa pendiente de rol"));
            flash.addFlashAttribute("ok", "Cuenta corporativa creada en estado pendiente. "
                    + "El Administrador debe asignarte un rol para que puedas ingresar.");
        } else {
            usuarios.save(new Usuario(nom, correo, hash, Usuario.Tipo.PERSONAL, Usuario.Rol.CLIENTE, Usuario.Estado.ACTIVO));
            auditoria.save(Auditoria.de(correo, Auditoria.Accion.REGISTRO_CUENTA, "Cuenta personal con rol Cliente"));
            flash.addFlashAttribute("ok", "Cuenta creada con rol Cliente. Ya puedes iniciar sesión.");
        }
        return "redirect:/login";
    }

    @GetMapping("/cambiar-clave")
    String cambiarClave() { return "cambiar-clave"; }

    @PostMapping("/cambiar-clave")
    String guardarClave(@RequestParam String clave, @RequestParam String clave2, Principal principal, Model model) {
        if (!CLAVE.matcher(clave).matches()) return errorClave(model, MSG_CLAVE);
        if (!clave.equals(clave2)) return errorClave(model, "Las contraseñas no coinciden.");
        Usuario u = usuarios.findByEmail(principal.getName()).orElseThrow();
        u.cambiarClave(encoder.encode(clave));
        usuarios.save(u);
        auditoria.save(Auditoria.de(principal.getName(), Auditoria.Accion.CAMBIO_CLAVE, "Cambio de contraseña obligatorio tras el restablecimiento"));
        return "redirect:/inicio";
    }

    private String error(Model model, String mensaje) {
        model.addAttribute("error", mensaje);
        return "registro";
    }

    private String errorClave(Model model, String mensaje) {
        model.addAttribute("error", mensaje);
        return "cambiar-clave";
    }
}
