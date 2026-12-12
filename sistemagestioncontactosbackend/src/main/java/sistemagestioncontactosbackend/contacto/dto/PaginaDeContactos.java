package sistemagestioncontactosbackend.contacto.dto;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Una página de la lista de contactos (RF-15). El número de página empieza en 0. Sin contactos, el total
 * de páginas es 0. El término es lo que se buscó, ya limpio y recortado; vacío si no se buscó nada.
 */
public record PaginaDeContactos(List<ContactoResumen> contactos, int numero, int totalPaginas, long total,
		String termino) {

	/** Cuántas páginas se enlazan a cada lado de la actual. */
	private static final int VECINAS = 2;

	public boolean hayAnterior() {
		return numero > 0;
	}

	public boolean haySiguiente() {
		return numero < totalPaginas - 1;
	}

	public boolean hayTermino() {
		return !termino.isEmpty();
	}

	/** Números de página (desde 0) que se enlazan: la actual y unas pocas a cada lado. */
	public List<Integer> paginasVisibles() {
		int desde = Math.max(0, numero - VECINAS);
		int hasta = Math.min(totalPaginas - 1, numero + VECINAS);
		return IntStream.rangeClosed(desde, hasta).boxed().toList();
	}

}
