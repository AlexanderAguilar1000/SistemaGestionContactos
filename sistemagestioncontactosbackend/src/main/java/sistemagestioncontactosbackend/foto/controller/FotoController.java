package sistemagestioncontactosbackend.foto.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import sistemagestioncontactosbackend.foto.service.FotoConsultaService;
import sistemagestioncontactosbackend.foto.service.FotoConsultaService.FotoParaMostrar;

/**
 * Sirve la foto de un contacto (RF-05, RF-14). Como cualquier otra ruta, exige sesión: la foto no es un
 * recurso público.
 */
@RestController
public class FotoController {

	private final FotoConsultaService servicio;

	public FotoController(FotoConsultaService servicio) {
		this.servicio = servicio;
	}

	/**
	 * La imagen, con el tipo con que se guardó. No se guarda en caché (ni siquiera la del navegador) y
	 * <code>nosniff</code> impide que el navegador la interprete como otra cosa. Sin foto: 404, y la vista
	 * muestra el avatar.
	 */
	@GetMapping("/contactos/{id}/foto")
	public ResponseEntity<byte[]> foto(@PathVariable Long id) {
		FotoParaMostrar foto = servicio.buscar(id);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(foto.tipo()))
				.header(HttpHeaders.CACHE_CONTROL, "private, no-store")
				.header("X-Content-Type-Options", "nosniff")
				.body(foto.datos());
	}

}
