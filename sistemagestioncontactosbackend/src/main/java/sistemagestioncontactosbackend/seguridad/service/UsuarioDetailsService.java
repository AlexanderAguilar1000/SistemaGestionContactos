package sistemagestioncontactosbackend.seguridad.service;

import java.util.Locale;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import sistemagestioncontactosbackend.usuario.model.Usuario;
import sistemagestioncontactosbackend.usuario.repository.UsuarioRepository;

/**
 * Entrega a Spring Security los datos del usuario que intenta entrar (RF-01).
 * Spring Security compara la contraseña; aquí solo se busca por correo.
 */
@Service
public class UsuarioDetailsService implements UserDetailsService {

	private final UsuarioRepository usuarios;

	public UsuarioDetailsService(UsuarioRepository usuarios) {
		this.usuarios = usuarios;
	}

	@Override
	public UserDetails loadUserByUsername(String correo) {
		// Los correos se guardan en minúsculas: así no importa cómo se escriban
		//iDENTIFICA AL USUARIO POR SU CORREO 
		Usuario usuario = usuarios.findByCorreo(correo.strip().toLowerCase(Locale.ROOT))
				// El mensaje no lleva el correo, para que no llegue a los logs (RNF-02)
				.orElseThrow(() -> new UsernameNotFoundException("No existe el usuario"));

		return User.withUsername(usuario.getCorreo())//empieza a construir el usuario a travez del nombre del correo
				.password(usuario.getContrasenaHash())
				.roles(usuario.getRol().name())
				.disabled(!usuario.isActivo())
				.build();
	}

}
