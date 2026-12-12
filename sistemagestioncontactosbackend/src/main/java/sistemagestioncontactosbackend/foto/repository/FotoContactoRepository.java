package sistemagestioncontactosbackend.foto.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import sistemagestioncontactosbackend.foto.model.FotoContacto;

/** Acceso a las fotos de los contactos (clave: el id del contacto). */
public interface FotoContactoRepository extends JpaRepository<FotoContacto, Long> {
}
