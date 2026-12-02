package com.milestonetrek.controller;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.milestonetrek.model.Analisis;
import com.milestonetrek.model.EventoViaje;
import com.milestonetrek.model.Usuario;
import com.milestonetrek.model.Viaje;
import com.milestonetrek.repository.EventoViajeRepository;
import com.milestonetrek.repository.UsuarioRepository;
import com.milestonetrek.repository.ViajeRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/**
 * HU-10: código QR de cada viaje (ZXing, dentro de la aplicación) y la consulta pública de solo lectura.
 * /qr/{id} exige sesión; /q/{codigo} no la exige (ver SecurityConfig) y solo muestra el estado básico:
 * sin nombres de personas, sin hashes y sin ninguna acción de escritura.
 */
@Controller
public class QrController {

    private final ViajeRepository viajes;
    private final EventoViajeRepository eventos;
    private final UsuarioRepository usuarios;
    private final String baseUrl;

    public QrController(ViajeRepository viajes, EventoViajeRepository eventos, UsuarioRepository usuarios,
                        @Value("${milestonetrek.base-url:}") String baseUrl) {
        this.viajes = viajes;
        this.eventos = eventos;
        this.usuarios = usuarios;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
    }

    /** Imagen SVG del QR que apunta a la consulta pública del viaje. */
    @GetMapping("/qr/{id}")
    ResponseEntity<String> qr(@PathVariable Long id, Principal principal, HttpServletRequest request) {
        Usuario yo = usuarios.findByEmail(principal.getName()).orElseThrow();
        Viaje viaje = viajes.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean propio = switch (yo.getRol()) {
            case CLIENTE -> viaje.getCliente().getId().equals(yo.getId());
            case CONDUCTOR -> viaje.getConductor().getId().equals(yo.getId());
            default -> true;
        };
        if (!propio) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        String url = urlBase(request) + "/q/" + viaje.getCodigoPublico();
        try {
            BitMatrix m = new QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 0, 0,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M));
            return ResponseEntity.ok().contentType(MediaType.valueOf("image/svg+xml"))
                    .body(aSvg(m.getWidth(), (x, y) -> m.get(x, y)));
        } catch (WriterException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo generar el QR");
        }
    }

    /** Consulta pública (sin iniciar sesión): estado básico del viaje. */
    @GetMapping("/q/{codigo}")
    String publico(@PathVariable String codigo, Model model) {
        Viaje viaje = viajes.findByCodigoPublico(codigo).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        List<EventoViaje> historial = eventos.findByViajeIdOrderBySecuenciaAsc(viaje.getId());
        Analisis analisis = viaje.analizar(historial);
        model.addAttribute("viaje", viaje);
        model.addAttribute("historial", historial);
        model.addAttribute("analisis", analisis);
        return "publico";
    }

    private String urlBase(HttpServletRequest req) {
        if (!baseUrl.isEmpty()) return baseUrl.replaceAll("/+$", "");
        int puerto = req.getServerPort();
        boolean estandar = ("http".equals(req.getScheme()) && puerto == 80) || ("https".equals(req.getScheme()) && puerto == 443);
        return req.getScheme() + "://" + req.getServerName() + (estandar ? "" : ":" + puerto) + req.getContextPath();
    }

    /** Dibuja la matriz como SVG: un fondo blanco y un solo trazo con todos los módulos oscuros. */
    static String aSvg(int lado, BiPredicate<Integer, Integer> oscuro) {
        StringBuilder d = new StringBuilder();
        for (int y = 0; y < lado; y++) {
            for (int x = 0; x < lado; x++) {
                if (oscuro.test(x, y)) d.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
            }
        }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + lado + " " + lado
                + "\" shape-rendering=\"crispEdges\"><rect width=\"" + lado + "\" height=\"" + lado
                + "\" fill=\"#fff\"/><path d=\"" + d + "\" fill=\"#000\"/></svg>";
    }
}
