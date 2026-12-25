# Lo que quedó sin probar en la revisión de QA (menús 1 al 12, 11 al 21 de diciembre de 2026)

La revisión del menú de administrador en QA terminó el 2026-12-21. Todo lo que se arregló en esas
rondas ya está en `qa` y se probó ahí. Esta lista junta lo que **no** se pudo probar o quedó para
después, para que no se pierda al subir `qa` a `main`. Decisión del dueño (2026-12-21): se sube a
prod con esto pendiente y anotado.

Las pruebas automáticas que faltan escribir siguen en `148_TESTS_PENDIENTES.md`; aquí solo van las
pruebas a mano en QA.

## 1. Pruebas que necesitan al dueño

| # | Qué falta | Por qué no se hizo | Cómo probarla |
|---|---|---|---|
| P1 | Contraseñas raras escritas a mano (espacios, acentos, emojis, muy largas) en el registro y el login | El asistente no escribe contraseñas | Registrar y entrar con varias; lo esperado está en la sección de contraseñas de `PRUEBAS_QA_LOGIN_USUARIO_ANONIMO_2026-12-11.md` |
| P2 | Límite de peticiones encendido | En QA `rateLimitHabilitado` está apagado; encenderlo es configuración del dueño | Encenderlo en QA y repetir la sección F del documento de login (muchos intentos seguidos → 429) |
| P3 | Pedidos de otro cliente con dos cuentas de cliente | Se necesitan dos cuentas de cliente con sesión a la vez | Con la cuenta A pedir el detalle, la edición y los abonos de un pedido de la cuenta B: todo debe dar 403 o 400 |
| P4 | Escáner del celular y lector QR con la cámara | El navegador de pruebas no tiene cámara | Ventas → Escáner celular y Productos → escanear un código real |
| P5 | Reconciliación de imágenes: «Limpiar BD» con la carpeta de imágenes vacía (PR 100 del back) | Solo se puede probar corriendo la limpieza, y en QA borra de verdad | Solo en un ambiente con la carpeta vacía: debe contestar 400 y no borrar nada |
| P6 | Un administrador que intenta desactivarse o quitarse el rol él mismo (PR 98 del back) | Si pasara, cerraría la sesión de pruebas | Usuarios → la propia cuenta → Eliminar o cambiar rol: debe salir el aviso y no cambiar nada |
| P7 | Cancelar al titular de un grupo de pedidos (hotfix #61) junto con lo nuevo de `qa` | El hotfix estaba solo en `main`; la rama de subida es la primera que lo junta con lo de `qa` (cancelar con dinero de regreso o saldo a favor) | Después de subir: grupo con titular y otro pedido, cancelar al titular con dinero pagado → otro pedido queda de titular y el dinero queda registrado |

## 2. Limpieza de QA (datos que dejaron las pruebas)

- Borrar las cuentas `qa.reg.01`, `qa.reg.02` y `qa.reg.03` (las borra el dueño; `qa.reg.03` ya está de vuelta en ROLE_USUARIO).
- Perfiles `ROLE_QA_PRUEBA_17` y `ROLE_QA_PRUEBA_18` y las cuentas `qa.prueba17` y `qa.prueba18`.
- Ramo «Prueba QA ramo»: quedó oculto, sin borrar.
- Rifa #7: quedó vacía, de prueba.

## 3. Decisiones para después

- R-08, un correo por cuenta: el dueño dijo que sí, pero no ahora. Anotado en `074_PENDIENTES_2026-11-27.md` §1.2.

## 4. Detalles menores encontrados (sin arreglar)

- Gestión de roles: ROLE_USUARIO (el del registro) se podría borrar si nadie lo tuviera; el texto dice «1 pantallas».
- Menú lateral: el ícono 📱 se repite (escáner celular y QR) y el lector de QR usa 🎁.
- Menús y submenús: «Ayuda contextual» sale como «no existe en la app», pero es un permiso, no una pantalla.
- Personalización y Presentación: en QA hay logos e imágenes rotos porque los archivos no están en el disco de QA (en prod sí cargan). El subtítulo de Presentación dice fijo «4 login · 4 registro».
- Chat en vivo: sale «Sin conexión»; puede ser el navegador de pruebas, no está confirmado como error.
- Filtros por defecto: opciones repetidas (NEGRO, NACIONAL; mayúsculas y minúsculas), un color «1», y no se revisa que el precio mínimo sea menor que el máximo.
- Promociones: la tarjeta dice «3 pieza(s)» contando líneas, no piezas; la columna «Precio promo $» no dice que es por pieza.
- Dashboard: «Cómo te pagan» cuenta cobros (ventas de contado y abonos), no ventas; convendría llamarla «Cobros».
- Reporte de gastos: «Ventas brutas» es el dinero que entró, no las ventas; con monto 0 el botón Guardar queda gris sin decir por qué; el botón «Agregar gasto» queda tapado por el encabezado al bajar la página.
- Clientes: el nombre con números marca «Campo requerido» en vez de decir que solo acepta letras.
- Rifas: la hora sale cortada («23:5») y el buscador de premios repite artículos con el mismo código.
- Diagnóstico de imágenes: un tiempo de espera del micro se muestra como «el microservicio no tiene el archivo»; el id de imagen sale redondeado; buscar por código no encuentra el producto.
- Altas de flores con datos malos: el back ya los rechaza, pero la pantalla no muestra ningún mensaje.
