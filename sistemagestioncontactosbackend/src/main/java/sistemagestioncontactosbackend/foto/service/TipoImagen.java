package sistemagestioncontactosbackend.foto.service;

/** Formatos de foto permitidos (RF-14), con la firma con que empiezan sus archivos. */
public enum TipoImagen {

	JPEG("image/jpeg", new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF }),

	PNG("image/png", new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A });

	private final String tipoMime;

	private final byte[] firma;

	TipoImagen(String tipoMime, byte[] firma) {
		this.tipoMime = tipoMime;
		this.firma = firma;
	}

	/** Valor que se guarda en la columna {@code tipo} de {@code foto_contacto}. */
	public String getTipoMime() {
		return tipoMime;
	}

	/** @return verdadero si los datos empiezan con la firma de este formato */
	boolean empiezaCon(byte[] datos) {
		if (datos.length < firma.length) {
			return false;
		}
		for (int i = 0; i < firma.length; i++) {
			if (datos[i] != firma[i]) {
				return false;
			}
		}
		return true;
	}

}
