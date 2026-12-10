package sistemagestioncontactosbackend.seguridad.service;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import sistemagestioncontactosbackend.config.AppProperties;
import sistemagestioncontactosbackend.usuario.model.Rol;
import sistemagestioncontactosbackend.usuario.model.Usuario;
import sistemagestioncontactosbackend.usuario.repository.UsuarioRepository;
import sistemagestioncontactosbackend.usuario.service.PoliticaContrasena;

/**
 * Al arrancar crea el administrador inicial si no existe ningún ADMIN (RF-06).
 * Si no puede crearlo, lanza una excepción y la aplicación no arranca.
 * Los mensajes nunca incluyen la contraseña ni el correo (RNF-01, RNF-02).
 */
@Component
public class AdministradorInicial implements ApplicationRunner {//Hace que la función run se ejecute automaticamente

//libreta de anotaciones  para mostrar los log en consola 
	private static final Logger log = LoggerFactory.getLogger(AdministradorInicial.class);

	private final UsuarioRepository usuarios;

	private final PoliticaContrasena politica;

	private final PasswordEncoder cifrador;

	private final AppProperties propiedades;

	public AdministradorInicial(UsuarioRepository usuarios, PoliticaContrasena politica,
			PasswordEncoder cifrador, AppProperties propiedades) {
		this.usuarios = usuarios;
		this.politica = politica;
		this.cifrador = cifrador;
		this.propiedades = propiedades;
	}

	@Override
	public void run(ApplicationArguments argumentos) {
		if (usuarios.existsByRol(Rol.ADMIN)) {//Ya existe algu usuario con rol ADMIN 
			return;
		}
		AppProperties.Admin admin = propiedades.admin();
		String nombre = obligatoria(admin.nombre(), "ADMIN_NOMBRE").strip();
		String correo = obligatoria(admin.correo(), "ADMIN_CORREO").strip().toLowerCase(Locale.ROOT);
		// La contraseña se usa tal cual: no se recorta
		String contrasena = obligatoria(admin.contrasena(), "ADMIN_CONTRASENA");

		politica.validar(contrasena).ifPresent(motivo -> {
			throw error("ADMIN_CONTRASENA no es válida: " + motivo);
		});
		// Se comprueba antes de guardar: el error de la base mostraría el correo en los logs
		if (nombre.length() > Usuario.MAXIMO_NOMBRE) {
			throw error("ADMIN_NOMBRE supera los " + Usuario.MAXIMO_NOMBRE + " caracteres");
		}
		if (correo.length() > Usuario.MAXIMO_CORREO) {
			throw error("ADMIN_CORREO supera los " + Usuario.MAXIMO_CORREO + " caracteres");
		}
		if (usuarios.existsByCorreo(correo)) {
			throw error("ADMIN_CORREO ya pertenece a un usuario que no es administrador");
		}

		usuarios.save(new Usuario(nombre, correo, cifrador.encode(contrasena), Rol.ADMIN));
		log.info("Administrador inicial creado");
	}

//VERIFICA QUE EL NOMBRE Y EL CORREO DEL ADMINISTRADOR NO ESTEN VACIOS 
	private String obligatoria(String valor, String variable) {
		if (valor == null || valor.isBlank()) {
			throw error("falta la variable " + variable);
		}
		return valor;
	}

	private IllegalStateException error(String motivo) {
		return new IllegalStateException("No se puede crear el administrador inicial: " + motivo);
	}

}
