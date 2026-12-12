package sistemagestioncontactosbackend.contacto.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import sistemagestioncontactosbackend.comun.RecursoNoEncontradoException;
import sistemagestioncontactosbackend.comun.ReglaNegocioException;
import sistemagestioncontactosbackend.comun.ReglaNegocioException.ErrorDeCampo;
import sistemagestioncontactosbackend.contacto.dto.ContactoDetalle;
import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.ContactoResumen;
import sistemagestioncontactosbackend.contacto.dto.PaginaDeContactos;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.model.Contacto;
import sistemagestioncontactosbackend.contacto.model.CorreoContacto;
import sistemagestioncontactosbackend.contacto.model.Telefono;
import sistemagestioncontactosbackend.contacto.model.TipoContacto;
import sistemagestioncontactosbackend.contacto.repository.ContactoRepository;
import sistemagestioncontactosbackend.foto.model.FotoContacto;
import sistemagestioncontactosbackend.foto.repository.FotoContactoRepository;
import sistemagestioncontactosbackend.foto.service.FotoService;
import sistemagestioncontactosbackend.foto.service.TipoImagen;

/** Reglas de negocio de los contactos (RF-09 a RF-13 y RF-15 a RF-18). */
@Service
public class ContactoService {

	private static final int MAXIMO_TELEFONOS = 5;

	private static final int MAXIMO_CORREOS = 5;

	private static final Pattern DNI = Pattern.compile("[0-9]{8}");

	private static final int TAMANO_DE_PAGINA = 10;

	/** Largo máximo del término de búsqueda. */
	private static final int MAXIMO_TERMINO = 50;

	private static final Pattern SOLO_DIGITOS = Pattern.compile("[0-9]+");

	private static final Sort ORDEN_DE_LA_LISTA = Sort.by(
			Sort.Order.asc("apellidoPaterno"),
			Sort.Order.asc("apellidoMaterno").nullsFirst(),
			Sort.Order.asc("primerNombre"),
			Sort.Order.asc("creadoEn"),
			Sort.Order.asc("id"));

	private static final String MENSAJE_DNI_REPETIDO = "Ya existe un contacto con ese DNI";

	/** Nombre de la restricción UNIQUE del DNI en schema.sql. */
	private static final String RESTRICCION_DNI = "uq_contacto_dni";

	private static final String MENSAJE_TIPO = "Elige el tipo de contacto";

	private final ContactoRepository repositorio;

	private final NormalizadorTexto normalizadorTexto;

	private final NormalizadorTelefono normalizadorTelefono;

	private final NormalizadorCorreo normalizadorCorreo;

	private final FotoService fotoService;

	private final FotoContactoRepository fotos;

	public ContactoService(ContactoRepository repositorio, NormalizadorTexto normalizadorTexto,
			NormalizadorTelefono normalizadorTelefono, NormalizadorCorreo normalizadorCorreo,
			FotoService fotoService, FotoContactoRepository fotos) {
		this.repositorio = repositorio;
		this.normalizadorTexto = normalizadorTexto;
		this.normalizadorTelefono = normalizadorTelefono;
		this.normalizadorCorreo = normalizadorCorreo;
		this.fotoService = fotoService;
		this.fotos = fotos;
	}

	/**
	 * Valida y guarda un contacto nuevo con sus teléfonos, correos y, si la trae, su foto (RF-14). El
	 * contacto y la foto se guardan en la misma transacción: si algo falla, no queda ninguno de los dos.
	 *
	 * @return el id del contacto guardado
	 * @throws ReglaNegocioException con todos los errores encontrados; en ese caso no se guarda nada
	 */
	@Transactional
	public Long crear(ContactoForm formulario) {
		DatosValidados datos = validar(formulario, null, true);

		Contacto contacto = new Contacto(datos.primerNombre(), datos.segundoNombre(), datos.apellidoPaterno(),
				datos.apellidoMaterno(), formulario.getDni(), datos.tipo(), datos.textoBusqueda());
		datos.telefonos().forEach(contacto::agregarTelefono);
		datos.correos().forEach(contacto::agregarCorreo);

		try {
			Contacto guardado = repositorio.save(contacto);//guarda en la base de datos
			repositorio.flush();// fuerza ya los INSERT, para que una violación de UNIQUE salte aquí y no al confirmar
			if (datos.tipoFoto() != null) {
				// Solo se llega aquí si el contacto ya se guardó; el nombre original del archivo no se usa
				fotos.save(new FotoContacto(guardado, datos.tipoFoto().getTipoMime(), datos.foto()));
				fotos.flush();
			}
			return guardado.getId();
		}//Spring la lanza cuando la base de datos rechaza un guardado porque , rompe una restricción de integridad
		catch (DataIntegrityViolationException error) {
			throw traducirErrorDeIntegridad(error);
		}
	}

	/**
	 * El formulario de edición de un contacto, con sus datos actuales (RF-17). Los teléfonos y correos
	 * se completan con filas vacías hasta el máximo, para poder añadir más.
	 *
	 * @throws RecursoNoEncontradoException si no existe
	 */
	@Transactional(readOnly = true)
	public ContactoForm paraEditar(Long id) {
		Contacto contacto = buscarExistente(id);
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre(contacto.getPrimerNombre());
		formulario.setSegundoNombre(contacto.getSegundoNombre());
		formulario.setApellidoPaterno(contacto.getApellidoPaterno());
		formulario.setApellidoMaterno(contacto.getApellidoMaterno());
		formulario.setDni(contacto.getDni());
		formulario.setTipo(contacto.getTipoContacto().name());// así sale marcado el tipo actual (RF-19)
		List<TelefonoForm> telefonos = new ArrayList<>(
				contacto.getTelefonos().stream().map(telefono -> new TelefonoForm(telefono.getNumero())).toList());
		while (telefonos.size() < MAXIMO_TELEFONOS) {
			telefonos.add(new TelefonoForm());
		}
		List<CorreoForm> correos = new ArrayList<>(
				contacto.getCorreos().stream().map(correo -> new CorreoForm(correo.getCorreo())).toList());
		while (correos.size() < MAXIMO_CORREOS) {
			correos.add(new CorreoForm());
		}
		formulario.setTelefonos(telefonos);
		formulario.setCorreos(correos);
		return formulario;
	}

	/**
	 * Valida y guarda los cambios de un contacto (RF-17), con las mismas reglas que al registrarlo
	 * (RF-09 a RF-13). Su propio DNI no cuenta como repetido; el de otro contacto sí (RF-11).
	 *
	 * @throws RecursoNoEncontradoException si el contacto no existe
	 * @throws ReglaNegocioException con todos los errores encontrados; en ese caso no se cambia nada
	 */
	@Transactional
	public void actualizar(Long id, ContactoForm formulario) {
		Contacto contacto = buscarExistente(id);
		// Se valida todo antes de tocar la entidad: si hay errores, no queda nada a medio cambiar
		DatosValidados datos = validar(formulario, id, false);// la foto al editar llega con T-36

		contacto.actualizarDatos(datos.primerNombre(), datos.segundoNombre(), datos.apellidoPaterno(),
				datos.apellidoMaterno(), formulario.getDni(), datos.tipo(), datos.textoBusqueda());
		contacto.reemplazarTelefonos(datos.telefonos());
		contacto.reemplazarCorreos(datos.correos());

		try {
			repositorio.flush();// para que una violación de UNIQUE salte aquí y no al confirmar
		}                        //flush obliga a actualizar los datos y guardar automaticame , ya que la clase contacto tiene relación con hibernate
		catch (DataIntegrityViolationException error) {
			throw traducirErrorDeIntegridad(error);
		}
	}

	/**
	 * Elimina un contacto con sus teléfonos y correos (RF-18). Su DNI queda libre para registrarse de nuevo.
	 * La base también borra en cascada (ON DELETE CASCADE), de modo que no quedan datos huérfanos.
	 *
	 * @throws RecursoNoEncontradoException si no existe
	 */
	@Transactional
	public void eliminar(Long id) {
		repositorio.delete(buscarExistente(id));
		repositorio.flush();// que el borrado se ejecute aquí y no al confirmar la transacción
	}

	private Contacto buscarExistente(Long id) {
		return repositorio.findById(id)
				.orElseThrow(() -> new RecursoNoEncontradoException("Contacto no encontrado"));
	}

	/** Datos de un formulario que ya pasaron todas las reglas, listos para guardar. */
	private record DatosValidados(String primerNombre, String segundoNombre, String apellidoPaterno,
			String apellidoMaterno, TipoContacto tipo, String textoBusqueda, Set<String> telefonos, Set<String> correos,
			byte[] foto, TipoImagen tipoFoto) {
	}

	/**
	 * Aplica las reglas comunes de registrar y editar un contacto (RF-09 a RF-13) y, al registrar, las de
	 * la foto (RF-14). Los errores de la foto se suman a los de los demás campos.
	 *
	 * @param idPropio el contacto que se edita, para no contar su DNI como repetido; null al registrar
	 * @param conFoto si se revisa la foto del formulario
	 * @throws ReglaNegocioException con todos los errores encontrados
	 */
	private DatosValidados validar(ContactoForm formulario, Long idPropio, boolean conFoto) {
		List<ErrorDeCampo> errores = new ArrayList<>();

		validarNombre("primerNombre", formulario.getPrimerNombre(), true, errores);
		validarNombre("segundoNombre", formulario.getSegundoNombre(), false, errores);
		validarNombre("apellidoPaterno", formulario.getApellidoPaterno(), true, errores);
		validarNombre("apellidoMaterno", formulario.getApellidoMaterno(), false, errores);
		validarDni(formulario.getDni(), idPropio, errores);
		TipoContacto tipo = validarTipo(formulario.getTipo(), errores);// al registrar y al editar (RF-19)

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

		byte[] foto = null;
		TipoImagen tipoFoto = null;
		if (conFoto && hayFoto(formulario.getFoto())) {
			try {
				foto = leer(formulario.getFoto());
				tipoFoto = fotoService.reconocerTipo(foto);
			}
			catch (ReglaNegocioException rechazo) {
				errores.addAll(rechazo.getErrores());
			}
		}

		if (!errores.isEmpty()) {// esto devuelve si los errores no hay , pero con ! adelante sice sis hay errores mostrar que no cumple las reglas de negocio
			throw new ReglaNegocioException(errores);
		}

		String primerNombre = normalizadorTexto.limpiar(formulario.getPrimerNombre());
		String segundoNombre = opcional(formulario.getSegundoNombre());
		String apellidoPaterno = normalizadorTexto.limpiar(formulario.getApellidoPaterno());
		String apellidoMaterno = opcional(formulario.getApellidoMaterno());
		return new DatosValidados(primerNombre, segundoNombre, apellidoPaterno, apellidoMaterno, tipo,
				normalizadorTexto.textoDeBusqueda(primerNombre, segundoNombre, apellidoPaterno, apellidoMaterno),
				telefonos, correos, foto, tipoFoto);
	}

	/** El tipo debe ser exactamente uno de los tres nombres (RF-19, RNF-03); si no, se añade el error. */
	private TipoContacto validarTipo(String texto, List<ErrorDeCampo> errores) {
		Optional<TipoContacto> tipo = TipoContacto.desde(texto);
		if (tipo.isEmpty()) {
			errores.add(new ErrorDeCampo("tipo", MENSAJE_TIPO));
		}
		return tipo.orElse(null);
	}

	/**
	 * Un navegador sin archivo elegido envía igualmente la parte "foto", vacía y sin nombre: eso es "sin
	 * foto". Un archivo vacío con nombre sí es una foto, y se rechaza como "Archivo vacío" (RF-14). El nombre
	 * solo sirve para esta distinción: no se guarda.
	 */
	private boolean hayFoto(MultipartFile foto) {
		if (foto == null) {
			return false;
		}
		String nombre = foto.getOriginalFilename();
		return !foto.isEmpty() || (nombre != null && !nombre.isBlank());
	}

	private byte[] leer(MultipartFile foto) {
		try {
			return foto.getBytes();
		}
		catch (IOException error) {
			// El mensaje de un error de lectura no incluye datos del contacto
			throw new UncheckedIOException("No se pudo leer la foto subida", error);
		}
	}

	/**
	 * Si el guardado falló por el DNI único, es que otra persona registró el mismo DNI entre la comprobación
	 * y el guardado (RF-11): se devuelve la regla de negocio. No se registra ni se propaga el error
	 * original, porque su mensaje incluye el DNI (RNF-02). Cualquier otro error se devuelve tal cual.
	 */
	private RuntimeException traducirErrorDeIntegridad(DataIntegrityViolationException error) {
		if (violaElDniUnico(error)) {
			return new ReglaNegocioException(List.of(new ErrorDeCampo("dni", MENSAJE_DNI_REPETIDO)));
		}
		return error;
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
	 * Una página de la lista de contactos, de 10 en 10 (RF-15). El orden es apellido paterno, apellido
	 * materno (los que no tienen, primero), primer nombre, fecha de alta e id, con la ordenación en
	 * español de la base, que pone la ñ después de la n.
	 *
	 * @param pagina número de página pedido, desde 0, tal como llegó en la dirección. Si no es un número
	 *        válido se muestra la primera; si es mayor que la última, la última.
	 */
	@Transactional(readOnly = true)
	public PaginaDeContactos listar(String pagina) {
		return buscar(null, pagina);
	}

	/**
	 * Una página de contactos que coinciden con lo que se escribió en el buscador (RF-15), con el mismo
	 * orden y paginación que la lista. El término se limpia, se recorta a 50 caracteres y se compara sin
	 * mayúsculas ni tildes:
	 * <ul>
	 * <li>si solo tiene dígitos, se buscan los DNI que empiezan por él;</li>
	 * <li>si no, los contactos cuyos nombres y apellidos lo contienen.</li>
	 * </ul>
	 * Los comodines de LIKE (<code>%</code>, <code>_</code> y <code>\</code>) se buscan como caracteres
	 * normales. Un término vacío da la lista completa.
	 */
	@Transactional(readOnly = true)
	public PaginaDeContactos buscar(String termino, String pagina) {
		return buscar(termino, pagina, null);
	}

	/**
	 * Igual que {@link #buscar(String, String)}, y además filtrado por tipo (RF-20). El filtro llega como
	 * texto: Cliente muestra también a los Ambos, y Proveedor también. Un texto vacío o que no es un filtro
	 * equivale a Todos.
	 */
	@Transactional(readOnly = true)
	public PaginaDeContactos buscar(String termino, String pagina, String tipo) {
		FiltroTipo filtro = FiltroTipo.desde(tipo);
		List<TipoContacto> tipos = filtro.tiposIncluidos();
		String limpio = recortar(normalizadorTexto.limpiar(termino));//quita espacios en blanco y que sea menor de la cantidad máxima de caracteres
		String normalizado = normalizadorTexto.textoDeBusqueda(limpio);//arreglar el texto para que se pueda encontrar en la busqueda
		BiFunction<String, Pageable, Page<ContactoResumen>> consulta;
		String patron;
		if (normalizado.isEmpty()) {//si el buscador esta vacio
			consulta = (sinUso, paginacion) -> repositorio.listar(tipos, paginacion);//a la izquierda los parametros , derecha la función
			patron = "";                                                      //paginación numero de pagina por pagiaa hay 10 elementos
		}
		else if (SOLO_DIGITOS.matcher(normalizado).matches()) {//si busca por dni
			consulta = (texto, paginacion) -> repositorio.buscarPorPrefijoDeDni(texto, tipos, paginacion);
			patron = normalizado + "%";
		}
		else {
			consulta = (texto, paginacion) -> repositorio.buscarPorTexto(texto, tipos, paginacion);//si hay letras busco por texto
			patron = "%" + escaparComodines(normalizado) + "%";
		}

		int pedida = numeroDePagina(pagina);
		Page<ContactoResumen> resultado = consulta.apply(patron, //devuelve lo que devuelve los elementos que esta en una pagina 
				PageRequest.of(pedida, TAMANO_DE_PAGINA, ORDEN_DE_LA_LISTA));
		if (pedida > 0 && pedida >= resultado.getTotalPages()) {
			int ultima = Math.max(resultado.getTotalPages() - 1, 0);
			resultado = consulta.apply(patron, PageRequest.of(ultima, TAMANO_DE_PAGINA, ORDEN_DE_LA_LISTA));
		}
		return new PaginaDeContactos(resultado.getContent(), resultado.getNumber(), resultado.getTotalPages(),
				resultado.getTotalElements(), limpio, filtro);
	}

	/** Se queda con los primeros 50 caracteres (por puntos de código, para no partir un carácter). */
	//si el texto es menor que el maximo de terminos devuelve el texto 
	//sino lo es extrae los 50 caracteres quita los espacios en blanco y eso utiliza 
	private String recortar(String texto) {
		if (texto.codePointCount(0, texto.length()) <= MAXIMO_TERMINO) {
			return texto;
		}
		return texto.substring(0, texto.offsetByCodePoints(0, MAXIMO_TERMINO)).strip();//strip elimina espacios en blanc 
	}

	/** Antepone \ a los caracteres que LIKE trata como comodín, para buscarlos tal cual. */
	private String escaparComodines(String texto) {
		return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

	/** Un texto que no es un número entero, o es negativo, equivale a la primera página. */
	private int numeroDePagina(String texto) {
		try {
			return Math.max(Integer.parseInt(texto.trim()), 0);
		}
		catch (NumberFormatException | NullPointerException noEsNumero) {
			return 0;
		}
	}

	/**
	 * Busca un contacto para mostrarlo (RF-16).
	 *
	 * @throws RecursoNoEncontradoException si no existe
	 */
	@Transactional(readOnly = true)
	public ContactoDetalle detalle(Long id) {
		Contacto contacto = buscarExistente(id);
		return new ContactoDetalle(contacto.getPrimerNombre(), contacto.getSegundoNombre(),
				contacto.getApellidoPaterno(), contacto.getApellidoMaterno(), contacto.getDni(),
				contacto.getTipoContacto(),
				contacto.getTelefonos().stream()
						.map(Telefono::getNumero)
						.map(normalizadorTelefono::formatear)
						.toList(),
				contacto.getCorreos().stream().map(CorreoContacto::getCorreo).toList(),
				fotos.existsById(id));// solo si existe: los bytes se piden aparte, en /contactos/{id}/foto
	}

	private void validarNombre(String campo, String texto, boolean obligatorio, List<ErrorDeCampo> errores) {
		normalizadorTexto.validarNombre(texto, obligatorio)
				.ifPresent(mensaje -> errores.add(new ErrorDeCampo(campo, mensaje)));
	}

	/** El DNI no se limpia: con espacios también se rechaza (RF-11). */
	private void validarDni(String dni, Long idPropio, List<ErrorDeCampo> errores) {
		if (dni == null || !DNI.matcher(dni).matches()) {
			errores.add(new ErrorDeCampo("dni", "El DNI debe tener 8 dígitos"));
		}
		else if (idPropio == null ? repositorio.existsByDni(dni) : repositorio.existsByDniAndIdNot(dni, idPropio)) {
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
