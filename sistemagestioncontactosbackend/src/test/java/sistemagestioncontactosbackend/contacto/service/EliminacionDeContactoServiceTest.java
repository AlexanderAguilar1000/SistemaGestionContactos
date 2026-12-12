package sistemagestioncontactosbackend.contacto.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import sistemagestioncontactosbackend.comun.RecursoNoEncontradoException;
import sistemagestioncontactosbackend.contacto.model.Contacto;
import sistemagestioncontactosbackend.contacto.model.TipoContacto;
import sistemagestioncontactosbackend.contacto.repository.ContactoRepository;

/** Regla de negocio al eliminar un contacto (T-30, RF-18). Todos los datos son ficticios. */
class EliminacionDeContactoServiceTest {

	private final ContactoRepository repositorio = mock(ContactoRepository.class);

	private final ContactoService servicio = new ContactoService(repositorio, new NormalizadorTexto(),
			new NormalizadorTelefono(), new NormalizadorCorreo(),
			new sistemagestioncontactosbackend.foto.service.FotoService(),
			mock(sistemagestioncontactosbackend.foto.repository.FotoContactoRepository.class));

	@Test
	void eliminaElContactoQueExiste() {
		Contacto existente = new Contacto("María", null, "Quispe", null, "01234567", TipoContacto.CLIENTE,
				"maria quispe");
		when(repositorio.findById(7L)).thenReturn(Optional.of(existente));

		servicio.eliminar(7L);

		verify(repositorio).delete(existente);
		verify(repositorio).flush();
	}

	@Test
	void eliminarUnContactoQueNoExisteDaNoEncontradoYNoBorraNada() {
		when(repositorio.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> servicio.eliminar(99L)).isInstanceOf(RecursoNoEncontradoException.class)
				.hasMessage("Contacto no encontrado");

		verify(repositorio, never()).delete(any());
	}

}
