package sistemagestioncontactosbackend.seguridad.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Pantalla de inicio de sesión (RF-01). El envío del formulario lo procesa Spring Security. */
@Controller
public class LoginController {

	@GetMapping("/login")
	public String mostrar(Authentication sesion) {
		// Sin sesión llega null
		return sesion == null ? "login" : "redirect:/contactos";
	}

}
