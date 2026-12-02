package com.milestonetrek.controller;

import com.milestonetrek.model.Auditoria;
import com.milestonetrek.model.Camion;
import com.milestonetrek.repository.AuditoriaRepository;
import com.milestonetrek.repository.CamionRepository;
import com.milestonetrek.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** HU-05: Administrador o Despachador registran camiones con placa y capacidad en toneladas. */
@Controller
public class CamionController {

    private final CamionRepository camiones;
    private final UsuarioRepository usuarios;
    private final AuditoriaRepository auditoria;

    public CamionController(CamionRepository camiones, UsuarioRepository usuarios, AuditoriaRepository auditoria) {
        this.camiones = camiones;
        this.usuarios = usuarios;
        this.auditoria = auditoria;
    }

    @GetMapping("/camiones")
    String listar(Model model) {
        model.addAttribute("lista", camiones.findAllByOrderByCreadoEnDesc());
        return "camiones";
    }

    @PostMapping("/camiones")
    String registrar(@RequestParam String placa, @RequestParam String capacidad, Principal yo, RedirectAttributes flash) {
        String pl = placa.trim().toUpperCase();
        BigDecimal cap;
        try {
            cap = new BigDecimal(capacidad.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            cap = null;
        }
        if (!pl.matches("^[A-Z]{3}\\d{3}$")) {
            flash.addFlashAttribute("error", "La placa debe tener 3 letras y 3 números, por ejemplo SXY123.");
        } else if (cap == null || cap.signum() <= 0 || cap.compareTo(new BigDecimal("100")) > 0) {
            flash.addFlashAttribute("error", "La capacidad debe ser un número mayor que 0 y hasta 100 toneladas.");
        } else if (camiones.existsByPlaca(pl)) {
            flash.addFlashAttribute("error", "Ya existe un camión con la placa " + pl + ".");
        } else {
            String quien = usuarios.findByEmail(yo.getName()).orElseThrow().getNombre();
            camiones.save(new Camion(pl, cap, quien));
            auditoria.save(Auditoria.de(yo.getName(), Auditoria.Accion.REGISTRO_CAMION, pl + " · " + cap.stripTrailingZeros().toPlainString() + " t"));
            flash.addFlashAttribute("ok", "Camión " + pl + " registrado con " + cap.stripTrailingZeros().toPlainString() + " t de capacidad.");
        }
        return "redirect:/camiones";
    }
}
