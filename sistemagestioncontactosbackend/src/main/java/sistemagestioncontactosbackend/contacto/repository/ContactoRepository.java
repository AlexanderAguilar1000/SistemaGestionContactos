package sistemagestioncontactosbackend.contacto.repository;

import java.util.Collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sistemagestioncontactosbackend.contacto.dto.ContactoResumen;
import sistemagestioncontactosbackend.contacto.model.Contacto;
import sistemagestioncontactosbackend.contacto.model.TipoContacto;

public interface ContactoRepository extends JpaRepository<Contacto, Long> {

	boolean existsByDni(String dni);

	/** Si otro contacto distinto del indicado ya usa ese DNI (RF-11, al editar). */
	boolean existsByDniAndIdNot(String dni, Long id);

	/** Una página de la lista (RF-15). El orden llega en el Pageable. No carga teléfonos ni correos. */
	//cantidad de contactos
	@Query(value = """
			select new sistemagestioncontactosbackend.contacto.dto.ContactoResumen(
				c.id, c.primerNombre, c.segundoNombre, c.apellidoPaterno, c.apellidoMaterno, c.dni, c.tipoContacto,
					case when exists (select 1 from FotoContacto f where f.contacto.id = c.id)
						then true else false end)
			from Contacto c
			where c.tipoContacto in :tipos
			""", countQuery = "select count(c) from Contacto c where c.tipoContacto in :tipos")
	Page<ContactoResumen> listar(@Param("tipos") Collection<TipoContacto> tipos, Pageable paginacion);

	/**
	 * Contactos cuyo texto de búsqueda (en minúsculas y sin tildes) contiene el patrón (RF-15). El patrón
	 * ya trae los % de los extremos y los comodines del término escapados con \.
	 */
	//texto busqueda obtiene todos los datos del contacto y lo concadena entonces cuando busco identifica que elemento estoy buscando
	@Query(value = """
			select new sistemagestioncontactosbackend.contacto.dto.ContactoResumen(
				c.id, c.primerNombre, c.segundoNombre, c.apellidoPaterno, c.apellidoMaterno, c.dni, c.tipoContacto,
					case when exists (select 1 from FotoContacto f where f.contacto.id = c.id)
						then true else false end)
			from Contacto c
			where c.textoBusqueda like :patron escape '\\' and c.tipoContacto in :tipos
			""", countQuery = "select count(c) from Contacto c where c.textoBusqueda like :patron escape '\\' and c.tipoContacto in :tipos")
	Page<ContactoResumen> buscarPorTexto(@Param("patron") String patron, @Param("tipos") Collection<TipoContacto> tipos,
			Pageable paginacion);

	/** Contactos cuyo DNI empieza por el patrón, que ya trae el % del final (RF-15). */
	//BUSCVA POR DNI los caracteres 
	@Query(value = """
			select new sistemagestioncontactosbackend.contacto.dto.ContactoResumen(
				c.id, c.primerNombre, c.segundoNombre, c.apellidoPaterno, c.apellidoMaterno, c.dni, c.tipoContacto,
					case when exists (select 1 from FotoContacto f where f.contacto.id = c.id)
						then true else false end)
			from Contacto c
			where c.dni like :patron escape '\\' and c.tipoContacto in :tipos
			""", countQuery = "select count(c) from Contacto c where c.dni like :patron escape '\\' and c.tipoContacto in :tipos")
	Page<ContactoResumen> buscarPorPrefijoDeDni(@Param("patron") String patron,
			@Param("tipos") Collection<TipoContacto> tipos, Pageable paginacion);

}
