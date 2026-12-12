package sistemagestioncontactosbackend.foto.service;

import java.util.List;

import org.springframework.stereotype.Service;

import sistemagestioncontactosbackend.comun.ReglaNegocioException;
import sistemagestioncontactosbackend.comun.ReglaNegocioException.ErrorDeCampo;

/**
 * Valida la foto de un contacto (RF-14). Por ahora comprueba el peso y el tipo real; las dimensiones, la
 * imagen dañada y la recodificación llegan en T-32 y T-33.
 */
@Service
public class FotoService {

	/** 2 MB exactos: 2 097 152 bytes se aceptan, uno más no. */
	static final int MAXIMO_BYTES = 2_097_152;

	private static final String CAMPO = "foto";

	/**
	 * Decide el tipo por los primeros bytes del contenido. No usa el nombre del archivo ni el Content-Type,
	 * que quien sube el archivo puede falsear.
	 *
	 * @return el tipo de imagen
	 * @throws ReglaNegocioException si está vacío, pesa más de 2 MB o no es JPEG ni PNG
	 */
	public TipoImagen reconocerTipo(byte[] datos) {
		// El peso va primero: no se examina el contenido de un archivo que ya sobra
		if (datos == null || datos.length == 0) {
			throw rechazo("Archivo vacío");
		}
		if (datos.length > MAXIMO_BYTES) {
			throw rechazo("Supera 2 MB");
		}
		for (TipoImagen tipo : TipoImagen.values()) {
			if (tipo.empiezaCon(datos)) {
				return tipo;
			}
		}
		throw rechazo("Formato no permitido");
	}

	private static ReglaNegocioException rechazo(String mensaje) {
		return new ReglaNegocioException(List.of(new ErrorDeCampo(CAMPO, mensaje)));
	}

}
