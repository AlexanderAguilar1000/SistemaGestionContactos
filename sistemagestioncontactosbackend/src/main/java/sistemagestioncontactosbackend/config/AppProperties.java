package sistemagestioncontactosbackend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuración propia de la aplicación, que viene del entorno (RF-06, RNF-01).
 * La cookie de sesión es segura salvo que se diga lo contrario (COOKIE_SECURE=false en local).
 */
@ConfigurationProperties("app")
public record AppProperties(@DefaultValue Admin admin, @DefaultValue("true") boolean cookieSegura) {

	/** Datos del administrador inicial (ADMIN_NOMBRE, ADMIN_CORREO y ADMIN_CONTRASENA). */
	public record Admin(String nombre, String correo, String contrasena) {

		/** El de un record mostraría la contraseña y el correo si alguien lo registrara. */
		//Con esto lo que hago es que cuando muestre la información del administrador es decir llame a log.info("Configuración: " + admin) imprime Admin[oculto] y no lo demas
		@Override
		public String toString() {
			return "Admin[oculto]";
		}

	}

}
