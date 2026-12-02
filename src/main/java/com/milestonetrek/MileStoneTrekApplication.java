package com.milestonetrek;

import com.milestonetrek.model.Usuario;
import com.milestonetrek.repository.UsuarioRepository;
import com.milestonetrek.repository.ViajeRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
public class MileStoneTrekApplication {

	public static void main(String[] args) {
		SpringApplication.run(MileStoneTrekApplication.class, args);
	}

	/** Sprint 3: los viajes creados en el Sprint 2 no tienen código público para el QR; se les asigna uno. */
	@Bean
	CommandLineRunner codigosPublicos(ViajeRepository viajes) {
		return args -> viajes.findByCodigoPublicoIsNull().forEach(v -> {
			v.asegurarCodigoPublico();
			viajes.save(v);
		});
	}

	/** Crea el Administrador inicial si no existe (datos ficticios de demostración). */
	@Bean
	CommandLineRunner administradorInicial(UsuarioRepository usuarios, PasswordEncoder encoder) {
		return args -> {
			if (!usuarios.existsByEmail("admin@milestonetrek.com")) {
				usuarios.save(new Usuario("Administrador", "admin@milestonetrek.com", encoder.encode("Admin1234"),
						Usuario.Tipo.CORPORATIVO, Usuario.Rol.ADMINISTRADOR, Usuario.Estado.ACTIVO));
			}
		};
	}
}
