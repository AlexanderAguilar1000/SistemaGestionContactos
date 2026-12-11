package sistemagestioncontactosbackend.contacto.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import sistemagestioncontactosbackend.comun.RecursoNoEncontradoException;
import sistemagestioncontactosbackend.comun.ReglaNegocioException;
import sistemagestioncontactosbackend.comun.ReglaNegocioException.ErrorDeCampo;
import sistemagestioncontactosbackend.contacto.dto.ContactoDetalle;
import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.model.Contacto;
import sistemagestioncontactosbackend.contacto.model.CorreoContacto;
import sistemagestioncontactosbackend.contacto.model.Telefono;
import sistemagestioncontactosbackend.contacto.repository.ContactoRepository;

/** Reglas de negocio de los contactos (RF-09 a RF-13 y RF-16). */
@Service
public class ContactoService {

	private static final int MAXIMO_TELEFONOS = 5;

	private static final int MAXIMO_CORREOS = 5;

	private static final Pattern DNI = Pattern.compile("[0-9]{8}");

	private static final String MENSAJE_DNI_REPETIDO = "Ya existe un contacto con ese DNI";

	/** Nombre de la restricción UNIQUE del DNI en schema.sql. */
	private static final String RESTRICCION_DNI = "uq_contacto_dni";

	private final ContactoRepository repositorio;

	private final NormalizadorTexto normalizadorTexto;

	private final NormalizadorTelefono normalizadorTelefono;

	private final NormalizadorCorreo normalizadorCorreo;

	public ContactoService(ContactoRepository repositorio, NormalizadorTexto normalizadorTexto,
			NormalizadorTelefono normalizadorTelefono, NormalizadorCorreo normalizadorCorreo) {
		this.repositorio = repositorio;
		this.normalizadorTexto = normalizadorTexto;
		this.normalizadorTelefono = normalizadorTelefono;
		this.normalizadorCorreo = normalizadorCorreo;
	}

	/**
	 * Valida y guarda un contacto nuevo con sus teléfonos y correos.
	 *
	 * @return el id del contacto guardado
	 * @throws ReglaNegocioException con todos los errores encontrados; en ese caso no se guarda nada
	 */
	@Transactional
	public Long crear(ContactoForm formulario) {
		List<ErrorDeCampo> errores = new ArrayList<>();

		validarNombre("primerNombre", formulario.getPrimerNombre(), true, errores);
		validarNombre("segundoNombre", formulario.getSegundoNombre(), false, errores);
		validarNombre("apellidoPaterno", formulario.getApellidoPaterno(), true, errores);
		validarNombre("apellidoMaterno", formulario.getApellidoMaterno(), false, errores);
		validarDni(formulario.getDni(), errores);

//valida la lista con la cantidad de telefonos y correos que envia el usuario 
		Set<String> telefonos = validarLista(
				formulario.getTelefonos().stream().map(TelefonoForm::getNumero).toList(),
				normalizadorTelefono::normalizar, MAXIMO_TELEFONOS,
				new MensajesDeLista("telefonos", "numero", "Ingresa al menos un teléfono", "Máximo 5 teléfonos",
						"Teléfono no válido", "Este teléfono está repetido"),
				errores);
		Set<String> correos = validarLista(
				formulario.getCorreos().stream().map(CorreoForm::getCorreo).toList(),
				normalizadorCorreo::normalizar, MAXIMO_CORREOS,
				new MensajesDeLista("correos", "correo", "Ingresa al menos un correo", "Máximo 5 correos",
						"Correo no válido", "Este correo está repetido"),
				errores);

		if (!errores.isEmpty()) {// esto devuelve si los errores no hay , pero con ! adelante sice sis hay errores mostrar que no cumple las reglas de negocio
			throw new ReglaNegocioException(errores);
		}

		String primerNombre = normalizadorTexto.limpiar(formulario.getPrimerNombre());
		String segundoNombre = opcional(formulario.getSegundoNombre());
		String apellidoPaterno = normalizadorTexto.limpiar(formulario.getApellidoPaterno());
		String apellidoMaterno = opcional(formulario.getApellidoMaterno());

		Contacto contacto = new Contacto(primerNombre, segundoNombre, apellidoPaterno, apellidoMaterno,
				formulario.getDni(), normalizadorTexto.textoDeBusqueda(primerNombre, segundoNombre,
						apellidoPaterno, apellidoMaterno));
		telefonos.forEach(contacto::agregarTelefono);
		correos.forEach(contacto::agregarCorreo);

		try {
			Long id = repositorio.save(contacto).getId();//guarda en la base de datos
			repositorio.flush();// fuerza ya los INSERT, para que una violación de UNIQUE salte aquí y no al confirmar
			return id;
		}//Spring la lanza cuando la base de datos rechaza un guardado porque , rompe una restricción de integridad 
		catch (DataIntegrityViolationException error) {
			// Otra persona registró el mismo DNI entre la comprobación y el guardado (RF-11).
			// No se registra ni se propaga el error original: su mensaje incluye el DNI (RNF-02).
			if (violaElDniUnico(error)) {
				throw new ReglaNegocioException(List.of(new ErrorDeCampo("dni", MENSAJE_DNI_REPETIDO)));
			}
			throw error;
		}
	}

	/** Indica si la base rechazó el guardado por la restricción UNIQUE del DNI. */
	//devuelve true cuando la causa del error contiene restricción del dni y cuando la causa 
    //devuelve false cuando no hay error al registrar el dni
	private boolean violaElDniUnico(DataIntegrityViolationException error) {
		for (Throwable causa = error; causa != null; causa = causa.getCause()) {
			if (causa instanceof ConstraintViolationException violacion //si la causa pertenece a la clase ConstraintViolationException  y el nombre de la restricción es igual a la constante RESTRICCION_DNI
					&& RESTRICCION_DNI.equalsIgnoreCase(violacion.getConstraintName())) {
				return true;
			}
			if (causa.getMessage() != null && causa.getMessage().contains(RESTRICCION_DNI)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Busca un contacto para mostrarlo (RF-16).
	 *
	 * @throws RecursoNoEncontradoException si no existe
	 */
	@Transactional(readOnly = true)
	public ContactoDetalle detalle(Long id) {
		Contacto contacto = repositorio.findById(id)
				.orElseThrow(() -> new RecursoNoEncontradoException("Contacto no encontrado"));
		return new ContactoDetalle(contacto.getPrimerNombre(), contacto.getSegundoNombre(),
				contacto.getApellidoPaterno(), contacto.getApellidoMaterno(), contacto.getDni(),
				contacto.getTelefonos().stream()
						.map(Telefono::getNumero)
						.map(normalizadorTelefono::formatear)
						.toList(),
				contacto.getCorreos().stream().map(CorreoContacto::getCorreo).toList());
	}

	private void validarNombre(String campo, String texto, boolean obligatorio, List<ErrorDeCampo> errores) {
		normalizadorTexto.validarNombre(texto, obligatorio)
				.ifPresent(mensaje -> errores.add(new ErrorDeCampo(campo, mensaje)));
	}

	/** El DNI no se limpia: con espacios también se rechaza (RF-11). */
	private void validarDni(String dni, List<ErrorDeCampo> errores) {
		if (dni == null || !DNI.matcher(dni).matches()) {
			errores.add(new ErrorDeCampo("dni", "El DNI debe tener 8 dígitos"));
		}
		else if (repositorio.existsByDni(dni)) {
			errores.add(new ErrorDeCampo("dni", MENSAJE_DNI_REPETIDO));
		}
	}

	/** Nombres de campo y mensajes de una lista del formulario (teléfonos o correos). */
	private record MensajesDeLista(String lista, String campo, String vacia, String demasiados, String noValido,
			String repetido) {
	}

	/**
	 * Aplica a los teléfonos o a los correos las reglas comunes: las filas vacías se ignoran, debe haber
	 * entre 1 y el máximo, y cada valor debe ser válido y no repetirse una vez normalizado.
	 *
	 * @return los valores normalizados, en el orden en que se escribieron
	 */
	private Set<String> validarLista(List<String> filas, Function<String, Optional<String>> normalizar, int maximo,
			MensajesDeLista mensajes, List<ErrorDeCampo> errores) {
		Set<String> valores = new LinkedHashSet<>();
		int escritas = 0;
		// El índice es el de la fila del formulario, para mostrar el error junto a ella
		for (int fila = 0; fila < filas.size(); fila++) {
			String texto = filas.get(fila);
			if (normalizadorTexto.limpiar(texto).isEmpty()) {
				continue;
			}
			escritas++;
			String campo = mensajes.lista() + "[" + fila + "]." + mensajes.campo();
			Optional<String> valor = normalizar.apply(texto);
			if (valor.isEmpty()) {
				errores.add(new ErrorDeCampo(campo, mensajes.noValido()));
			}
			else if (!valores.add(valor.get())) {
				errores.add(new ErrorDeCampo(campo, mensajes.repetido()));
			}
		}
		if (escritas == 0) {
			errores.add(new ErrorDeCampo(mensajes.lista(), mensajes.vacia()));
		}
		else if (escritas > maximo) {
			errores.add(new ErrorDeCampo(mensajes.lista(), mensajes.demasiados()));
		}
		return valores;
	}

	/** Un campo opcional sin contenido se guarda como null. */
	private String opcional(String texto) {
		String limpio = normalizadorTexto.limpiar(texto);
		return limpio.isEmpty() ? null : limpio;
	}

}
