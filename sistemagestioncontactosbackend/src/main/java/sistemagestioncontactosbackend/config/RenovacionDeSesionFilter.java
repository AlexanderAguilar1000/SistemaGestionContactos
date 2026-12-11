package sistemagestioncontactosbackend.config;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.CookieSerializer.CookieValue;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Renueva el plazo de la sesión con cada petición hecha con la sesión iniciada (RF-03).
 * Spring Session solo envía la cookie cuando cambia el identificador, así que sin este filtro
 * el navegador la borraría a los 7 días de iniciar sesión, aunque se siguiera usando.
 * <p>
 * No es un bean a propósito: Spring Boot lo registraría también fuera de la cadena de seguridad.
 */
class RenovacionDeSesionFilter extends OncePerRequestFilter {

	private final CookieSerializer cookie;

	RenovacionDeSesionFilter(CookieSerializer cookie) {
		this.cookie = cookie;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
			throws ServletException, IOException {
		// Pedir la sesión ya renueva su plazo en la base
		HttpSession sesion = peticion.getSession(false);
		if (sesion != null && SecurityContextHolder.getContext().getAuthentication() != null) {
			// Antes de continuar: después, la respuesta puede estar ya enviada
			cookie.writeCookieValue(new CookieValue(peticion, respuesta, sesion.getId()));
		}
		cadena.doFilter(peticion, respuesta);
	}

}
