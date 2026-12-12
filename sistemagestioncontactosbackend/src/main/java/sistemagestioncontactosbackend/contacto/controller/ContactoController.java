package sistemagestioncontactosbackend.contacto.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sistemagestioncontactosbackend.comun.ReglaNegocioException;
import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.service.ContactoService;

@Controller
public class ContactoController {

	private final ContactoService servicio;

	public ContactoController(ContactoService servicio) {
		this.servicio = servicio;
	}

	/**
	 * Página a la que se llega tras iniciar sesión (RF-01): la lista de contactos de 10 en 10 (RF-15).
	 * Con <code>q</code> muestra solo los que coinciden con la búsqueda. El término y el número de página
	 * llegan como texto: el servicio decide qué hacer si no son válidos.
	 */
	@GetMapping("/contactos")
	public String lista(@RequestParam(required = false) String q, @RequestParam(required = false) String pagina,
			Model modelo) {
		modelo.addAttribute("pagina", servicio.buscar(q, pagina));
		return "contactos/lista";
	}

	/** Formulario para registrar un contacto (RF-09). Va antes que /contactos/{id}, que no admite "nuevo". */
	@GetMapping("/contactos/nuevo")
	public String nuevo(Model modelo) {
		modelo.addAttribute("contacto", ContactoForm.vacio());//envia un objeto vacio  y se dirige al formulario , es bueno enviar un objeto vacio
		                                                      //porque, si envias null  es decir , el contacto no existe . Saldra error al ir al formulario del registro contacto
		                                                      
		return "contactos/formulario";
	}

	/**
	 * Registra un contacto (RF-09 a RF-13). Si algo no cumple las reglas, vuelve al formulario con cada
	 * error junto a su campo y lo escrito conservado.
	 */
	@PostMapping("/contactos")
	public String crear(@ModelAttribute("contacto") ContactoForm formulario, BindingResult resultado,
			RedirectAttributes redireccion) {
		try {
			Long id = servicio.crear(formulario);//crea el contacto
			redireccion.addFlashAttribute("aviso", "Contacto registrado");//guarda el contacto registrado para una sola petición la siguiente
			return "redirect:/contactos/" + id;//que muestre el contacto 
		}
		catch (ReglaNegocioException rechazo) {
			rechazo.getErrores().forEach(error -> resultado.rejectValue(error.campo(), "regla", error.mensaje()));
			return "contactos/formulario";
		}
	}

	/** Detalle de un contacto (RF-16). */
	@GetMapping("/contactos/{id}")
	public String detalle(@PathVariable Long id, Model modelo) {
		modelo.addAttribute("contacto", servicio.detalle(id));//esto permite enviar del controlador a la vista un objeto , pero lo hace
		                                                      //con una etiqueta .entonces en la vista pongo contacto y este tendra acceso al objeto ContactoDetalle
		return "contactos/detalle";
	}

}
