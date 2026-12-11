package sistemagestioncontactosbackend.config;

import jakarta.servlet.DispatcherType;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.session.web.http.CookieSerializer;

@Configuration
@EnableConfigurationProperties(AppProperties.class)
public class SeguridadConfig {

	/**
	 * Login por formulario (RF-01), cierre de sesión (RF-04) y acceso solo con sesión (RF-05).
	 * CSRF queda activo, como viene por defecto.
	 */
	@Bean
	SecurityFilterChain cadenaDeSeguridad(HttpSecurity http, CookieSerializer cookieDeSesion) throws Exception {
		http
				// Renueva la cookie en cada uso (RF-03). Va después del cierre de sesión,
				// para no volver a enviar una cookie que se acaba de borrar
				.addFilterAfter(new RenovacionDeSesionFilter(cookieDeSesion), LogoutFilter.class)
				.authorizeHttpRequests(rutas -> rutas  //Quien puede entra 
				        
						.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()//pueden entra los avisos de error
						// Lo único público: el login y sus hojas de estilo
						.requestMatchers("/login", "/css/**").permitAll()//el login y estilos CSS 
						.anyRequest().authenticated())//para todos exige session 
				.formLogin(formulario -> formulario //como se inicia sección  
						.loginPage("/login") //primero te lleva a la página de login y llama a la función login
						// para autentificar si es correcto puede acceder a la tabla contactos  y si falla vuelve al login con error 
						.defaultSuccessUrl("/contactos", true)
						// Un solo destino para cualquier fallo: no se revela qué dato falló
						.failureUrl("/login?error"))
				// Solo por POST con token CSRF (RF-04). Spring Security invalida la sesión,
				// y Spring Session la borra de la base
				.logout(salida -> salida
						.logoutSuccessUrl("/login?salir")//redireción 
						.deleteCookies("SESSION"));
		return http.build();
	}

	/** Devuelve el cifrador de contraseñas no cifra contraseñas es la herramienta */
	@Bean
	PasswordEncoder cifradorDeContrasenas() {
		return new BCryptPasswordEncoder(12);
	}

}
