package sistemagestioncontactosbackend.contacto.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sistemagestioncontactosbackend.contacto.dto.ContactoResumen;
import sistemagestioncontactosbackend.contacto.model.Contacto;

public interface ContactoRepository extends JpaRepository<Contacto, Long> {

	boolean existsByDni(String dni);

	/** Si otro contacto distinto del indicado ya usa ese DNI (RF-11, al editar). */
	boolean existsByDniAndIdNot(String dni, Long id);

	/** Una página de la lista (RF-15). El orden llega en el Pageable. No carga teléfonos ni correos. */
	//cantidad de contactos
	@Query(value = """
			select new sistemagestioncontactosbackend.contacto.dto.ContactoResumen(
				c.id, c.primerNombre, c.segundoNombre, c.apellidoPaterno, c.apellidoMaterno, c.dni)
			from Contacto c
			""", countQuery = "select count(c) from Contacto c")
	Page<ContactoResumen> listar(Pageable paginacion);

	/**
	 * Contactos cuyo texto de búsqueda (en minúsculas y sin tildes) contiene el patrón (RF-15). El patrón
	 * ya trae los % de los extremos y los comodines del término escapados con \.
	 */
	//texto busqueda obtiene todos los datos del contacto y lo concadena entonces cuando busco identifica que elemento estoy buscando
	@Query(value = """
			select new sistemagestioncontactosbackend.contacto.dto.ContactoResumen(
				c.id, c.primerNombre, c.segundoNombre, c.apellidoPaterno, c.apellidoMaterno, c.dni)
			from Contacto c
			where c.textoBusqueda like :patron escape '\\'
			""", countQuery = "select count(c) from Contacto c where c.textoBusqueda like :patron escape '\\'")
	Page<ContactoResumen> buscarPorTexto(@Param("patron") String patron, Pageable paginacion);

	/** Contactos cuyo DNI empieza por el patrón, que ya trae el % del final (RF-15). */
	@Query(value = """
			select new sistemagestioncontactosbackend.contacto.dto.ContactoResumen(
				c.id, c.primerNombre, c.segundoNombre, c.apellidoPaterno, c.apellidoMaterno, c.dni)
			from Contacto c
			where c.dni like :patron escape '\\'
			""", countQuery = "select count(c) from Contacto c where c.dni like :patron escape '\\'")
	Page<ContactoResumen> buscarPorPrefijoDeDni(@Param("patron") String patron, Pageable paginacion);

}
