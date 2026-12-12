package sistemagestioncontactosbackend.foto.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import sistemagestioncontactosbackend.comun.RecursoNoEncontradoException;
import sistemagestioncontactosbackend.foto.model.FotoContacto;
import sistemagestioncontactosbackend.foto.repository.FotoContactoRepository;

/** Lee la foto de un contacto para mostrarla (RF-14). Solo lectura: no valida ni guarda. */
@Service
public class FotoConsultaService {

	/** La imagen tal como se guardó y su tipo, listos para enviarse al navegador. */
	public record FotoParaMostrar(String tipo, byte[] datos) {
	}

	private final FotoContactoRepository fotos;

	public FotoConsultaService(FotoContactoRepository fotos) {
		this.fotos = fotos;
	}

	/**
	 * @throws RecursoNoEncontradoException si el contacto no existe o no tiene foto
	 */
	@Transactional(readOnly = true)
	public FotoParaMostrar buscar(Long idContacto) {
		FotoContacto foto = fotos.findById(idContacto)
				.orElseThrow(() -> new RecursoNoEncontradoException("Foto no encontrada"));
		return new FotoParaMostrar(foto.getTipo(), foto.getDatos());
	}

}
