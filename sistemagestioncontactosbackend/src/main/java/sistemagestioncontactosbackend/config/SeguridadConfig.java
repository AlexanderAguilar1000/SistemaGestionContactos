package sistemagestioncontactosbackend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableConfigurationProperties(AppProperties.class)
public class SeguridadConfig {

	/** Login por formulario (RF-01). CSRF queda activo, como viene por defecto. */
	@Bean
	SecurityFilterChain cadenaDeSeguridad(HttpSecurity http) throws Exception {
		http
				.authorizeHttpRequests(rutas -> rutas //para todo necesitas ingresar sección , pero para el login no . sino como ingresas
						.requestMatchers("/login").permitAll()
						.anyRequest().authenticated())
				.formLogin(formulario -> formulario //como se inicia sección  
						.loginPage("/login") //primero te lleva a la página de login y llama a la función login
						// para autentificar si es correcto puede acceder a la tabla contactos  y si falla vuelve al login con error 
						.defaultSuccessUrl("/contactos", true)
						// Un solo destino para cualquier fallo: no se revela qué dato falló
						.failureUrl("/login?error"));
		return http.build();
	}

	/** Devuelve el cifrador de contraseñas no cifra contraseñas es la herramienta */
	@Bean
	PasswordEncoder cifradorDeContrasenas() {
		return new BCryptPasswordEncoder(12);
	}

}
