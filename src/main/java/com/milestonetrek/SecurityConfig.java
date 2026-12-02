package com.milestonetrek;

import com.milestonetrek.model.Auditoria;
import com.milestonetrek.model.Usuario;
import com.milestonetrek.repository.AuditoriaRepository;
import com.milestonetrek.repository.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** HU-02 (sesión y bloqueo), HU-04, Sprint 2 y Sprint 3 (acceso por rol y auditoría de sesión). Contraseñas con BCrypt. */
@Configuration
public class SecurityConfig implements WebMvcConfigurer {

    private final UsuarioRepository usuarios;
    private final AuditoriaRepository auditoria;

    public SecurityConfig(UsuarioRepository usuarios, AuditoriaRepository auditoria) {
        this.usuarios = usuarios;
        this.auditoria = auditoria;
    }

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    UserDetailsService userDetailsService() {
        return email -> usuarios.findByEmail(email.trim().toLowerCase())
                .map(u -> User.withUsername(u.getEmail())
                        .password(u.getPasswordHash())
                        .authorities(u.getRol() == null ? "ROLE_SIN_ROL" : "ROLE_" + u.getRol().name())
                        .disabled(u.getEstado() != Usuario.Estado.ACTIVO)
                        .accountLocked(u.isBloqueada())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException(email));
    }

    @Bean
    SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/login", "/registro", "/css/**", "/js/**", "/fonts/**", "/webjars/**", "/error").permitAll()
                        // Página de presentación pública (quien ya tiene sesión es redirigido a /inicio).
                        .requestMatchers(HttpMethod.GET, "/").permitAll()
                        // Sprint 3 (HU-10): consulta pública del QR, solo lectura y sin sesión.
                        .requestMatchers(HttpMethod.GET, "/q/*").permitAll()
                        .requestMatchers("/usuarios/**").hasRole("ADMINISTRADOR")
                        .requestMatchers("/camiones/**").hasAnyRole("ADMINISTRADOR", "DESPACHADOR")
                        // Sprint 2: viajes (HU-06 a HU-09). Las reglas más específicas van primero.
                        .requestMatchers(HttpMethod.POST, "/viajes").hasRole("DESPACHADOR")
                        .requestMatchers(HttpMethod.POST, "/viajes/*/eventos").hasRole("CONDUCTOR")
                        .requestMatchers(HttpMethod.POST, "/viajes/*/pesaje").hasRole("SUPERVISOR_BODEGA")
                        // Sprint 3: Auditor (HU-11, HU-12) y Cliente (HU-10)
                        .requestMatchers(HttpMethod.POST, "/viajes/*/integridad").hasRole("AUDITOR")
                        .requestMatchers("/integridad/**", "/auditoria/**").hasRole("AUDITOR")
                        .requestMatchers("/mis-cargas/**").hasRole("CLIENTE")
                        .requestMatchers("/viajes", "/viajes/**")
                                .hasAnyRole("ADMINISTRADOR", "DESPACHADOR", "CONDUCTOR", "SUPERVISOR_BODEGA", "AUDITOR")
                        .anyRequest().authenticated())
                .formLogin(f -> f.loginPage("/login")
                        .successHandler(exito()).failureHandler(fallo()).permitAll())
                .logout(l -> l.logoutSuccessUrl("/login?salio")
                        .addLogoutHandler((req, res, auth) -> {
                            if (auth != null) {
                                auditoria.save(Auditoria.de(auth.getName(), Auditoria.Accion.CIERRE_SESION, "Cierre de sesión"));
                            }
                        }));
        return http.build();
    }

    private AuthenticationSuccessHandler exito() {
        return (req, res, auth) -> {
            Usuario u = usuarios.findByEmail(auth.getName()).orElseThrow();
            u.reiniciarIntentos();
            usuarios.save(u);
            auditoria.save(Auditoria.de(u.getEmail(), Auditoria.Accion.INICIO_SESION, "Inicio de sesión como " + u.getRol().getEtiqueta()));
            res.sendRedirect(u.isDebeCambiarClave() ? "/cambiar-clave" : "/inicio");
        };
    }

    private AuthenticationFailureHandler fallo() {
        return (req, res, ex) -> {
            String email = req.getParameter("username") == null ? "" : req.getParameter("username").trim().toLowerCase();
            String destino = "/login?error=credenciales";
            String motivo = "Correo o contraseña incorrectos";
            if (ex instanceof LockedException) {
                destino = "/login?error=bloqueada";
                motivo = "Intento sobre una cuenta bloqueada";
            } else if (ex instanceof DisabledException) {
                boolean pendiente = usuarios.findByEmail(email).map(u -> u.getEstado() == Usuario.Estado.PENDIENTE).orElse(false);
                destino = "/login?error=" + (pendiente ? "pendiente" : "inactiva");
                motivo = pendiente ? "Intento con cuenta pendiente de rol" : "Intento con cuenta desactivada";
            } else if (ex instanceof BadCredentialsException) {
                Usuario u = usuarios.findByEmail(email).orElse(null);
                if (u != null) {
                    u.registrarFallo();
                    usuarios.save(u);
                    destino = u.isBloqueada() ? "/login?error=bloqueada"
                            : "/login?error=credenciales&n=" + (Usuario.MAX_INTENTOS - u.getIntentosFallidos());
                    if (u.isBloqueada()) {
                        auditoria.save(Auditoria.de(email, Auditoria.Accion.CUENTA_BLOQUEADA,
                                "Cuenta bloqueada tras " + Usuario.MAX_INTENTOS + " intentos fallidos"));
                    }
                }
            }
            auditoria.save(Auditoria.de(email, Auditoria.Accion.SESION_FALLIDA, motivo));
            res.sendRedirect(destino);
        };
    }

    /** Si el Administrador restableció la clave, obliga a cambiarla antes de seguir. */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object h) throws Exception {
                var auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)
                        && !req.getRequestURI().equals("/cambiar-clave")
                        && usuarios.findByEmail(auth.getName()).map(Usuario::isDebeCambiarClave).orElse(false)) {
                    res.sendRedirect("/cambiar-clave");
                    return false;
                }
                return true;
            }
        }).excludePathPatterns("/css/**", "/js/**", "/fonts/**", "/webjars/**", "/error", "/logout");
    }
}
