package com.milestonetrek.controller;

import com.milestonetrek.model.Analisis;
import com.milestonetrek.model.Auditoria;
import com.milestonetrek.model.Camion;
import com.milestonetrek.model.EventoViaje;
import com.milestonetrek.model.Usuario;
import com.milestonetrek.model.Viaje;
import com.milestonetrek.repository.AuditoriaRepository;
import com.milestonetrek.repository.CamionRepository;
import com.milestonetrek.repository.EventoViajeRepository;
import com.milestonetrek.repository.UsuarioRepository;
import com.milestonetrek.repository.ViajeRepository;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * HU-06: el Despachador crea viajes y el sistema rechaza la sobrecarga.
 * HU-09: consulta de la lista y del historial cronológico (solo lectura).
 * El acceso por rol está en SecurityConfig; aquí solo se filtra qué viajes ve el Conductor.
 */
@Controller
public class ViajeController {

    private static final int MAX_CARGA = 80;

    private final ViajeRepository viajes;
    private final CamionRepository camiones;
    private final UsuarioRepository usuarios;
    private final EventoViajeRepository eventos;
    private final AuditoriaRepository auditoria;
    private final TransactionTemplate tx;

    public ViajeController(ViajeRepository viajes, CamionRepository camiones, UsuarioRepository usuarios,
                           EventoViajeRepository eventos, AuditoriaRepository auditoria, PlatformTransactionManager tm) {
        this.viajes = viajes;
        this.camiones = camiones;
        this.usuarios = usuarios;
        this.eventos = eventos;
        this.auditoria = auditoria;
        this.tx = new TransactionTemplate(tm);
    }

    @GetMapping("/viajes")
    String listar(Principal principal, Model model) {
        return vistaLista(yo(principal), model);
    }

    @PostMapping("/viajes")
    String crear(@RequestParam(required = false) Long clienteId, @RequestParam(required = false) Long camionId,
                 @RequestParam(required = false) Long conductorId,
                 @RequestParam(defaultValue = "") String tipoCarga, @RequestParam(defaultValue = "") String peso,
                 Principal principal, Model model, RedirectAttributes flash) {
        Usuario despachador = yo(principal);
        String carga = EventoViaje.limpiar(tipoCarga);
        BigDecimal pesoTon = Viaje.parsearToneladas(peso);
        Usuario cliente = buscarActivo(clienteId, Usuario.Rol.CLIENTE);
        Usuario conductor = buscarActivo(conductorId, Usuario.Rol.CONDUCTOR);
        Camion camion = camionId == null ? null : camiones.findById(camionId).orElse(null);

        String error = null;
        if (carga.isEmpty() || carga.length() > MAX_CARGA) {
            error = "Escribe el tipo de carga (máximo " + MAX_CARGA + " caracteres).";
        } else if (pesoTon == null) {
            error = "El peso declarado debe ser un número mayor que 0, en toneladas y con máximo 3 decimales.";
        } else if (cliente == null) {
            error = "Selecciona un cliente válido.";
        } else if (camion == null) {
            error = "Selecciona un camión válido.";
        } else if (conductor == null) {
            error = "Selecciona un conductor válido.";
        } else if (!camion.admite(pesoTon)) {
            error = "No se puede despachar: el peso declarado (" + aToneladas(pesoTon) + " t) supera la capacidad del camión "
                    + camion.getPlaca() + " (" + aToneladas(camion.getCapacidadTon()) + " t).";
        }
        if (error != null) {
            model.addAttribute("error", error);
            model.addAttribute("clienteId", clienteId);
            model.addAttribute("camionId", camionId);
            model.addAttribute("conductorId", conductorId);
            model.addAttribute("tipoCarga", carga);
            model.addAttribute("peso", peso.trim());
            return vistaLista(despachador, model);
        }

        String resumen = "Camión " + camion.getPlaca() + " (" + aToneladas(camion.getCapacidadTon()) + " t) · Conductor "
                + conductor.getNombre() + " · Cliente " + cliente.getNombre() + " · Carga: " + carga;
        // El viaje y su primer evento (DESPACHO) se guardan juntos o no se guarda nada.
        Viaje creado = tx.execute(st -> {
            Viaje v = viajes.save(new Viaje(cliente, camion, conductor, carga, pesoTon, despachador.getNombre()));
            eventos.save(EventoViaje.registrar(v, null, EventoViaje.Tipo.DESPACHO, resumen, pesoTon, null, despachador));
            auditoria.save(Auditoria.de(despachador.getEmail(), Auditoria.Accion.CREAR_VIAJE,
                    v.getCodigo() + " · " + camion.getPlaca() + " · " + aToneladas(pesoTon) + " t de " + carga));
            return v;
        });
        flash.addFlashAttribute("ok", "Viaje " + creado.getCodigo() + " despachado: " + camion.getPlaca() + " con "
                + aToneladas(pesoTon) + " t de " + carga + ".");
        return "redirect:/viajes/" + creado.getId();
    }

    @GetMapping("/viajes/{id}")
    String detalle(@PathVariable Long id, Principal principal, Model model, RedirectAttributes flash) {
        Usuario yo = yo(principal);
        Viaje viaje = viajes.findById(id).orElse(null);
        if (viaje == null) {
            flash.addFlashAttribute("error", "El viaje no existe.");
            return "redirect:/viajes";
        }
        if (yo.getRol() == Usuario.Rol.CONDUCTOR && !viaje.getConductor().getId().equals(yo.getId())) {
            flash.addFlashAttribute("error", "Este viaje no está asignado a ti.");
            return "redirect:/viajes";
        }
        List<EventoViaje> historial = eventos.findByViajeIdOrderBySecuenciaAsc(id);
        Set<EventoViaje.Tipo> hechos = historial.stream().map(EventoViaje::getTipo).collect(Collectors.toSet());
        // Tipos de evento que el rol actual puede registrar en este momento (según el estado y lo ya registrado).
        List<EventoViaje.Tipo> opciones = EventoViaje.Tipo.de(yo.getRol()).stream()
                .filter(t -> viaje.motivoRechazo(t, hechos) == null).toList();
        model.addAttribute("viaje", viaje);
        model.addAttribute("historial", historial);
        model.addAttribute("opciones", opciones);
        model.addAttribute("analisis", viaje.analizar(historial));
        model.addAttribute("esperaBodega", yo.getRol() == Usuario.Rol.CONDUCTOR && viaje.getEstado() == Viaje.Estado.EN_CURSO
                && !opciones.contains(EventoViaje.Tipo.ENTREGA));
        return "viaje";
    }

    private String vistaLista(Usuario yo, Model model) {
        // El Conductor solo ve sus viajes; los demás roles autorizados ven todos (HU-09).
        List<Viaje> lista = yo.getRol() == Usuario.Rol.CONDUCTOR
                ? viajes.findByConductorIdOrderByIdDesc(yo.getId()) : viajes.findAllByOrderByIdDesc();
        model.addAttribute("lista", lista);
        model.addAttribute("analisis", Analisis.deTodos(lista, eventos.findAllByOrderByViajeIdAscSecuenciaAsc()));
        if (yo.getRol() == Usuario.Rol.DESPACHADOR) {
            model.addAttribute("clientes", usuarios.findByRolAndEstadoOrderByNombreAsc(Usuario.Rol.CLIENTE, Usuario.Estado.ACTIVO));
            model.addAttribute("conductores", usuarios.findByRolAndEstadoOrderByNombreAsc(Usuario.Rol.CONDUCTOR, Usuario.Estado.ACTIVO));
            model.addAttribute("flota", camiones.findAllByOrderByCreadoEnDesc());
        }
        return "viajes";
    }

    private Usuario buscarActivo(Long id, Usuario.Rol rol) {
        if (id == null) return null;
        return usuarios.findById(id)
                .filter(u -> u.getRol() == rol && u.getEstado() == Usuario.Estado.ACTIVO).orElse(null);
    }

    private Usuario yo(Principal principal) {
        return usuarios.findByEmail(principal.getName()).orElseThrow();
    }

    private static String aToneladas(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString();
    }
}
