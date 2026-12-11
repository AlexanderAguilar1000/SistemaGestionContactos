package sistemagestioncontactosbackend.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

@Configuration
public class SesionConfig {

	/**
	 * La cookie de sesión (RF-03, RNF-01). Spring Session usa este bean en lugar de crear el suyo.
	 */
	@Bean
	CookieSerializer cookieDeSesion(AppProperties propiedades,
			@Value("${spring.session.timeout}") Duration plazo) {
		DefaultCookieSerializer cookie = new DefaultCookieSerializer();
		// Dura lo mismo que la sesión en el servidor; sin esto se borraría al cerrar el navegador
		cookie.setCookieMaxAge((int) plazo.toSeconds());
		// JavaScript no puede leerla
		cookie.setUseHttpOnlyCookie(true);
		// No se envía en los formularios que lleguen desde otras webs
		cookie.setSameSite("Lax");
		// Solo viaja por HTTPS
		cookie.setUseSecureCookie(propiedades.cookieSegura());
		return cookie;
	}

}
