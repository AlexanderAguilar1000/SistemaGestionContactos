package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import sistemagestioncontactosbackend.contacto.model.Contacto;
import sistemagestioncontactosbackend.contacto.model.TipoContacto;

/**
 * La entidad guarda y lee el tipo de contacto como texto (spec 002, T-01, RF-19).
 * Se deshace al terminar cada prueba. Todos los datos son ficticios.
 */
@SpringBootTest
@Transactional
class TipoDeContactoPersistenteTest {

	@Autowired
	private EntityManager entidades;

	@Autowired
	private JdbcTemplate jdbc;

	@ParameterizedTest
	@EnumSource(TipoContacto.class)
	void guardaYLeeCadaTipoComoTexto(TipoContacto tipo) {
		Contacto contacto = new Contacto("Persona", null, "Quispe", null, "01234567", tipo, "persona quispe");

		entidades.persist(contacto);
		entidades.flush();
		entidades.clear();

		assertThat(entidades.find(Contacto.class, contacto.getId()).getTipoContacto()).isEqualTo(tipo);
		assertThat(jdbc.queryForObject("select tipo_contacto from contacto where id = ?", String.class,
				contacto.getId())).isEqualTo(tipo.name());
	}

	@Test
	void elEnumTieneSoloLosTresTiposDeLaSpec() {
		assertThat(TipoContacto.values()).containsExactly(TipoContacto.CLIENTE, TipoContacto.PROVEEDOR,
				TipoContacto.AMBOS);
	}

}
