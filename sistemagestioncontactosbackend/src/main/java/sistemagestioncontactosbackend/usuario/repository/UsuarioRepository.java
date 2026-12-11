package sistemagestioncontactosbackend.usuario.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import sistemagestioncontactosbackend.usuario.model.Rol;
import sistemagestioncontactosbackend.usuario.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

	boolean existsByRol(Rol rol);

	/** El correo debe llegar ya en minúsculas. */
	Optional<Usuario> findByCorreo(String correo);

	/** El correo debe llegar ya en minúsculas. */
	boolean existsByCorreo(String correo);

}
