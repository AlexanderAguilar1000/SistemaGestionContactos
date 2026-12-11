package sistemagestioncontactosbackend.comun;

import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Convierte los errores en páginas en español, sin detalles técnicos. */
@ControllerAdvice
public class ManejadorErroresGlobal {

	@ExceptionHandler(RecursoNoEncontradoException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public String noEncontrado(RecursoNoEncontradoException error, Model modelo) {
		modelo.addAttribute("mensaje", error.getMessage());
		return "error/404";
	}

	/** Un id que no es un número, como /contactos/abc, se trata igual que uno que no existe (RF-16). */
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public String idNoValido(Model modelo) {
		modelo.addAttribute("mensaje", "Contacto no encontrado");
		return "error/404";
	}

}
