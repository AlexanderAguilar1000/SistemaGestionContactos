package sistemagestioncontactosbackend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@EnableConfigurationProperties(AppProperties.class)
public class SeguridadConfig {

	/** Devuelve el cifrador de contraseñas no cifra contraseñas es la herramienta */
	@Bean
	PasswordEncoder cifradorDeContrasenas() {
		return new BCryptPasswordEncoder(12);
	}

}
