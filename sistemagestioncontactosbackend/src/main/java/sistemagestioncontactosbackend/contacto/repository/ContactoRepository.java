package sistemagestioncontactosbackend.contacto.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import sistemagestioncontactosbackend.contacto.model.Contacto;

public interface ContactoRepository extends JpaRepository<Contacto, Long> {

	boolean existsByDni(String dni);

}
