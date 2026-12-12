// Formulario de contacto: filas de teléfonos y correos, y vista previa de la foto.
// Es solo una ayuda de pantalla: las reglas las aplica el servidor.
//
// El servidor genera todas las filas de cada lista (con sus nombres e índices definitivos) y este código
// muestra solo las que tienen datos o error. "Agregar" muestra la siguiente y "Quitar" borra la fila y sube
// las siguientes, así que las filas visibles son siempre las primeras y los índices no cambian.
// Las filas ocultas se envían vacías y el servicio las ignora. Sin JavaScript se ven todas las filas.
(function () {
	'use strict';

	document.querySelectorAll('[data-lista]').forEach(iniciarLista);
	iniciarVistaPrevia();

	function iniciarLista(seccion) {
		const filas = Array.from(seccion.querySelectorAll('.fila'));
		const agregar = seccion.querySelector('[data-agregar]');
		const aviso = seccion.querySelector('[data-maximo]');
		const etiqueta = seccion.dataset.etiqueta; // "Teléfono" o "Correo"
		if (filas.length === 0 || !agregar) {
			return;
		}

		const entradas = filas.map(function (fila) {
			return fila.querySelector('input');
		});
		let visibles = filasConDatos();
		pintar();

		agregar.addEventListener('click', function () {
			if (visibles < filas.length) {
				visibles++;
				pintar();
				entradas[visibles - 1].focus();
			}
		});

		filas.forEach(function (fila, indice) {
			fila.querySelector('[data-quitar]').addEventListener('click', function () {
				quitar(indice);
			});
		});

		// Cuántas filas mostrar: hasta la última que tenga un valor o un error, y al menos una
		function filasConDatos() {
			let ultima = 0;
			filas.forEach(function (fila, indice) {
				if (entradas[indice].value.trim() !== '' || fila.querySelector('.campo__error')) {
					ultima = indice;
				}
			});
			return ultima + 1;
		}

		function quitar(indice) {
			// Los errores eran de lo que había escrito antes de quitar: dejan de valer
			filas.forEach(function (fila, i) {
				const error = fila.querySelector('.campo__error');
				if (error) {
					error.remove();
				}
				entradas[i].removeAttribute('aria-invalid');
				entradas[i].removeAttribute('aria-describedby');
			});
			// Sube los valores de las filas siguientes y vacía la última visible
			for (let i = indice; i < visibles - 1; i++) {
				entradas[i].value = entradas[i + 1].value;
			}
			entradas[visibles - 1].value = '';
			// Siempre queda al menos una fila
			if (visibles > 1) {
				visibles--;
			}
			pintar();
			entradas[Math.min(indice, visibles - 1)].focus();
		}

		function pintar() {
			filas.forEach(function (fila, indice) {
				fila.style.display = indice < visibles ? '' : 'none';
				fila.querySelector('[data-titulo]').textContent = etiqueta + ' ' + (indice + 1);
				fila.querySelector('[data-quitar]').setAttribute('aria-label',
					'Quitar ' + etiqueta.toLowerCase() + ' ' + (indice + 1));
			});
			const lleno = visibles >= filas.length;
			agregar.disabled = lleno;
			if (aviso) {
				aviso.hidden = !lleno;
			}
		}
	}

	// Muestra la foto elegida en el avatar, solo para verla antes de guardar
	function iniciarVistaPrevia() {
		const entrada = document.getElementById('foto');
		const imagen = document.querySelector('.foto > img.avatar');
		if (!entrada || !imagen) {
			return;
		}
		const original = imagen.getAttribute('src');
		const originalAlt = imagen.getAttribute('alt');
		let url = null;

		entrada.addEventListener('change', function () {
			if (url) {
				URL.revokeObjectURL(url);
				url = null;
			}
			const archivo = entrada.files && entrada.files[0];
			if (archivo && (archivo.type === 'image/jpeg' || archivo.type === 'image/png')) {
				url = URL.createObjectURL(archivo);
				imagen.src = url;
				imagen.alt = 'Vista previa de la foto';
			}
			else {
				imagen.src = original;
				imagen.alt = originalAlt;
			}
		});
	}
})();
