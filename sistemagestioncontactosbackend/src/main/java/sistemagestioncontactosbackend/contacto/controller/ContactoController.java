package sistemagestioncontactosbackend.contacto.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import sistemagestioncontactosbackend.contacto.service.ContactoService;

@Controller
public class ContactoController {

	private final ContactoService servicio;

	public ContactoController(ContactoService servicio) {
		this.servicio = servicio;
	}

	/** Página a la que se llega tras iniciar sesión (RF-01). La lista se hará en T-26 (RF-15). */
	@GetMapping("/contactos")
	public String lista() {
		return "contactos/lista";
	}

	/** Detalle de un contacto (RF-16). */
	@GetMapping("/contactos/{id}")
	public String detalle(@PathVariable Long id, Model modelo) {
		modelo.addAttribute("contacto", servicio.detalle(id));//esto permite enviar del controlador a la vista un objeto , pero lo hace
		                                                      //con una etiqueta .entonces en la vista pongo contacto y este tendra acceso al objeto ContactoDetalle
		return "contactos/detalle";
	}

}
