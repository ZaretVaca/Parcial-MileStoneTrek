package com.milestonetrek.controller;

import com.milestonetrek.model.Auditoria;
import com.milestonetrek.repository.AuditoriaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** HU-12: el Auditor consulta y filtra la auditoría por usuario, acción y rango de fechas (solo lectura). */
@Controller
public class AuditoriaController {

    static final int MAXIMO = 500;
    private static final LocalDateTime SIN_LIMITE_INFERIOR = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final LocalDateTime SIN_LIMITE_SUPERIOR = LocalDateTime.of(2100, 1, 1, 0, 0);

    private final AuditoriaRepository auditoria;

    public AuditoriaController(AuditoriaRepository auditoria) { this.auditoria = auditoria; }

    @GetMapping("/auditoria")
    String listar(@RequestParam(defaultValue = "") String usuario,
                  @RequestParam(required = false) Auditoria.Accion accion,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                  Model model) {
        String quien = usuario.trim();
        model.addAttribute("acciones", Auditoria.Accion.values());
        model.addAttribute("usuario", quien);
        model.addAttribute("accion", accion);
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            model.addAttribute("error", "La fecha inicial no puede ser posterior a la final.");
            model.addAttribute("lista", List.of());
            return "auditoria";
        }
        LocalDateTime d = desde == null ? SIN_LIMITE_INFERIOR : desde.atStartOfDay();
        LocalDateTime h = hasta == null ? SIN_LIMITE_SUPERIOR : hasta.plusDays(1).atStartOfDay(); // el día final se incluye completo
        PageRequest pagina = PageRequest.of(0, MAXIMO);
        model.addAttribute("lista", accion == null
                ? auditoria.filtrar(quien, d, h, pagina)
                : auditoria.filtrarPorAccion(quien, accion, d, h, pagina));
        return "auditoria";
    }
}
