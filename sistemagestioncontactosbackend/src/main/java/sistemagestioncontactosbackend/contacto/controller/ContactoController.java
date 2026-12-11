package sistemagestioncontactosbackend.contacto.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ContactoController {

	/** Página a la que se llega tras iniciar sesión (RF-01). La lista se hará en T-26 (RF-15). */
	@GetMapping("/contactos")
	public String lista() {
		return "contactos/lista";
	}

}
