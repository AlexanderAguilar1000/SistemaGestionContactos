package sistemagestioncontactosbackend.foto.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import sistemagestioncontactosbackend.comun.ReglaNegocioException;
import sistemagestioncontactosbackend.comun.ReglaNegocioException.ErrorDeCampo;

/**
 * Tipo real y peso de la foto (T-31, RF-14). El servicio solo recibe los bytes: el nombre y el
 * Content-Type del archivo no se usan, así que un ".jpg" que es un PDF se rechaza por su contenido.
 */
class FotoServiceTest {

	private static final int DOS_MB = 2_097_152;

	private static final byte[] FIRMA_JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };

	private static final byte[] FIRMA_PNG = { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };

	private final FotoService servicio = new FotoService();

	/** Bytes que empiezan con la firma dada y se rellenan hasta el largo pedido. */
	private static byte[] conFirma(byte[] firma, int largo) {
		byte[] datos = new byte[largo];
		System.arraycopy(firma, 0, datos, 0, Math.min(firma.length, largo));
		return datos;
	}

	private void assertRechazo(byte[] datos, String mensajeEsperado) {
		assertThatThrownBy(() -> servicio.reconocerTipo(datos))
				.isInstanceOfSatisfying(ReglaNegocioException.class, e -> assertThat(e.getErrores())
						.containsExactly(new ErrorDeCampo("foto", mensajeEsperado)));
	}

	// Casos válidos

	@Test
	void reconoceUnJpegPorSusPrimerosBytes() {
		assertThat(servicio.reconocerTipo(conFirma(FIRMA_JPEG, 100))).isEqualTo(TipoImagen.JPEG);
		assertThat(TipoImagen.JPEG.getTipoMime()).isEqualTo("image/jpeg");
	}

	@Test
	void reconoceUnPngPorSusPrimerosBytes() {
		assertThat(servicio.reconocerTipo(conFirma(FIRMA_PNG, 100))).isEqualTo(TipoImagen.PNG);
		assertThat(TipoImagen.PNG.getTipoMime()).isEqualTo("image/png");
	}

	@Test
	void aceptaExactamenteDosMegabytes() {
		assertThat(servicio.reconocerTipo(conFirma(FIRMA_PNG, DOS_MB))).isEqualTo(TipoImagen.PNG);
	}

	@Test
	void aceptaUnArchivoDeSoloLaFirma() {
		assertThat(servicio.reconocerTipo(FIRMA_JPEG)).isEqualTo(TipoImagen.JPEG);
		assertThat(servicio.reconocerTipo(FIRMA_PNG)).isEqualTo(TipoImagen.PNG);
	}

	// Rechazos por peso

	@Test
	void rechazaUnArchivoDeCeroBytes() {
		assertRechazo(new byte[0], "Archivo vacío");
	}

	@Test
	void rechazaUnArchivoNulo() {
		assertRechazo(null, "Archivo vacío");
	}

	@Test
	void rechazaUnByteMasDeDosMegabytes() {
		assertRechazo(conFirma(FIRMA_PNG, DOS_MB + 1), "Supera 2 MB");
	}

	@Test
	void elPesoSeRevisaAntesQueElFormato() {
		// Un archivo enorme que no es imagen dice "Supera 2 MB", sin examinar su contenido
		assertRechazo(new byte[DOS_MB + 1], "Supera 2 MB");
	}

	// Rechazos por formato

	@Test
	void rechazaUnPdfAunqueSeLlameJpg() {
		byte[] pdf = "%PDF-1.7\n1 0 obj\n<< >>\nendobj\n".getBytes(StandardCharsets.US_ASCII);
		assertRechazo(pdf, "Formato no permitido");
	}

	@Test
	void rechazaUnSvgAunqueSeLlamePng() {
		byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"10\" height=\"10\"/>"
				.getBytes(StandardCharsets.UTF_8);
		assertRechazo(svg, "Formato no permitido");
	}

	@Test
	void rechazaUnGif() {
		assertRechazo("GIF89a\u0001\u0000\u0001\u0000".getBytes(StandardCharsets.ISO_8859_1), "Formato no permitido");
	}

	@Test
	void rechazaUnaFirmaIncompleta() {
		// Dos bytes de JPEG y siete de PNG: falta un byte para ser una firma
		assertRechazo(Arrays.copyOf(FIRMA_JPEG, 2), "Formato no permitido");
		assertRechazo(Arrays.copyOf(FIRMA_PNG, 7), "Formato no permitido");
	}

	@Test
	void rechazaUnaFirmaQueNoEstaAlPrincipio() {
		byte[] datos = new byte[20];
		System.arraycopy(FIRMA_PNG, 0, datos, 5, FIRMA_PNG.length);
		assertRechazo(datos, "Formato no permitido");
	}

	@Test
	void elMensajeDeRechazoNoIncluyeElContenidoDelArchivo() {
		byte[] texto = "dato-personal-ficticio".getBytes(StandardCharsets.UTF_8);
		assertThatThrownBy(() -> servicio.reconocerTipo(texto)).isInstanceOfSatisfying(ReglaNegocioException.class,
				e -> assertThat(e.getErrores().toString()).doesNotContain("dato-personal-ficticio"));
	}

}
