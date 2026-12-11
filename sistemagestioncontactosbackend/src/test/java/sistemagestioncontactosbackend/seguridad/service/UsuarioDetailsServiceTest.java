package sistemagestioncontactosbackend.seguridad.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import sistemagestioncontactosbackend.usuario.model.Rol;
import sistemagestioncontactosbackend.usuario.model.Usuario;
import sistemagestioncontactosbackend.usuario.repository.UsuarioRepository;

/** Carga del usuario que intenta entrar (T-08, RF-01). */
class UsuarioDetailsServiceTest {

	private static final String CORREO = "ana@ejemplo.pe";

	private static final String HASH = "x".repeat(60);

	private final UsuarioRepository usuarios = mock(UsuarioRepository.class);

	private final UsuarioDetailsService servicio = new UsuarioDetailsService(usuarios);

	@Test
	void encuentraElCorreoSinDistinguirMayusculas() {
		guardado(new Usuario("Ana Ficticia", CORREO, HASH, Rol.ADMIN));

		UserDetails cargado = servicio.loadUserByUsername("  ANA@Ejemplo.PE ");

		assertThat(cargado.getUsername()).isEqualTo(CORREO);
		assertThat(cargado.getPassword()).isEqualTo(HASH);
		assertThat(cargado.isEnabled()).isTrue();
		assertThat(cargado.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
	}

	@Test
	void unUsuarioInactivoQuedaDeshabilitado() {
		Usuario inactivo = mock(Usuario.class);
		when(inactivo.getCorreo()).thenReturn(CORREO);
		when(inactivo.getContrasenaHash()).thenReturn(HASH);
		when(inactivo.getRol()).thenReturn(Rol.USUARIO);
		when(inactivo.isActivo()).thenReturn(false);
		guardado(inactivo);

		assertThat(servicio.loadUserByUsername(CORREO).isEnabled()).isFalse();
	}

	@Test
	void rechazaUnCorreoQueNoExisteSinRepetirloEnElMensaje() {
		assertThatThrownBy(() -> servicio.loadUserByUsername("nadie@ejemplo.pe"))
				.isInstanceOf(UsernameNotFoundException.class)
				.hasMessageNotContaining("nadie@ejemplo.pe");
	}

	private void guardado(Usuario usuario) {//si el usuario esta en la base de datos su correo retorna el usuario 
		when(usuarios.findByCorreo(CORREO)).thenReturn(Optional.of(usuario));
	}

}
