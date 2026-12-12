package sistemagestioncontactosbackend.contacto.dto;

import java.util.List;
import java.util.stream.IntStream;

import sistemagestioncontactosbackend.contacto.service.FiltroTipo;

/**
 * Una página de la lista de contactos (RF-15). El número de página empieza en 0. Sin contactos, el total
 * de páginas es 0. El término es lo que se buscó, ya limpio y recortado; vacío si no se buscó nada. El
 * filtro es el que se aplicó por tipo (RF-20): Todos si no se pidió ninguno.
 */
public record PaginaDeContactos(List<ContactoResumen> contactos, int numero, int totalPaginas, long total,
		String termino, FiltroTipo filtro) {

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
