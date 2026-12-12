package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import sistemagestioncontactosbackend.comun.ReglaNegocioException;
import sistemagestioncontactosbackend.comun.ReglaNegocioException.ErrorDeCampo;
import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.repository.ContactoRepository;
import sistemagestioncontactosbackend.contacto.service.ContactoService;

/**
 * Dos personas registran a la vez el mismo DNI (T-25, RF-11, RNF-02). Sin transacción de prueba: cada
 * hilo guarda y confirma de verdad en la base de pruebas. Todos los datos son ficticios.
 */
@SpringBootTest
class RegistroSimultaneoDeDniTest {

	private static final int RONDAS = 10;

	@Autowired
	private ContactoService servicio;

	@Autowired
	private ContactoRepository repositorio;

	private final List<Long> creados = new ArrayList<>();

	private ListAppender<ILoggingEvent> logs;

	private Logger raiz;

	@Autowired
	private JdbcTemplate jdbc;

	/** Borra los contactos de estas pruebas, también los que hubiera dejado una ejecución interrumpida. */
	private void borrarContactosDePrueba() {
		jdbc.update("DELETE FROM contacto WHERE dni LIKE '9999%' OR dni LIKE '9998%'");
	}

	@BeforeEach
	void capturarLogs() {
		borrarContactosDePrueba();
		raiz = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
		logs = new ListAppender<>();
		logs.start();
		raiz.addAppender(logs);
	}

	@AfterEach
	void limpiar() {
		raiz.detachAppender(logs);
		borrarContactosDePrueba();
	}

	@Test
	void soloSeGuardaUnoYElOtroRecibeElAvisoDeDniRepetido() throws Exception {
		for (int ronda = 0; ronda < RONDAS; ronda++) {
			String dni = "9999%04d".formatted(ronda);

			List<Object> resultados = registrarAlaVez(dni);

			List<Object> guardados = resultados.stream().filter(Long.class::isInstance).toList();
			List<Object> rechazados = resultados.stream().filter(ReglaNegocioException.class::isInstance).toList();
			assertThat(guardados).as("guardados con el DNI de la ronda %d", ronda).hasSize(1);
			assertThat(rechazados).hasSize(1);
			assertThat(((ReglaNegocioException) rechazados.get(0)).getErrores())
					.containsExactly(new ErrorDeCampo("dni", "Ya existe un contacto con ese DNI"));
			creados.add((Long) guardados.get(0));
			assertThat(repositorio.existsByDni(dni)).isTrue();
		}
		assertThat(repositorio.findAllById(creados)).hasSize(RONDAS);
	}

	@Test
	void elLogDelErrorNoContieneElDni() throws Exception {
		List<String> dnis = new ArrayList<>();
		for (int ronda = 0; ronda < RONDAS; ronda++) {
			String dni = "9998%04d".formatted(ronda);
			dnis.add(dni);
			registrarAlaVez(dni).stream().filter(Long.class::isInstance).forEach(id -> creados.add((Long) id));
		}

		// Mensaje formateado y cadena completa de excepciones de cada evento registrado
		List<String> texto = new ArrayList<>();
		for (ILoggingEvent evento : logs.list) {
			texto.add(evento.getLoggerName() + " | " + evento.getFormattedMessage());
			for (IThrowableProxy error = evento.getThrowableProxy(); error != null; error = error.getCause()) {
				texto.add(error.getMessage());
			}
		}
		for (String dni : dnis) {
			assertThat(texto).noneSatisfy(linea -> assertThat(linea).contains(dni));
		}
		// Sin ERROR de Hibernate con el detalle de la clave duplicada
		assertThat(logs.list).noneMatch(
				evento -> evento.getLevel().isGreaterOrEqual(Level.WARN)
						&& String.valueOf(evento.getFormattedMessage()).contains("Key (dni)"));
	}

	/** Lanza dos registros con el mismo DNI que arrancan juntos. Devuelve el id o la ReglaNegocioException de cada uno. */
	private List<Object> registrarAlaVez(String dni) throws Exception {
		CyclicBarrier salida = new CyclicBarrier(2);
		Callable<Object> registro = () -> {
			salida.await();
			try {
				return servicio.crear(formulario(dni));
			}
			catch (ReglaNegocioException rechazo) {
				return rechazo;
			}
		};
		ExecutorService hilos = Executors.newFixedThreadPool(2);
		try {
			List<Future<Object>> futuros = hilos.invokeAll(List.of(registro, registro));
			List<Object> resultados = new ArrayList<>();
			for (Future<Object> futuro : futuros) {
				resultados.add(futuro.get());
			}
			return resultados;
		}
		finally {
			hilos.shutdownNow();
		}
	}

	private ContactoForm formulario(String dni) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre("María");
		formulario.setApellidoPaterno("Quispe");
		formulario.setDni(dni);
		formulario.setTipo("CLIENTE");
		formulario.setTelefonos(List.of(new TelefonoForm("987654321")));
		formulario.setCorreos(List.of(new CorreoForm("maria.quispe@ejemplo.pe")));
		return formulario;
	}

}
