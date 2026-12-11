package sistemagestioncontactosbackend.seguridad.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import sistemagestioncontactosbackend.config.AppProperties;
import sistemagestioncontactosbackend.usuario.model.Rol;
import sistemagestioncontactosbackend.usuario.model.Usuario;
import sistemagestioncontactosbackend.usuario.repository.UsuarioRepository;
import sistemagestioncontactosbackend.usuario.service.PoliticaContrasena;

/** Creación del administrador inicial (T-07, RF-06). */
class AdministradorInicialTest {

	private static final String NOMBRE = "Administrador Ficticio";

	private static final String CORREO = "admin@ejemplo.pe";

	private static final String CONTRASENA = "ClaveFicticia2026";

	private final UsuarioRepository usuarios = mock(UsuarioRepository.class);

	private final BCryptPasswordEncoder cifrador = new BCryptPasswordEncoder(12);

	@Test
	void sinAdminLoCreaActivoYConLaContrasenaCifradaConBCrypt() {
		crear(NOMBRE, CORREO, CONTRASENA);

		Usuario admin = usuarioGuardado();
		assertThat(admin.getNombre()).isEqualTo(NOMBRE);
		assertThat(admin.getCorreo()).isEqualTo(CORREO);
		assertThat(admin.getRol()).isEqualTo(Rol.ADMIN);
		assertThat(admin.isActivo()).isTrue();
		assertThat(admin.getContrasenaHash()).startsWith("$2a$12$").doesNotContain(CONTRASENA);
		assertThat(cifrador.matches(CONTRASENA, admin.getContrasenaHash())).isTrue();
	}

	@Test
	void guardaElCorreoEnMinusculasYSinEspaciosAlrededor() {
		crear("  " + NOMBRE + "  ", "  Admin@Ejemplo.PE ", CONTRASENA);

		Usuario admin = usuarioGuardado();
		assertThat(admin.getCorreo()).isEqualTo(CORREO);
		assertThat(admin.getNombre()).isEqualTo(NOMBRE);
	}

	@Test
	void siYaHayUnAdminNoCreaOtroNiExigeLasVariables() {
		when(usuarios.existsByRol(Rol.ADMIN)).thenReturn(true);

		crear(null, null, null);

		verify(usuarios, never()).save(any());
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void sinNombreNoArranca(String nombre) {
		assertNoArranca(nombre, CORREO, CONTRASENA, "ADMIN_NOMBRE");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void sinCorreoNoArranca(String correo) {
		assertNoArranca(NOMBRE, correo, CONTRASENA, "ADMIN_CORREO");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void sinContrasenaNoArranca(String contrasena) {
		assertNoArranca(NOMBRE, CORREO, contrasena, "ADMIN_CONTRASENA");
	}

	@Test
	void conUnaContrasenaDebilNoArrancaYElMensajeNoLaMuestra() {
		assertThatThrownBy(() -> crear(NOMBRE, CORREO, "sinnumeros"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("ADMIN_CONTRASENA")
				.hasMessageContaining("al menos una letra y un número")
				.hasMessageNotContaining("sinnumeros");
		verify(usuarios, never()).save(any());
	}

	// La base rechazaría estos datos con un error que mostraría el correo en los logs (RNF-02)

	@Test
	void siElCorreoYaEsDeOtroUsuarioNoArrancaYElMensajeNoLoMuestra() {
		when(usuarios.existsByCorreo(CORREO)).thenReturn(true);

		assertThatThrownBy(() -> crear(NOMBRE, CORREO, CONTRASENA))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("ADMIN_CORREO")
				.hasMessageNotContaining(CORREO);
		verify(usuarios, never()).save(any());
	}

	@Test
	void conUnNombreDemasiadoLargoNoArranca() {
		assertNoArranca("a".repeat(101), CORREO, CONTRASENA, "ADMIN_NOMBRE");
	}

	@Test
	void conUnCorreoDemasiadoLargoNoArranca() {
		assertNoArranca(NOMBRE, "a".repeat(250) + "@ejemplo.pe", CONTRASENA, "ADMIN_CORREO");
	}

	@Test
	void lasPropiedadesNoMuestranLaContrasenaAlImprimirse() {
		AppProperties propiedades = new AppProperties(new AppProperties.Admin(NOMBRE, CORREO, CONTRASENA), true);

		assertThat(propiedades.toString()).doesNotContain(CONTRASENA).doesNotContain(CORREO);
	}

	private void crear(String nombre, String correo, String contrasena) {
		AppProperties propiedades = new AppProperties(new AppProperties.Admin(nombre, correo, contrasena), true);
		new AdministradorInicial(usuarios, new PoliticaContrasena(), cifrador, propiedades).run(null);
	}

	private void assertNoArranca(String nombre, String correo, String contrasena, String variable) {
		assertThatThrownBy(() -> crear(nombre, correo, contrasena))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining(variable)
				.hasMessageNotContaining(CONTRASENA);
		verify(usuarios, never()).save(any());
	}

	private Usuario usuarioGuardado() {
		ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
		verify(usuarios).save(captor.capture());
		return captor.getValue();
	}

}
