package sistemagestioncontactosbackend.usuario.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import sistemagestioncontactosbackend.usuario.model.Rol;
import sistemagestioncontactosbackend.usuario.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

	boolean existsByRol(Rol rol);

	/** El correo debe llegar ya en minúsculas. */
	boolean existsByCorreo(String correo);

}
