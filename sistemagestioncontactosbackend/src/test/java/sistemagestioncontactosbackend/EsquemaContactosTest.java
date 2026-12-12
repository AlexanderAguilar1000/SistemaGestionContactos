package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tablas de contactos, teléfonos, correos y fotos (T-04, RF-09 a RF-14 y RF-18).
 * Cada prueba ejecuta schema.sql en un esquema nuevo, dentro de una transacción
 * que se deshace al terminar: no quedan tablas ni datos.
 */
@SpringBootTest
@Transactional
class EsquemaContactosTest {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private DataSource dataSource;

	@BeforeEach
	void crearUnEsquemaNuevo() {
		String esquema = "prueba_" + UUID.randomUUID().toString().replace("-", "");
		jdbc.execute("create schema " + esquema);
		jdbc.execute("set local search_path to " + esquema);
		ejecutarElEsquema();
	}

	private void ejecutarElEsquema() {
		Connection conexionDeLaPrueba = DataSourceUtils.getConnection(dataSource);
		ScriptUtils.executeSqlScript(conexionDeLaPrueba, new ClassPathResource("schema.sql"));
	}

	// Contacto (RF-09, RF-10, RF-11)

	@Test
	void aceptaUnContactoSinSegundoNombreNiApellidoMaternoConDniQueEmpiezaEnCero() {
		Long id = insertarContacto("01234567");

		assertThat(jdbc.queryForObject("select version from contacto where id = ?", Long.class, id)).isZero();
	}

	@Test
	void rechazaUnDniRepetido() {
		insertarContacto("01234567");

		assertRechazo(() -> insertarContacto("01234567"), "uq_contacto_dni");
	}

	@ParameterizedTest
	@ValueSource(strings = { "1234567", "1234567A", "1234 678" })
	void rechazaUnDniQueNoSeaDeOchoDigitos(String dni) {
		assertRechazo(() -> insertarContacto(dni), "ck_contacto_dni");
	}

	// Tipo de contacto (spec 002, T-01, RF-19, RNF-03)

	@ParameterizedTest
	@ValueSource(strings = { "CLIENTE", "PROVEEDOR", "AMBOS" })
	void aceptaCadaTipoDeContacto(String tipo) {
		Long id = insertarContactoConTipo("01234567", "Quispe", tipo);

		assertThat(jdbc.queryForObject("select tipo_contacto from contacto where id = ?", String.class, id))
				.isEqualTo(tipo);
	}

	@ParameterizedTest
	@ValueSource(strings = { "VIP", "", "cliente", "Ambos" })
	void rechazaUnTipoDeContactoInventadoOVacio(String tipo) {
		assertRechazo(() -> insertarContactoConTipo("01234567", "Quispe", tipo), "ck_contacto_tipo");
	}

	@Test
	void rechazaUnTipoDeContactoNulo() {
		assertRechazo(() -> insertarContactoConTipo("01234567", "Quispe", null), "tipo_contacto");
	}

	@Test
	void rechazaUnContactoInsertadoSinTipo() {
		assertRechazo(() -> jdbc.update("""
				insert into contacto (primer_nombre, apellido_paterno, dni, texto_busqueda, creado_en, actualizado_en)
				values ('Persona', 'Quispe', '01234567', 'persona ficticia', now(), now())
				"""), "tipo_contacto");
	}

	@Test
	void losContactosAnterioresALaSpec002QuedanComoClienteSinPerderDatos() {
		// Se reproduce una base creada antes de la spec 002: sin la columna y con contactos
		jdbc.execute("alter table contacto drop column tipo_contacto");
		jdbc.update("""
				insert into contacto (primer_nombre, apellido_paterno, dni, texto_busqueda, creado_en, actualizado_en)
				values ('Persona', 'Quispe', '01234567', 'persona quispe', now(), now()),
				       ('Otra', 'Ñahui', '76543210', 'otra nahui', now(), now())
				""");

		ejecutarElEsquema();

		assertThat(jdbc.queryForList("select tipo_contacto from contacto", String.class))
				.containsExactly("CLIENTE", "CLIENTE");
		assertThat(jdbc.queryForList("select dni from contacto order by dni", String.class))
				.containsExactly("01234567", "76543210");
	}

	@Test
	void despuesDeMigrarLaBaseYaNoInventaUnTipoParaUnContactoNuevo() {
		jdbc.execute("alter table contacto drop column tipo_contacto");
		ejecutarElEsquema();

		// Una prueba por rechazo: tras el primer error PostgreSQL aborta la transacción
		assertRechazo(() -> jdbc.update("""
				insert into contacto (primer_nombre, apellido_paterno, dni, texto_busqueda, creado_en, actualizado_en)
				values ('Nueva', 'Rojas', '11111111', 'nueva rojas', now(), now())
				"""), "tipo_contacto");
	}

	@Test
	void despuesDeMigrarLaBaseSigueRechazandoUnTipoInventado() {
		jdbc.execute("alter table contacto drop column tipo_contacto");
		ejecutarElEsquema();

		assertRechazo(() -> insertarContactoConTipo("22222222", "Rojas", "VIP"), "ck_contacto_tipo");
	}

	@Test
	void ejecutarElEsquemaDosVecesNoFallaNiCambiaElTipoDeLosContactos() {
		insertarContactoConTipo("01234567", "Quispe", "PROVEEDOR");

		ejecutarElEsquema();

		assertThat(jdbc.queryForObject("select tipo_contacto from contacto", String.class)).isEqualTo("PROVEEDOR");
	}

	// Teléfonos (RF-12)

	@ParameterizedTest
	@ValueSource(strings = { "987654321", "014567890", "044123456" })
	void aceptaCadaFormatoDeTelefono(String numero) {
		insertarTelefono(insertarContacto("01234567"), numero);

		assertThat(contar("telefono")).isEqualTo(1);
	}

	@ParameterizedTest
	@ValueSource(strings = { "812345678", "4567890", "98765432" })
	void rechazaUnTelefonoNoValido(String numero) {
		Long contacto = insertarContacto("01234567");

		assertRechazo(() -> insertarTelefono(contacto, numero), "ck_telefono_numero");
	}

	@Test
	void aceptaElMismoTelefonoEnDosContactos() {
		insertarTelefono(insertarContacto("01234567"), "987654321");
		insertarTelefono(insertarContacto("76543210"), "987654321");

		assertThat(contar("telefono")).isEqualTo(2);
	}

	@Test
	void rechazaElMismoTelefonoDosVecesEnUnContacto() {
		Long contacto = insertarContacto("01234567");
		insertarTelefono(contacto, "987654321");

		assertRechazo(() -> insertarTelefono(contacto, "987654321"), "uq_telefono_contacto_numero");
	}

	// Correos (RF-13)

	@Test
	void aceptaElMismoCorreoEnDosContactos() {
		insertarCorreo(insertarContacto("01234567"), "ana@ejemplo.pe");
		insertarCorreo(insertarContacto("76543210"), "ana@ejemplo.pe");

		assertThat(contar("correo_contacto")).isEqualTo(2);
	}

	@Test
	void rechazaUnCorreoConMayusculas() {
		Long contacto = insertarContacto("01234567");

		assertRechazo(() -> insertarCorreo(contacto, "Ana@ejemplo.pe"), "ck_correo_contacto_minusculas");
	}

	@Test
	void rechazaElMismoCorreoDosVecesEnUnContacto() {
		Long contacto = insertarContacto("01234567");
		insertarCorreo(contacto, "ana@ejemplo.pe");

		assertRechazo(() -> insertarCorreo(contacto, "ana@ejemplo.pe"), "uq_correo_contacto");
	}

	// Fotos (RF-14)

	@ParameterizedTest
	@ValueSource(strings = { "image/jpeg", "image/png" })
	void aceptaFotosJpegYPng(String tipo) {
		insertarFoto(insertarContacto("01234567"), tipo, 1);

		assertThat(contar("foto_contacto")).isEqualTo(1);
	}

	@Test
	void rechazaUnaFotoGif() {
		Long contacto = insertarContacto("01234567");

		assertRechazo(() -> insertarFoto(contacto, "image/gif", 1), "ck_foto_contacto_tipo");
	}

	@Test
	void aceptaUnaFotoDeDosMegasExactos() {
		insertarFoto(insertarContacto("01234567"), "image/png", 2_097_152);

		assertThat(contar("foto_contacto")).isEqualTo(1);
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 2_097_153 })
	void rechazaUnaFotoVaciaODeMasDeDosMegas(int tamano) {
		Long contacto = insertarContacto("01234567");

		assertRechazo(() -> insertarFoto(contacto, "image/png", tamano), "ck_foto_contacto_tamano");
	}

	@Test
	void rechazaUnaSegundaFotoDelMismoContacto() {
		Long contacto = insertarContacto("01234567");
		insertarFoto(contacto, "image/png", 1);

		assertRechazo(() -> insertarFoto(contacto, "image/jpeg", 1), "pk_foto_contacto");
	}

	// Borrado (RF-18)

	@Test
	void borrarUnContactoBorraSusTelefonosCorreosYFotoYLiberaElDni() {
		Long borrado = insertarContacto("01234567");
		Long otro = insertarContacto("76543210");
		for (Long contacto : new Long[] { borrado, otro }) {
			insertarTelefono(contacto, "987654321");
			insertarCorreo(contacto, "ana@ejemplo.pe");
			insertarFoto(contacto, "image/png", 1);
		}

		jdbc.update("delete from contacto where id = ?", borrado);

		assertThat(contar("telefono")).isEqualTo(1);
		assertThat(contar("correo_contacto")).isEqualTo(1);
		assertThat(contar("foto_contacto")).isEqualTo(1);
		insertarContacto("01234567");
		assertThat(contar("contacto")).isEqualTo(2);
	}

	// Ordenación y búsqueda (RF-15, base de T-26 y T-27)

	@Test
	void ordenaLosApellidosEnEspanolConLaEnieDespuesDeLaEne() {
		insertarContacto("00000001", "Ortiz");
		insertarContacto("00000002", "Ñahui");
		insertarContacto("00000003", "Nuñez");

		assertThat(jdbc.queryForList("select apellido_paterno from contacto order by apellido_paterno", String.class))
				.containsExactly("Nuñez", "Ñahui", "Ortiz");
	}

	@Test
	void lasColumnasDeNombresUsanLaOrdenacionEnEspanol() {
		assertThat(jdbc.queryForList("""
				select column_name from information_schema.columns
				where table_schema = current_schema() and table_name = 'contacto' and collation_name = 'es-x-icu'
				""", String.class))
				.containsExactlyInAnyOrder("primer_nombre", "segundo_nombre", "apellido_paterno", "apellido_materno");
	}

	@Test
	void creaElIndiceParaBuscarElDniPorSuInicio() {
		assertThat(jdbc.queryForObject("""
				select indexdef from pg_indexes
				where schemaname = current_schema() and indexname = 'ix_contacto_dni_prefijo'
				""", String.class))
				.contains("dni varchar_pattern_ops");
	}

	private void assertRechazo(Runnable insercion, String restriccion) {
		assertThatThrownBy(insercion::run)
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining(restriccion);
	}

	private Long insertarContacto(String dni) {
		return insertarContacto(dni, "Quispe");
	}

	private Long insertarContacto(String dni, String apellidoPaterno) {
		return insertarContactoConTipo(dni, apellidoPaterno, "CLIENTE");
	}

	private Long insertarContactoConTipo(String dni, String apellidoPaterno, String tipo) {
		return jdbc.queryForObject("""
				insert into contacto (primer_nombre, apellido_paterno, dni, tipo_contacto, texto_busqueda, creado_en, actualizado_en)
				values ('Persona', ?, ?, ?, 'persona ficticia', now(), now())
				returning id
				""", Long.class, apellidoPaterno, dni, tipo);
	}

	private void insertarTelefono(Long contacto, String numero) {
		jdbc.update("insert into telefono (contacto_id, numero) values (?, ?)", contacto, numero);
	}

	private void insertarCorreo(Long contacto, String correo) {
		jdbc.update("insert into correo_contacto (contacto_id, correo) values (?, ?)", contacto, correo);
	}

	private void insertarFoto(Long contacto, String tipo, int tamano) {
		jdbc.update("""
				insert into foto_contacto (contacto_id, tipo, datos, tamano_bytes, actualizado_en)
				values (?, ?, ?, ?, now())
				""", contacto, tipo, new byte[] { 1 }, tamano);
	}

	private int contar(String tabla) {
		return jdbc.queryForObject("select count(*) from " + tabla, Integer.class);
	}

}
