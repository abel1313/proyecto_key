# Validaciones del back contra código en los textos

Pedido del dueño (2026-12-16): *"necesito que estas validaciones el back siempre lo haga … ir anotando lo que se va
haciendo y que hace falta que se haga para que al final se haga porque no quiero script maliciosos"*.

## La regla

- Todo texto que escribe una persona y se guarda (nombres, descripciones, tallas, notas, mensajes) lo revisa **el back**,
  no solo el front. El front puede saltarse (Postman, curl, una app vieja), el back no.
- Se rechaza con **400** un texto que trae una etiqueta HTML (`<` seguido de letra, `!`, `/` o `?`), el esquema
  `javascript:` o caracteres de control (menos salto de línea y tabulador).
- Código viejo: `Utils/TextoSinCodigo.rechazarSiLlevaCodigo(texto, queCampo, queEscribir)`.
  Código hexagonal: la regla vive en el modelo del dominio (sin Spring).
- El front lleva el mismo aviso (`shared/sin-codigo.validator.ts`: «No puede llevar código. Escribe solo el texto.»)
  y deshabilita Guardar. Angular además pinta el texto guardado como texto, no lo ejecuta.
- En cada menú que se prueba en QA se revisa esto y se anota aquí: ✅ ya lo valida el back, 🔧 se corrigió (con PR),
  ❌ falta, 🔍 sin revisar todavía.

## Ya lo valida el back

| Pantalla / dato | Dónde vive la regla | Cómo se comprobó | PR |
|---|---|---|---|
| Producto (agregar y editar): nombre, descripción, etc. | `ProductosServiceImpl.validarDatosDelProducto` → `TextoSinCodigo` | Código leído; en QA el front lo frena antes | 🔧 back #46 |
| Artículo (agregar y editar): talla, color, presentación, marca, contenido neto, descripción | `VarianteServiceImpl.rechazarTextosConCodigo` → `TextoSinCodigo` | Código leído; en QA el front lo frena antes | 🔧 back #48 |
| Buscador de productos/tienda | `hexagonal/busqueda/dominio/modelo/TextoDeBusqueda` (lo llama `ProductosControllerImpl`) | Código leído | ✅ |
| Campañas | `hexagonal/campana/dominio/modelo/Campana` | Código leído | ✅ |
| Grupos de precio por cantidad | `hexagonal/preciocantidad/dominio/modelo/GrupoPrecioCantidad` | Código leído | ✅ |
| Cinta de promociones | `hexagonal/cinta/dominio/modelo/ReglasDeLaCinta` | Código leído | ✅ |
| Información del negocio para WhatsApp | `hexagonal/whatsapp/dominio/modelo/InformacionDelNegocio` | Código leído | ✅ |
| Destino de los QR (URL) | `QrDestinoService` (no deja `javascript:`, `data:` ni `intent:`) | Código leído | ✅ |
| Carga rápida de imágenes (completar borrador): nombre, marca, color, contenido, descripción y código | `CargaImagenesServiceImpl.rechazarDatosNoValidos` → `TextoSinCodigo` | En QA se guardó y publicó un borrador con `<script>` y precio -$10 (2026-12-17); corregido | 🔧 back (PR de carga rápida) |
| Cargar Excel (2.9): código, nombre, descripción, color, marca y contenido de cada fila; además sin negativos, venta > $0, descuento < venta y stock hasta 500 por fila | `SubirDocumentosServiceImpl.rechazarFilaNuevaNoValida` y `stockDeLaFila` → `TextoSinCodigo` | En QA (2026-12-17) el Excel con `<script>` no se guardó solo porque una fila sin nombre tiró todo el archivo; leyendo el código, una fila con `<script>` y precios negativos sí se habría publicado | 🔧 back (PR de Cargar Excel) |
| Categorías (palabras clave): nombre, hasta 80 letras | `PalabraClaveServiceImpl.rechazarNombreNoValido` → `TextoSinCodigo` | En QA (2026-12-17) se guardó la categoría `<script>alert(1)</script>`; la lista la pintó como texto, pero el aviso de «¿Eliminar…?» la metía como HTML (corregido en el front) | 🔧 back (PR de categorías) |
| Zonas de entrega: nombre (hasta 80 letras), costo de envío, horas extra, día de entrega y punto del mapa | `LugarEntregaServiceImpl.rechazarNombreNoValido` → `TextoSinCodigo`; `rechazarNumerosNoValidos` | En QA (2026-12-17) se guardó la zona `Qa zona <script>alert(1)</script>` y el aviso de «¿Eliminar…?» la metía como HTML; el back aceptaba costo y horas negativas y un día fuera de 1..7 (tronaba después con 500) | 🔧 back (PR de zonas) |
| Entregas por zona: punto de encuentro (hasta 255 letras), hora (HH:mm), fecha no pasada, punto del mapa; y el correo al cliente | `EntregaZonaServiceImpl.rechazarViajeNoValido` → `TextoSinCodigo`; `EmailService.enviarProgramacionEntregaZona` escapa zona, hora y punto | Revisión de código (2026-12-17): punto y hora iban tal cual dentro del HTML del correo a todos los clientes de la zona, y una hora de más de 10 letras tronaba la columna con 500 | 🔧 back (PR de entregas por zona) |
| Devolver artículos: nota (hasta 200 letras) | `hexagonal/devolucion/dominio/modelo/NotaDeDevolucion` | Código escrito con la regla (2026-12-18) | ✅ nuevo |

## Falta o está sin revisar

Se revisa cuando toque probar cada menú. Si falta, se corrige con su PR y se pasa a la tabla de arriba.

| Pantalla / dato | Estado | Nota |
|---|---|---|
| Fletes / viajes de compra (nombre del viaje, gastos) | 🔍 | `hexagonal/flete`: `ViajeDeCompra` y `GastoDeViaje` validan montos, no se vio regla de texto. |
| Clientes y cliente sin registro (nombre, dirección, notas) | 🔍 | `ClienteServiceImpl`, `ClienteSinRegistroImpl`, `PedidoDatosClienteService`. |
| Usuarios y registro | 🔍 | `UsuarioServiceImpl`, `UsuarioVerificacionService`. |
| Perfiles y Gestión de roles (nombre del perfil) | 🔍 | `RolesServiceImpl`. |
| Rifas (nombre, configuración, ganador) | 🔍 | `RifaServiceImpl`, `ConfiguracionRifaServiceImpl`, `BoletoRifaServiceImpl`. |
| Flores (tipo, color, pedido) | 🔍 | `TipoFlorServiceImpl`, `ColorFlorServiceImpl`, `FlorPedidoServiceImpl`. |
| Gastos | 🔍 | `GastosServiceImpl`. |
| Promociones | 🔍 | `PromocionServiceImpl` y `hexagonal/promocion`. |
| Hashtags de redes | 🔍 | `redessociales/HashtagsDefault` (`RedesSocialesController`); no son las categorías. |
| Chat de la tienda y chat en vivo (mensajes) | 🔍 | Revisar que se guarde como texto y que la pantalla no lo ejecute. |
| Datos legales, configuración del negocio | 🔍 | `hexagonal/datoslegales`, `/admin/configuracion-negocio`. |
| Resto de menús de admin | 🔍 | Se agregan aquí conforme se prueben. |

## Cómo se prueba en cada menú

1. En el formulario, escribir en cada texto una etiqueta de script o una imagen con `onerror`: el front debe mostrar
   «No puede llevar código.» y no dejar guardar.
2. Revisar en el código del back que el servicio o el modelo del dominio llame a la regla antes de guardar.
   Desde el navegador no se llega al 400 del back porque el front frena primero.
3. Un texto normal con «y», acentos o signos (ej. «Rojo y negro», «Niño 3-4 años») tiene que guardarse sin error.
4. Anotar el resultado aquí y, si se corrigió, el número de PR. Las pruebas automáticas que falten van a
   `docs/148_TESTS_PENDIENTES.md`.
