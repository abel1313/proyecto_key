# Migraciones SQL: reglas, receta, registro y pendientes para prod

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

> Incluye las filas de `migration_filtros_defecto.sql` que existían solo en la rama `qa`.

## Regla — llevar lo de QA a prod SIN borrar nada (lección del 2026-11-08)

Al copiar prod → QA con un dump completo, QA perdió todo lo que solo existía en QA (tablas, columnas, pantallas del menú y permisos) y el menú de Campañas dejó de salir
hasta volver a correr las migraciones. En prod eso **no debe pasar nunca**:

1. **Jamás se restaura un dump encima de prod** ni se hace `DROP DATABASE` / `DROP TABLE` / `TRUNCATE` / `DELETE` sin WHERE en `inventario_key`. Prod solo recibe migraciones.
2. **Antes de tocar prod: respaldo** `mysqldump -u root -p --single-transaction --routines --triggers inventario_key | gzip > ~/prod_antes_$(date +%Y%m%d_%H%M).sql.gz`, y comprobar que pesa megas.
3. Las migraciones de QA pendientes en prod **no borran datos** (revisado 2026-11-08: 0 DROP/DELETE/TRUNCATE; solo CREATE TABLE IF NOT EXISTS, INSERT ... WHERE NOT EXISTS y ALTER ... ADD COLUMN;
   `migration_renombre_articulo_etiquetas.sql` solo hace UPDATE de textos del menú). Se corren completas y **en este orden**, cada una antes que el front/back que la usa:
   `migration_pago_tarjeta.sql` → `migration_submenu_corte_caja.sql` → `migration_grupo_precio_cantidad.sql` → `migration_precio_base_linea_grupo.sql` → `migration_campana.sql` → `migration_campana_personas.sql`.
   `migration_renombre_articulo_etiquetas.sql` solo cuando el front del renombrado (`variante` → `artículo`) llegue a prod.
4. Los scripts `script_categoria_por_fecha.sql`, `datos_prueba_*`, `limpiar_*` y `qa_neutralizar_contactos.sql` **no van a prod** sin orden expresa del dueño; `qa_neutralizar_contactos.sql` **nunca** (borra correos y teléfonos reales).
5. Después de correr migraciones en prod: **volver a entrar** (las pantallas viajan en el JWT) y comprobar con `SELECT` que existen las pantallas y los permisos de ROLE_ADMIN.
6. Orden de despliegue: primero la migración, luego el back, luego el front (el back sin la migración sigue vendiendo; el front sin el back no tiene a quién llamarle).

### Receta para correr un `.sql` en el VPS (errores que pasaron el 2026-11-08 y cómo evitarlos)

El 2026-11-08 la migración de QA falló tres veces por el procedimiento, no por el script. Para prod se hace **así**:

1. **El archivo `.sql` NO está en el VPS** (vive en el repo). Hay que llevarlo: `scp migration_xxx.sql ubuntu@vps-da9a48f5:~/` **desde la PC del dueño** (no desde el VPS), o crearlo en el VPS con `cat > ~/migration_xxx.sql <<'EOF' … EOF`.
   Comprobar que llegó: `ls -l ~/migration_xxx.sql` (que pese más de 0).
2. **Dos terminales distintas, no mezclar:**
   - Prompt `ubuntu@vps…$` (bash): aquí van `mysql -u root -p inventario_key < ~/migration_xxx.sql`, `mysqldump`, `kubectl`, `scp`. **Nunca** un `SELECT` aquí.
   - Prompt `mysql>`: aquí solo SQL (`SELECT …`, `USE …`). **Nunca** escribir `mysql -u root -p …` ahí (da error 1064). Para salir: `exit`.
3. **La base correcta:** QA = `inventario_key_qa`, prod = `inventario_key` (sin sufijo). Antes de correr, comprobarlo: `mysql -u root -p -e "SELECT DATABASE();" inventario_key`.
4. Si dice «ya existe», es normal (los scripts son idempotentes): se sigue.
5. **Verificar siempre** con el `SELECT` de verificación que trae el script al final, y anotar el resultado en el registro de migraciones de este archivo.
6. En prod: respaldo antes (punto 2 de arriba) y **jamás** la restauración de un dump.

### Qué se subió el 2026-11-08 y qué falta para prod (campañas de juguetes)

- QA ya tiene (back `7008db7`, front `0e96617`, ramas `dev` y `qa`): campañas con código/QR por cliente, meta por fechas, ticket con descuento, modal que no se cierra con campaña.
- Al 2026-11-08, QA ya había corrido las migraciones 14 a 17 de la lista «Pendiente para prod» (antes de renumerarla el 2026-11-26 eran la 13 a la 16) y en prod no estaba ninguna. **Desde el 2026-11-26 todas están verificadas en prod** (ver «Pendiente para prod»). Se corrían en el orden del punto 3, solo cuando el dueño ordenara pasar campañas a prod, y después de que las pruebas de `PRUEBAS_QA_2026-11-08_CAMPANAS_FLUJO.md` estuvieran todas en verde.
- Para prod: migración 17 incluida (antes de subir el back); la categoría «Juguetes» de los productos se pone en prod **solo** con `script_categoria_por_fecha.sql` y solo si el dueño lo ordena (con vista previa y solo a los que están en NULL).
- Pendiente antes de prod: textos legales (aviso de privacidad y términos) y decidir qué pasa con las devoluciones (entrega 4).

## Migraciones ya corridas — registro

Cuando se corra una migración a mano en un ambiente, anotarla aquí con la fecha, para no volver
a preguntarse si ya se ejecutó ni correrla dos veces por las dudas.

| Migración | dev / qa | prod | Fecha |
|---|---|---|---|
| `migration_submenu_ayuda_contextual.sql` | ⚠️ corrida, 0 filas (sin efecto) | ⚠️ corrida, 0 filas (sin efecto) | 2026-09-17 |
| `migration_submenu_ayuda_contextual_fix.sql` | ✅ corrida | ✅ corrida | 2026-09-17 |
| `migration_qr_destino.sql` | ✅ corrida | ✅ corrida | 2026-09-17 |
| `migration_accion_tienda_eliminar.sql` | ✅ corrida | ✅ corrida | 2026-09-22 |
| `migration_accion_pedido_cambiar_tipo.sql` | ✅ corrida | ✅ corrida | 2026-09-22 |
| `migration_accion_pedido_articulos.sql` | ✅ corrida | ✅ corrida | 2026-09-22 |
| `migration_accion_rifa_boletos_agrupados.sql` | ✅ corrida | ✅ corrida | 2026-09-22 |
| `backfill_variantes_carga_rapida.sql` | ✅ corrida | ✅ corrida | 2026-09-22 (hotfix) |
| `migration_accion_tienda_cambiar_precio.sql` | ✅ corrida | ✅ corrida | 2026-09-23 |
| `migration_grupo_pedido.sql` | ✅ corrida | ✅ corrida | 2026-09-23 |
| `migration_mensaje_directo.sql` | ✅ corrida | ✅ corrida | 2026-09-23 |
| `migration_mensaje_directo_mid.sql` | ✅ corrida | ✅ corrida | 2026-09-24 |
| `migration_pago_tarjeta.sql` (rama `feature/pago-tarjeta`: tablas `pago_tarjeta_intento` y `pago_tarjeta_devolucion` + casilla `acepta_msi` en `producto` y `variantes`) | ✅ corrida y verificada en QA (2026-10-21, versión con `estado`/`confirmada_en` en la devolución) | ⏳ después de validar en QA | 2026-10-21 |
| `migration_renombre_producto_etiquetas.sql` | ✅ corrida | ✅ corrida | 2026-10-20 |
| `migration_sesion_refresh_gracia.sql` (ventana de gracia del refresh token: `jti_anterior`, `rotado_en`) | ✅ corrida (2 columnas verificadas) | ✅ corrida en prod (2026-10-15) | 2026-10-14 |
| `backfill_estado_pedido_tipo.sql` | ✅ corrida | ✅ corrida (0 filas, nada que reparar) | 2026-09-29 / prod 2026-09-30 |
| `migration_preferencia_filtro.sql` | ✅ corrida | ✅ corrida | 2026-09-29 |
| `migration_precio_variante.sql` | ✅ corrida | ✅ corrida | 2026-09-29 (hotfix, antes del deploy) |
| `migration_usar_descuento_variante.sql` | ✅ corrida | ✅ corrida | 2026-09-29 / prod 2026-09-30 |
| `migration_accion_pedidos_filtros_y_cobro.sql` (permisos de ⚙️ Filtros y del cobro desde la card) | ✅ corrida (verificación sin_admin = 0) | ✅ corrida antes que el front (sin_admin = 0; las claves no cambian, solo textos — ver nota) | 2026-10-06 |
| `migration_tema_jade.sql` (diseño Jade por default) | ✅ corrida (estilo = jade, respaldo con 39 filas) | ✅ corrida en prod (2026-10-15) | qa 2026-10-07 |
| `datos_prueba_qa_catalogo.sql` (datos de prueba) | ⏳ pendiente | 🚫 nunca | 2026-09-29 |
| `limpiar_datos_prueba_qa_catalogo.sql` (quita lo anterior) | cuando se quiera | 🚫 nunca | — |
| `limpiar_datos_e2e_qa.sql` (da de baja lo que crean las pruebas E2E) | cuando se quiera | 🚫 nunca | — |
| `script_categoria_por_fecha.sql` (poner una categoría a los productos SIN categoría desde una fecha hasta hoy, por `producto.fecha_creacion`; con vista previa) | ✅ corrido en QA 2026-11-08 (categoría «Juguetes», desde 2026-09-12) | pendiente solo si el dueño lo ordena | 2026-11-08 |
| `qa_neutralizar_contactos.sql` (SOLO QA, NUNCA prod: quita correos y teléfonos reales después de copiar prod a QA) | cuando se copie prod a QA | 🚫 nunca | 2026-11-08 |
| `migration_entrega_pedido.sql` (entrega aparte del pago, 📦 Entregar) | ✅ corrida (columnas creadas; 846 entregados y 285 en 0; entregar=21 y regresar-entrega=22 con admin) | ✅ corrida en prod (2026-10-15) | qa 2026-10-07 |
| `migration_submenu_corte_caja.sql` (pantalla «🧾 Corte de caja» del menú, grupo Reportes, solo ROLE_ADMIN) | ✅ corrida en QA por el dueño (2026-11-05; probada 2 veces en base desechable con `MigracionSubmenuCorteCajaTest`) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-05 |
| `migration_grupo_precio_cantidad.sql` (grupos de precio por cantidad: tablas `grupo_precio_cantidad` y `grupo_precio_cantidad_producto` + pantalla «Grupos de precio por cantidad», solo ROLE_ADMIN) | ✅ qa ejecutada 2026-11-08 (probada 2 veces en H2 con `MigracionGrupoPrecioCantidadTest`) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-07 |
| `migration_precio_base_linea_grupo.sql` (tabla `detalle_pedido_precio_grupo`: el precio de antes de las líneas cobradas con precio de grupo; Fase 1b, al editar un pedido se recalcula) | ✅ qa ejecutada 2026-11-08 (probada 2 veces en H2 con `MigracionPrecioBaseLineaGrupoTest`) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-07 |
| `migration_campana.sql` (campañas: tablas `campana` y `campana_producto` + pantalla «Campañas», solo ROLE_ADMIN, después de «Grupos de precio por cantidad») | ✅ qa ejecutada 2026-11-08 (probada 2 veces en H2 con `MigracionCampanaTest`) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-07 |
| `migration_campana_personas.sql` (personas con código de campaña: tablas `campana_persona` y `campana_persona_pedido`; requiere `migration_campana.sql`) | ✅ qa ejecutada 2026-11-08 (probada 2 veces en H2 con `MigracionCampanaPersonasTest`) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-07 |
| `migration_campana_persona_cliente.sql` (columnas `cliente_id` y `cliente_sin_registro_id` en `campana_persona`, con llaves `ON DELETE SET NULL`: a qué cliente pertenece el código, para llenar sus datos al escanear el QR; solo agrega, no borra; requiere `migration_campana_personas.sql`) | ✅ qa ejecutada por el dueño 2026-11-08 (verificado: 2 columnas `cliente_id` y `cliente_sin_registro_id` y 2 llaves `fk_cper_cliente` / `fk_cper_sin_registro`; probada 2 veces en MySQL 8 desechable) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-08 |
| `migration_pedido_datos_visibles.sql` (columna `datos_visibles` en `pedidos`: cuál dato se muestra, el del cliente o el de quien recibe; solo agrega) | sin verificar en QA (correr `VERIFICAR_MIGRACIONES_PROD.sql` en `inventario_key_qa`) (2026-11-16) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | dev/qa 2026-11-16 |
| `migration_cinta_promocion_ligas.sql` (columnas `explicacion`, `campana_id` y `grupo_precio_id` en `cinta_promocion`: frases de la cinta que solo se ven mientras su campaña o su descuento por cantidad esté activo; solo agrega; **correrla ANTES del back**, la entidad ya las mapea) | ✅ corrida en qa el 2026-12-16 (antes del back; las 3 columnas salen en la verificación) | ⏳ pendiente (antes del back) | dev/qa 2026-12-16 |
| `migration_abono_anulado.sql` (anular un pago con motivo: tabla `abono_pedido_anulado`, columna `abono_pedido.pago_ref`, acción `anular-abono`) | ⏳ pendiente en qa (probada 2 veces en base desechable) | ⏳ pendiente | dev/qa 2026-12-11 |
| `migration_calculo_precio.sql` (historial de cálculos de precio de un producto: tabla `producto_calculo_precio`; sin ella la calculadora funciona igual, solo no guarda el historial) | sin verificar en QA (correr `VERIFICAR_MIGRACIONES_PROD.sql` en `inventario_key_qa`) (probada 2 veces en H2 el 2026-11-09 con una prueba temporal) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | dev/qa 2026-11-09 |
| `migration_reporte_categoria.sql` (tabla `reporte_generado`: reportes Excel/PDF por categoría en segundo plano; el código está en `main` desde `f8cd64ae`, 2026-11-10) | ✅ corrida en QA (2026-11-10) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-10 |
| `migration_tipo_precio_venta.sql` (columna `detalle_venta_variantes.tipo_precio`; código en `main` desde `ff06dc83`, 2026-11-11) | corrida en QA (fecha sin verificar) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-11 |
| `migration_flete_lote.sql` (viajes de compra: `compra_lote`, `compra_lote_gasto`, `compra_lote_producto` + pantalla «Fletes»; código en `main` desde `5915bc12`, 2026-11-12) | ✅ corrida en QA (2026-11-11) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-11 |
| `migration_flete_venta.sql` (tabla `venta_detalle_lote`: de qué viaje salió cada pieza vendida; requiere `migration_flete_lote.sql`) | ✅ corrida en QA (2026-11-11) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-11 |
| `migration_accion_gastos_admin.sql` (admin puede agregar/editar/eliminar gastos) | ✅ corrida (3 acciones con admin) | ✅ corrida en prod (2026-10-15) | qa 2026-10-07 |
| `migration_datos_legales.sql` (datos legales del negocio + aceptación de Términos) | ✅ corrida | ✅ corrida en prod (2026-10-15) | qa 2026-10-07 |
| `migration_tema_filtros.sql` (fondo del recuadro de filtros y de cada filtro, en Personalización → Formularios) | ✅ corrida | ✅ corrida en prod (2026-10-15) | qa 2026-10-07 |
| `migration_tema_modal.sql` (velo detrás de una ventana abierta, en Personalización → Página) | ✅ corrida (1 fila `modal-backdrop`) | ✅ corrida en prod (2026-10-15) | qa 2026-10-08 |
| `migration_accion_tienda_venta_ver_todos.sql` (permiso "Ver todos los modelos" en Agregar artículo) | ✅ corrida (1 acción con ROLE_ADMIN) | ✅ corrida en prod (2026-10-15) | qa 2026-10-08 |
| `migration_renombre_articulo_etiquetas.sql` (solo en la rama `rename/variante-a-articulo`: menú "Agregar artículo" y textos de Gestión de roles sin "variante") | ✅ corrida (2026-10-20; versión con segundo barrido) | ⏳ cuando la rama llegue a `main` | qa 2026-10-20 |
| `migration_whatsapp_cloud.sql` (WhatsApp con la API de Meta: tablas `whatsapp_cliente` y `whatsapp_mensaje` y la pantalla `admin/whatsapp` en el menú Sistema, con Ver y Editar para ROLE_ADMIN; sin ella el resto del sistema sigue igual, solo falla WhatsApp. **Volver a entrar** después de correrla) | ✅ corrida en QA (2026-11-27, MySQL real) | ⏳ cuando `feature/whatsapp-cloud-api` llegue a `main` | feature/whatsapp-cloud-api 2026-11-26 |
| `migration_campana_descripcion.sql` (columna `campana.descripcion` TEXT NULL: texto del dueño sobre la campaña que usa el bot de WhatsApp; solo agrega; **correrla ANTES del back**, la entidad ya la mapea) | ✅ corrida en QA por el dueño (2026-12-01; probada antes 2 veces en MariaDB desechable) | ⏳ cuando `feature/whatsapp-cloud-api` llegue a `main` (antes del back) | feature/whatsapp-cloud-api 2026-11-30 |
| `migration_whatsapp_venta_en_curso.sql` (tabla `whatsapp_venta_en_curso`: artículos que el cliente confirmó por WhatsApp antes de «es todo»; solo agrega; requiere `migration_whatsapp_cloud.sql`; sin ella el bot no puede guardar artículos) | ✅ corrida en QA por el dueño (2026-11-28, MySQL real: 1 tabla y 6 columnas; antes probada 2 veces en base desechable H2) | ⏳ cuando `feature/whatsapp-cloud-api` llegue a `main` | feature/whatsapp-cloud-api 2026-11-28 |
| `migration_whatsapp_estado_compra.sql` (tabla `whatsapp_estado_compra`: estado de la compra del bot, Fase A; solo agrega; requiere `migration_whatsapp_cloud.sql`; sin ella el bot no recuerda el estado entre mensajes) | ✅ corrida en QA por el dueño (2026-12-02, MySQL real: tabla_creada = 1 y columnas = 5) | ⏳ cuando `feature/whatsapp-cloud-api` llegue a `main` (antes del back; requiere `migration_whatsapp_cloud.sql` y `migration_whatsapp_venta_en_curso.sql` ya en prod) | feature/whatsapp-cloud-api 2026-12-02 |
| `migration_whatsapp_atencion_motivo.sql` (columnas `whatsapp_cliente.atencion_motivo` VARCHAR(40) y `atencion_desde` DATETIME, ambas NULL: por qué y desde cuándo una conversación necesita a una persona; solo agrega; **correrla ANTES del back**, la entidad ya las mapea) | ✅ corrida en QA por el dueño (2026-12-02, MySQL real: 2 filas, `atencion_desde` datetime y `atencion_motivo` varchar) | ⏳ cuando `feature/whatsapp-cloud-api` llegue a `main` (antes del back; requiere `migration_whatsapp_cloud.sql`) | feature/whatsapp-cloud-api 2026-12-02 |
| `migration_horario_fin_semana.sql` (horario de sábado y domingo: columnas `hora_apertura_fin_semana` y `hora_cierre_fin_semana` en `configuracion_negocio`; solo agrega; correrla ANTES del back) | ✅ corrida en QA (2026-11-27, verificación = 2 filas) | ⏳ cuando WhatsApp llegue a `main` (ver `PASO_A_PROD_WHATSAPP.md`) | 2026-11-27 |
| `migration_codigo_postal.sql` | ✅ corrida (tabla `codigo_postal` creada) | ✅ corrida en prod (2026-10-15) | qa 2026-10-14 (antes, probada 2 veces en base desechable) |
| `migration_filtros_defecto.sql` (filtros por defecto de tienda/buscar y productos/buscar: columna `configuracion_negocio.filtros_defecto_json` + pantalla «Filtros por defecto» `admin/filtros-defecto`, solo ROLE_ADMIN, en Sistema después de «Negocio & Contactos») | ✅ corrida por el dueño en QA (verificado: submenu id 54, menu 9, orden 3; `rol_submenu` solo ROLE_ADMIN). La consulta de `filtros_defecto_json` no se pegó en el reporte | ⏳ pendiente (**antes** del back; respaldo antes; después volver a entrar) | qa 2026-12-02 |
| `migration_pantalla_escaner_celular.sql` (pantalla «Escáner del celular» `escaner-celular`, solo ROLE_ADMIN; el back la pide en `/v1/escaner/canal/**`; después volver a entrar) | ✅ corrida por el dueño en QA | ✅ corrida por el dueño en prod | 2026-12-13 |
| `migration_usuario_submenu_escritura.sql` (tabla `usuario_submenu_escritura`: ✏️ Editar por persona, encima de su perfil; solo agrega una tabla vacía; correrla antes del back; si el back sube primero el login sigue funcionando; después volver a entrar) | ✅ corrida por el dueño en QA (2026-12-14; probada antes 2 veces en MySQL 8 desechable) | ⏳ pendiente | 2026-12-14 |
| `migration_accion_productos_detalle.sql` (3 acciones de Productos `productos/buscar`: `ver-detalle` a todo perfil que ya ve la pantalla, `quitar-imagenes` y `compartir-imagenes-articulos` solo ROLE_ADMIN; solo agrega filas; correrla **antes** del back y del front: sin ella nadie que no sea admin ve el botón «Detalle») | ✅ corrida por el dueño en QA (2026-12-15; verificación: `ver-detalle` → ROLE_ADMIN,ROLE_QA_PRUEBA_17; `quitar-imagenes` → ROLE_ADMIN; `compartir-imagenes-articulos` → ROLE_ADMIN). Antes, probada 2 veces en MySQL 8 desechable | ⏳ pendiente (**antes** del back y del front; después volver a entrar). Pasos: `docs/PASOS_A_PROD_RONDAS_QA_2026-12-15.md` | fix/productos-detalle-buscadores 2026-12-15 |
| `migration_carrito_guardado.sql` (tablas `carrito_guardado` y `carrito_guardado_linea`: carritos que el admin guarda sin cliente con su stock apartado; solo agrega 2 tablas vacías; correrla **antes** del back; sin ella la venta sigue igual y solo «Guardar carrito» da error; no hay que volver a entrar) | ✅ corrida por el dueño en QA (2026-12-22; verificación: 2 tablas). Antes, probada 2 veces en MariaDB 10.11 desechable | ✅ corrida por el dueño en prod (2026-12-22; verificación: 2 tablas), antes de que el back de carritos guardados llegue a prod: las tablas quedan vacías y no cambian nada hasta entonces. Al subir esta función ya no hay que correrla | feature carritos guardados 2026-12-22 |
| `migration_regla_negocio.sql` (tabla `regla_negocio` vacía y pantalla «⚙️ Reglas del negocio» `admin/reglas-negocio` en Sistema, solo ROLE_ADMIN con Ver y ✏️ Editar; correrla **antes** del back; sin ella todo sigue con los valores de fábrica y solo guardar una regla da error; después volver a entrar) | ✅ corrida por el dueño en QA (2026-12-22) en su primera versión, que no daba ✏️ Editar a ROLE_ADMIN (no le quitaba nada: el admin pasa por todo, pero Gestión de roles lo mostraba sin marcar). Falta correr en QA solo el `INSERT INTO rol_submenu_escritura` que se agregó al script (fix/reglas-negocio-editar-admin). Script completo probado 2 veces en MySQL 8 desechable: tabla vacía, 1 submenú, 1 fila de ROLE_ADMIN en `rol_submenu` y 1 en `rol_submenu_escritura`; el INSERT suelto también, 2 veces | ✅ corrida por el dueño en prod (2026-12-25), script completo con el Editar: 0 reglas, 1 pantalla, admin la ve y la edita | feature/reglas-del-negocio 2026-12-22 |
| `migration_menu_desde_la_base.sql` (columnas `submenu.quien_la_ve` y `submenu.en_menu`, la organización del menú en 12 grupos con sus nombres, íconos y orden, y la pantalla nueva `escaner-qr` con los mismos permisos que `escaner-celular`; no borra pantallas ni permisos, solo el grupo vacío «Envíos»; correrla **antes** del back: sin las columnas el back no puede leer el menú y falla hasta el login; después volver a entrar) | ✅ corrida por el dueño en QA (2026-12-22); revisado después en QA: el menú del administrador sale en los 12 grupos y sin sesión solo Inicio, QR y Login. Probada 2 veces en MariaDB 10.11 desechable con `--safe-updates`: 12 grupos, 5 sueltas, 1 pantalla fuera del menú, `escaner-qr` en 2 roles y 1 excepción; la segunda vuelta no cambia nada | ✅ corrida por el dueño en prod (2026-12-22), antes de subir el back | feature/menu-desde-la-base 2026-12-22 |

### Hotfix 2026-12-17 — grupos con el titular cancelado (va directo a prod)

| Script | Qué hace | Prod | QA |
|---|---|---|---|
| `hotfix_titular_cancelado_grupo.sql` (en `src/main/resources/static/`) | Arregla los grupos de pedidos **activos** cuyo titular ya está cancelado (caso #139/#138): el pedido vivo más viejo pasa a pagar y recoger; si no queda ninguno vivo, el grupo se deshace. Anota una línea en observaciones de cada pedido del grupo. Solo cambia datos (no columnas). Idempotente; la última consulta tiene que dar 0. Probado dos veces en MySQL 8 desechable (2026-12-17) | ✅ corrida en prod por el dueño (2026-12-20), con respaldo de `grupo_pedido` y `pedidos` antes; la verificación dio 0 | ✅ corrida en `inventario_key_qa` por el dueño (2026-12-20); la verificación dio 0 |

### Pendiente para prod — lista de lo que hay que correr cuando `dev`/`qa` suban a `main`

> **✅ Verificado el 2026-11-26: las migraciones 11 a la 22 de esta lista YA ESTÁN en prod (`inventario_key`).**
> Se comprobó con `VERIFICAR_MIGRACIONES_PROD.sql` (consultas de solo lectura a `information_schema` y `submenu`): 32 objetos revisados
> (tablas, columnas, llaves y pantallas de corte de caja, grupos de precio, campañas, fletes, reporte por categoría, `tipo_precio`,
> `datos_visibles`, `origen`, `cliente_id`) y **ninguno falta**. Lo comprobado es que existen; no se revisó que `ROLE_ADMIN` tenga
> permiso en cada pantalla nueva. La tabla de abajo se conserva como **orden de referencia** (a quien monte otro ambiente): para prod, esas migraciones ya están corridas.

*(Numeración alineada el 2026-11-26 con la columna `migracion` de `VERIFICAR_MIGRACIONES_PROD.sql`: antes había dos filas «17» y la de `calculo_precio` iba después de `datos_visibles`.)*

Se mantiene al día en cada cambio: cuando algo se corre en prod, se quita de aquí y se marca ✅ en la
tabla de arriba. Orden en que se corren en `inventario_key` (prod), **antes** del deploy del back:

| # | Script | Por qué no puede faltar | Desde |
|---|---|---|---|
| 1 | `migration_entrega_pedido.sql` | La entidad `Pedido` mapea `entregado` y `fecha_entregado`: sin las columnas **truena cualquier consulta de pedidos**. Llena la entrega de los pedidos que ya existen (solo la primera vez) y da de alta `entregar` / `regresar-entrega`. Ya corrida en QA (2026-10-07) | 2026-10-07 |
| 2 | `migration_accion_gastos_admin.sql` | Sin ella el admin no ve el botón para agregar gastos. Ya corrida en QA (2026-10-07) | 2026-10-07 |
| 3 | `migration_tema_jade.sql` | Solo cuando el diseño Jade suba a `main` (cambia cómo se ve la app). Ya corrida en QA (2026-10-07) | 2026-10-01 |
| 4 | `migration_datos_legales.sql` | La entidad `Usuario` mapea `acepto_terminos`: **sin la columna falla el login**. Crea `datos_legales_negocio`. Ya corrida en QA (2026-10-07) | 2026-10-07 |
| 5 | `migration_tema_filtros.sql` | Sin ella el fondo de los filtros funciona (sale de `styles.scss`) pero **no aparece en Personalización** para cambiarlo. Solo agrega 2 filas; no cambia nada que exista. Va después de `migration_tema_jade.sql`. Ya corrida en QA (2026-10-07) | 2026-10-07 |
| 6 | `migration_tema_modal.sql` | Igual que la 5: sin ella el velo detrás de la ventana 🧩 Agregar artículos funciona (sale de `styles.scss`), solo no aparece en Personalización. Agrega 1 fila. Ya corrida en QA (2026-10-08) | 2026-10-08 |
| 7 | `migration_accion_tienda_venta_ver_todos.sql` | Sin ella solo el admin ve en Agregar artículo los modelos sin stock, deshabilitados o dados de baja (los demás roles no pueden recibir el permiso). Agrega 1 acción y se la da al admin. Ya corrida en QA (2026-10-08) | 2026-10-08 |
| 8 | `migration_accion_editar_entrega_direccion.sql` | Solo cambia el **texto** del permiso `editar-entrega` en Gestión de roles a *"Dirección (📍 en la tarjeta)"*, para que diga lo mismo que el botón de la tarjeta (antes "📍 Entrega", se confundía con "📦 Entregar"). Sin ella todo funciona; solo el nombre en Gestión de roles queda viejo. No cambia claves ni quién tiene el permiso: **no hace falta volver a entrar**. **Falta correrla en QA** (se corre cuando el front con el botón "Dirección" esté en QA) | 2026-10-13 |
| 9 | `migration_codigo_postal.sql` | Crea la tabla `codigo_postal`: sin ella falla la consulta de códigos postales. Ya corrida en QA (2026-10-14) | 2026-10-14 |
| 10 | `migration_sesion_refresh_gracia.sql` | Agrega `jti_anterior` y `rotado_en` a `sesion_refresh`: **sin ellas fallan el login y la renovación de sesión**. Ya corrida en QA (2026-10-14) | 2026-10-14 |
| 11 | `migration_submenu_corte_caja.sql` | Da de alta la pantalla `reportes/corte-caja` en `submenu` (mismo grupo que «Reportes de ventas») y se la da solo a `ROLE_ADMIN`. Sin ella el menú no muestra «🧾 Corte de caja» y el guard del front manda a `/tienda/buscar`; el endpoint `GET /v1/reportes/corte-caja` funciona igual. Requiere que el back del corte (`hexagonal/cortecaja`) y el front estén en prod. Ya corrida en QA (2026-11-05). **Después de correrla: volver a entrar** (las pantallas viajan en el JWT) | 2026-11-05 |
| 12 | `migration_calculo_precio.sql` | Crea `producto_calculo_precio` (por pieza: compra, transporte, otros, comisión de tarjeta elegida, margen, precio calculado y precio cobrado, casilla de si se actualizó el «Precio de compra», nota, usuario y fecha; se borra sola si se borra el producto). Sin ella la calculadora de precio funciona igual y solo no se guarda el historial | 2026-11-09 |
| 13 | `migration_grupo_precio_cantidad.sql` | Crea `grupo_precio_cantidad` y `grupo_precio_cantidad_producto` (un producto en un solo grupo: `producto_id` único; se borra solo si se borra el producto) y da de alta la pantalla `productos/grupos-precio` solo a `ROLE_ADMIN`. Sin ella no existen las tablas y los endpoints `/v1/grupos-precio-cantidad` fallan; el cálculo de precio por cantidad (`/v1/precio-cantidad/calcular`) y las ventas siguen funcionando porque los grupos vienen vacíos. **Después de correrla: volver a entrar** (las pantallas viajan en el JWT) | 2026-11-07 |
| 14 | `migration_precio_base_linea_grupo.sql` | Crea `detalle_pedido_precio_grupo` (una fila por línea de pedido cobrada con precio de grupo: el precio que tenía antes; se borra sola si se borra la línea). `detalle_pedidos` NO cambia. Sin ella las ventas y las ediciones funcionan como antes, pero al editar un pedido el precio de grupo **no se recalcula**. Requiere `migration_grupo_precio_cantidad.sql` | 2026-11-07 |
| 15 | `migration_campana.sql` | Crea `campana` y `campana_producto` (un producto no se repite dentro de una campaña; se borra solo si se borra la campaña o el producto) y da de alta la pantalla `productos/campanas` solo a `ROLE_ADMIN`. Sin ella `/v1/campanas` responde 500, pero `GET /v1/campanas/activa` no se usa en ventas todavía y todo lo demás sigue igual (el adaptador revisa si la tabla existe). **Después de correrla: volver a entrar** | 2026-11-07 |
| 16 | `migration_campana_personas.sql` | Crea `campana_persona` (uuid único, datos de contacto, consentimiento) y `campana_persona_pedido` (qué pedido es de quién y cuánto suma a la meta; se borra solo si se borra la persona, la campaña o el pedido). Requiere la 15. Sin ella la Venta directa **ignora la campaña** (no hay códigos ni precio de campaña) y todo lo demás sigue igual | 2026-11-07 |
| 17 | `migration_campana_persona_cliente.sql` | Agrega `cliente_id` y `cliente_sin_registro_id` (NULL, con índices y llaves `ON DELETE SET NULL` hacia `clientes` y `clientes_sin_registro`) a `campana_persona`. Solo agrega. Sin ella el back de campañas **falla al leer personas** (la entidad ya pide las columnas): correrla **antes** de subir el back que la usa. Requiere la 16 | 2026-11-08 |
| 18 | `migration_reporte_categoria.sql` | Crea `reporte_generado` (reportes Excel/PDF que el administrador pide y el back arma en segundo plano: estado, archivo en binario y vencimiento a 7 días; el job nocturno `ReporteLimpiezaScheduler` borra los vencidos). **Sin ella falla pedir el Excel/PDF**; el reporte en pantalla funciona igual. **Ya corrida en QA (2026-11-10). En prod: existe la tabla (verificado el 2026-11-26) y el código del reporte ya está en `main` desde `f8cd64ae` (2026-11-10).** | 2026-11-10 |
| 19 | `migration_tipo_precio_venta.sql` | Agrega `detalle_venta_variantes.tipo_precio` (VARCHAR 12, NULL): a qué precio se vendió cada línea — `VENTA`, `REBAJA`, `CAMPANA`, `GRUPO`, `PROMOCION` u `OTRO`. Idempotente. **Córrela ANTES de desplegar el back** (la entidad ya mapea la columna: sin ella fallan las ventas nuevas). Las ventas anteriores quedan en NULL y el reporte «Ventas» las estima | 2026-11-11 · **en prod verificada el 2026-11-26** (código en `main` desde `ff06dc83`, 2026-11-11) |
| 20 | `migration_flete_lote.sql` | Crea `compra_lote` (viaje de compra: nombre, fecha, flete total, nota), `compra_lote_gasto` (gastos extra opcionales; cada uno «cuenta para cubrir» sí/no) y `compra_lote_producto` (producto del viaje: piezas, costo y flete por pieza; un producto no se repite dentro de un viaje) + la pantalla «Fletes» (`productos/fletes`, solo ROLE_ADMIN, después de «Campañas»). Idempotente. **Fase 1: solo registra**, no toca ventas, stock ni reportes. Sin ella la pantalla Fletes da error al guardar/listar; nada más se rompe | 2026-11-11 · **corrida en QA (2026-11-11); en prod verificada el 2026-11-26** (el código de fletes ya está en `main` desde `5915bc12`, 2026-11-12) |
| 21 | `migration_flete_venta.sql` | Crea `venta_detalle_lote` (de qué viaje de compra salió cada pieza vendida: línea de venta + renglón del viaje + cantidad + flete por pieza; se borra sola si se borra la línea; el renglón del viaje no se puede borrar mientras tenga ventas). Correr **después** de la 20. Idempotente. **Sin ella las ventas siguen igual** y las piezas quedan «sin viaje» | 2026-11-11 · **corrida en QA (2026-11-11); en prod verificada el 2026-11-26** (código en `main` desde `5915bc12`, 2026-11-12) |
| 22 | `migration_pedido_datos_visibles.sql` | Agrega `pedidos.datos_visibles VARCHAR(10) NULL` (`CLIENTE` o `RECEPTOR`; NULL = se muestran los dos). Solo agrega. Sin ella las consultas de pedidos **fallan** (leen la columna): correrla **antes** de subir el back que la usa | 2026-11-16 |
| 23 | `migration_filtros_defecto.sql` | Agrega `configuracion_negocio.filtros_defecto_json` (TEXT, NULL) y da de alta la pantalla `admin/filtros-defecto` solo a `ROLE_ADMIN`. La primera vez deja la categoría JUGUETES en las dos pantallas (nada cambia hoy); idempotente, no pisa lo elegido después. **Sin la columna fallan las consultas de configuración del negocio** (la entidad `ConfiguracionNegocio` ya la mapea): correrla **antes** de subir el back. Ya corrida en QA (2026-12-02). Después: volver a entrar | 2026-12-02 |
| 24 | `migration_abono_anulado.sql` | Crea `abono_pedido_anulado`, agrega `abono_pedido.pago_ref` y la acción `anular-abono` (solo ROLE_ADMIN). La entidad `AbonoPedido` ya mapea `pago_ref`: **sin la columna fallan los abonos**; córrela **antes** de subir el back. Idempotente, solo agrega. Probada 2 veces en base desechable (2026-12-11). Después: volver a entrar | 2026-12-11 |
| 25 | `migration_pantalla_escaner_celular.sql` | Da de alta la pantalla `escaner-celular` (menú Ventas, después de «Venta directa») solo a `ROLE_ADMIN`. Desde el 2026-12-12 el back pide esa pantalla en `/v1/escaner/canal/**`: **sin la migración, solo ROLE_ADMIN puede usar el escáner del celular** (los demás roles reciben 403). Córrela antes de subir el back y vuelve a entrar. Idempotente, solo agrega. Probada dos veces en MySQL 8 desechable (2026-12-12 y 2026-12-13) | 2026-12-12 · **corrida por el dueño en QA y en prod el 2026-12-13** |
| 26 | `migration_usuario_submenu_escritura.sql` | Crea `usuario_submenu_escritura` (✏️ Editar de una pantalla dado o quitado a una sola persona, encima de su perfil; mismo esquema que `usuario_submenu`, se borra sola si se borra la persona o la pantalla). Solo agrega una tabla vacía, idempotente. Córrela **antes** del back; si el back sube primero, el login sigue funcionando con lo del perfil y el log avisa. Probada dos veces en MySQL 8 desechable (2026-12-14), con el índice único y el borrado en cascada comprobados. Después: volver a entrar | 2026-12-14 |
| 27 | `migration_accion_productos_detalle.sql` | Agrega a Productos (`productos/buscar`) las acciones `ver-detalle` (botón «Detalle» y foto de la tarjeta; se da a todo perfil que ya ve la pantalla), `quitar-imagenes` y `compartir-imagenes-articulos` (las dos del Detalle, solo ROLE_ADMIN como hasta hoy). Solo agrega filas, idempotente. Córrela **antes** del back y del front. Probada dos veces en MySQL 8 desechable (2026-12-15). **Corrida por el dueño en QA el 2026-12-15.** Si el front sube sin ella, ni el admin ve el Detalle. Después: volver a entrar. Pasos completos: `docs/PASOS_A_PROD_RONDAS_QA_2026-12-15.md` | 2026-12-15 |
| 28 | `migration_accion_aviso_pedidos_atrasados.sql` | Agrega a Mis pedidos (`pedidos/mis-pedidos`) la acción `aviso-atrasados` (el ⏰ junto al sobre de WhatsApp) y se la da a ROLE_ADMIN. Sin ella el aviso no aparece: `GET /v1/pedidos/atrasados/conteo` contesta 403 y el front lo esconde (no truena nada). Hay que volver a entrar después (los permisos viajan en el token). Corrida dos veces en un MySQL desechable (2026-12-17). **Corrida en QA (`inventario_key_qa`) el 2026-12-17**: la verificación dio 1 fila con `tiene_admin = 1`; después de volver a entrar sale ⏰ 30. Falta en prod (antes del back). | 2026-12-17 |
| 29 | `migration_dinero_al_cancelar.sql` | Crea `salida_dinero` (dinero que se le regresó al cliente al cancelar) y `saldo_a_favor_movimiento` (saldo a favor del cliente, con signo). Solo crea dos tablas vacías; no toca permisos (no hay que volver a entrar). Córrela **antes** del back: si el back sube primero, cancelar funciona como antes y el mensaje dice «No quedó registrado». Corrida dos veces en MySQL 8.4 desechable (2026-12-17): verificación = 2 filas, saldo 200 − 50 = 150, y los CHECK (un solo dueño, monto ≠ 0) y la llave a `pedidos` rechazan lo que deben. **Corrida en QA (`inventario_key_qa`) el 2026-12-17**: la verificación dio las 2 tablas (`saldo_a_favor_movimiento` y `salida_dinero`). Falta en prod (antes del back). | 2026-12-17 |
| 30 | `migration_devolucion_parcial.sql` | Crea `pieza_danada` (piezas que el cliente regresó dañadas: no vuelven al stock y cuentan como pérdida a lo que costaron) y agrega a Mis pedidos la acción `devolver-articulos` (botón «↩ Devolver artículos»), solo para ROLE_ADMIN. Solo agrega; no toca pedidos, ventas, stock ni dinero. Hay que volver a entrar después (los permisos viajan en el token). Córrela **antes** del back y del front; necesita la #29. Corrida dos veces en MySQL 8 desechable (2026-12-18): verificación = 1 fila con `tabla_creada = 1` y `tiene_admin = 1`, la segunda vez no duplica, y el CHECK (cantidad 0) y la llave a `pedidos` rechazan lo que deben. Corrida en QA el 2026-12-18 (trece; verificación: `devolver-articulos`, `tabla_creada = 1`, `tiene_admin = 1`). Falta correrla en prod. | 2026-12-18 |
| 31 | `migration_cliente_baja.sql` | Agrega `clientes.activo` (TINYINT, NOT NULL, default 1: todos los de hoy quedan activos) y `clientes.fecha_baja` (DATETIME NULL), y la acción `baja-cliente` en Clientes (`clientes/buscar`) solo para ROLE_ADMIN. Dar de baja **no borra nada**: el cliente deja de salir en Clientes y Venta directa, no recibe correos que no sean de una compra, su cuenta se desactiva y su nombre se ve como «Cliente dado de baja» en ventas, pedidos, tickets y reportes (el nombre real sigue en la base). La entidad `Cliente` ya mapea las columnas: **córrela antes del back** o falla todo lo que lee clientes. Idempotente, solo agrega. Corrida dos veces en MySQL 8.4 desechable (2026-12-25): verificación = `columnas_nuevas = 2`, `activos = total_clientes`, `tiene_admin = 1`; la segunda vez no duplica. Después: volver a entrar. Corrida en QA el 2026-12-25 (trece; verificación: `baja-cliente`, `columnas_nuevas = 2`, 40 de 40 activos, `tiene_admin = 1`) y en prod el 2026-12-25 (trece; `columnas_nuevas = 2`, 28 de 28 activos, `tiene_admin = 1`). En prod no afecta al código de hoy: la entidad no mapea las columnas y el único INSERT nativo a `clientes` nombra sus columnas, así que `activo` toma el default 1. | 2026-12-25 |
| 32 | `migration_api_key.sql` | Crea `api_key` y `api_key_bitacora` y da de alta la pantalla «API keys» (`admin/api-keys`) solo para ROLE_ADMIN. Solo agrega. Córrela **antes** del back. Corrida dos veces en MySQL 8.0 desechable con `--safe-updates` (2026-12-29): verificación `tablas = 2`, `pantalla = 1`, `admin_ve = 1`, `admin_edita = 1` las dos veces. Después: volver a entrar. ✅ Corrida en prod (confirmó el dueño, 2026-12-30). 🕓 QA: sin confirmar. | 2026-12-29 |
| 33 | `migration_correo_enviado.sql` | Crea `correo_enviado`. Solo agrega. Córrela **antes** del back; sin ella los correos salen igual, pero no se anotan. Corrida dos veces en MySQL 8.0 desechable (2026-12-29): `tabla_creada = 1`. ✅ Corrida en prod (confirmó el dueño, 2026-12-30). 🕓 QA: sin confirmar. | 2026-12-29 |

Después de correrlas: **volver a entrar** (los permisos viajan en el JWT) y revisar con las consultas
de verificación que trae cada script al final.

**✅ El límite de encabezados de 64 KB ya está en `main` desde el 2026-10-07 (`282a530`).** Se subió
como hotfix porque en prod pasó lo mismo que en QA (ver Incidente 3 de `PASOS_SUBIDA_2026-10-07.md`).
La regla sigue: ningún script de permisos en un ambiente cuyo back no tenga ese límite.
El 2026-10-07 QA dejó de responder (400 a todo, con "blocked by CORS" en la consola) justo después de
correr `migration_entrega_pedido.sql`, `migration_accion_gastos_admin.sql` y
`migration_accion_pedidos_filtros_y_cobro.sql`: el token del admin lleva todas sus pantallas y acciones,
pasó de 8 KB y Tomcat lo rechazaba antes de llegar a la app. Arreglo:
`server.max-http-request-header-size: 64KB` en `application.yml`. En prod pasa lo mismo si se corren
esos scripts con el back viejo. Además, en la VPS, agregar `large_client_header_buffers 4 32k;` al
bloque `server` de `/etc/nginx/sites-available/backend` (prod) y `/etc/nginx/sites-enabled/backend-qa`,
y `sudo nginx -t && sudo systemctl reload nginx` (nginx corta cada encabezado en 8 KB por default).

**Ya en prod sin bajar todavía a `qa`/`dev`:** el hotfix "Crear artículos" (`f5ad4fb` en `main`,
2026-10-06) y el hotfix del 400 en 🧩 Productos (`282a530` en `main` y `161c0d4f` en `master`,
2026-10-07; al bajarlo, en `application.yml` ya está el límite de 64 KB en `dev`/`qa`: queda una
sola vez). Al bajarlo con merge: en `VarianteServiceImpl` gana lo de `dev` (ya heredaba del modelo
desde el 2026-09-30, solo cambia un comentario); en `CrudAbstractServiceImpl.typeError()` gana lo de
`main` (`dev` todavía dice "El codigo postal ya existe" para cualquier restricción de la base).

**Las tres de 2026-09-22** dan de alta los permisos de los botones nuevos: los del detalle de
pedido (`cambiar-tipo`, y `agregar-articulo`/`cambiar-articulo`/`quitar-promocion`) y los de
boletos de rifa agrupados (`cargar-boletos-agrupado`/`agregar-participacion`/`quitar-participacion`).
Sin correrlas, esos endpoints responden **403 a todo el mundo, incluido el admin**. La lista completa con los comandos
y la consulta de verificación está al final de `PRUEBAS_QA_STOCK.md`, sección
**"Scripts que hay que ejecutar"**.

Recordar que después de correrlas hay que **volver a entrar**: los permisos viajan dentro del JWT y
un token viejo no trae la autoridad nueva.

`migration_mensaje_directo.sql` crea `mensaje_directo_social` y `mensaje_directo_pausa`, las del bot
de mensajes directos de Instagram. Antes no existían en ninguna base, así que ese bot nunca contestó:
las respuestas por DM que recibían los clientes eran las automáticas de Meta Business Suite. Si
las dos quedan prendidas, el cliente recibe dos respuestas.

`migration_precio_variante.sql` agrega `variantes.precio_venta` y `variantes.precio_rebaja` (NULL =
el artículo usa el precio del producto): el 💲 de la card ahora cambia el precio de **un** artículo.
**Correrla antes del deploy**: la entidad `Variantes` ya mapea las dos columnas y sin ellas falla
cualquier consulta de artículos. Es idempotente y no mueve ningún precio.

`migration_usar_descuento_variante.sql` agrega `variantes.usar_descuento` (R8 del dominio precio:
el check "Precio descuento" del 💲 hace que el artículo se venda al descuento). **Correrla antes del
deploy**: la entidad `Variantes` ya mapea la columna y sin ella falla cualquier consulta de artículos.
Idempotente, no cambia ningún precio (todos nacen en 0). Probada dos veces en MySQL 8 local, también
con `--safe-updates`. **Ya corrida en qa y en prod** (prod 2026-09-30: columna creada,
0 artículos con descuento activo): el back con R8 ya puede desplegarse a prod sin romper consultas.

`datos_prueba_qa_catalogo.sql` crea 200 productos y 400 artículos de prueba (código de barras
`2099000000001`–`2099000000200`, marca "Prueba QA") para probar ventas, pedidos y tienda en QA.
Cada INSERT exige `DATABASE() = 'inventario_key_qa'`, así que en prod no hace nada. Reusa imágenes
de productos reales (no crea ni borra imágenes). `limpiar_datos_prueba_qa_catalogo.sql` los da de
baja y quita sus ligas de imagen. Ambos probados en MySQL 8 local antes de entregarlos.

`migration_accion_pedidos_filtros_y_cobro.sql` pone al día los permisos de **Mis pedidos** en
Gestión de roles (2026-10-06): da de alta 9 acciones para los bloques nuevos de ⚙️ Filtros (solo a
ROLE_ADMIN), corrige etiquetas y categorías de las viejas ("Normal" → "Contado", "Registrar abono" →
"Abonar y liquidar" porque también son los botones de la card) y renumera el `orden` para que
Gestión de roles no parta ni repita grupos. **Correrla antes o junto con el deploy del front**: el
front ya pide esas acciones, y sin ellas el administrador deja de ver los bloques nuevos hasta que se
corra y vuelva a entrar. Apaga Safe Updates solo durante el script. Probada dos veces en MySQL 8 local
con `--safe-updates`, sobre el catálogo de acciones reproducido con las migraciones anteriores, y con
un rol extra que conserva sus casillas.
**Prod (2026-10-06): se corrió antes de que el front nuevo llegue a `main`.** No rompe nada: prod
sigue usando las mismas claves (`filtro-normal`, `abonar`, `cobrar`...), que no cambian; las 9
acciones nuevas quedan dadas de alta sin que el front de prod las use. Lo único que se nota es en
Gestión de roles: los textos ya describen el panel ⚙️ Filtros y el cobro desde la card, que en prod
todavía no existen ("Filtro: Contado" es el botón "🛒 Normal" de prod). Se empareja solo cuando suba
el front. **No hay que volver a correrla** cuando se promueva a `main`.

`migration_tema_jade.sql` deja el diseño **Jade** por default: respalda `tema_variable` en
`tema_variable_bkp_20261001` (solo la primera vez), da de alta 32 variables nuevas (letra, tamaños,
botones, dorado, cristal, sombras, `estilo`) y pone las 27 que ya existían en los valores de Jade.
**Sí cambia cómo se ve la app** (es el objetivo); con un front viejo cambia los colores pero no la
letra. Correrla junto con el deploy del front de la rama. Probada dos veces en MySQL 8 local con
`--safe-updates`; trae al final las consultas para volver al diseño de antes (probadas: dejan las
filas idénticas). Ver la skill `diseno-componentes`, sección 0.

`limpiar_datos_e2e_qa.sql` da de baja (nunca DELETE) los modelos y artículos que crean las pruebas
automáticas de `e2e/` en el front: código de barras exactamente `E2E` + 13 dígitos. Solo actúa en
`inventario_key_qa`. Probado en MySQL 8 local dos veces, con Safe Updates, y con señuelos
(`E2EABC`, `7501234E2E00000`) que no toca.

`migration_mensaje_directo_mid.sql` agranda `mid` y `respuesta_mid` de `mensaje_directo_social` a
`VARCHAR(512)`: los ids de mensaje de Instagram miden ~180 caracteres y el primer mensaje directo de
Instagram que llegó a QA no se pudo guardar (`Data too long for column 'mid'`).

`backfill_estado_pedido_tipo.sql` repara pedidos a crédito cuyo `estado_pedido` quedó desfasado del
`tipo_pedido` (bug corregido en `PedidoServiceImpl.cambiarTipoPedido`, 2026-09-29). Solo toca filas
donde ambas columnas son tipos de crédito (APARTADO/FIADO) y no coinciden; no toca pedidos pagados,
entregados ni cancelados, y es idempotente. **Ejecutada en `inventario_key_qa` el 2026-09-29 (encontró
1 fila y la corrigió, verificación final = 0 pendientes).** **Ejecutada en `inventario_key` (prod) el
2026-09-30: no encontró filas desfasadas (0 cambios, verificación = 0).**

`backfill_variantes_carga_rapida.sql` repara los artículos que la Carga rápida dejó vacíos antes
del hotfix del 2026-09-22 (ver CAMBIOS_FRONT.md). Copia del producto a la variante solo las columnas
que estén vacías — descripción, color, marca, contenido neto y categoría — así que no pisa nada que
se haya escrito a mano y correrla dos veces no hace daño. **No toca stock**, ni el del producto ni
el de la variante: el descuadre de inventario es otro problema y se decide producto por producto.
Correrla primero en `inventario_key_qa` (cubre dev y qa), validar con sus consultas de verificación,
y recién entonces en prod.

`migration_submenu_ayuda_contextual.sql` da de alta el permiso **Ayuda contextual**, el que
decide qué roles ven el icono "?" que explica cada pantalla del admin. Es idempotente (todos sus
INSERT llevan `NOT EXISTS`), así que volver a correrla no duplica nada.

**Confirmado el 2026-09-17:** se corrió en qa y en prod, y quedó sin efecto en ambas. Volver a correrla hoy tampoco cambia nada ni duplica: su `NOT EXISTS` sobre `ruta = 'ayuda-contextual'` ya encuentra la fila que insertó la versión `_fix`. Se deja anotada en vez de borrarla porque es el rastro de por qué el permiso no aparecía.

**⚠️ No surtió efecto — usar `migration_submenu_ayuda_contextual_fix.sql` en su lugar.** El
INSERT original colgaba de una fila ancla (`WHERE gr.ruta = 'gestion-menu/roles'`): como en esta
base no existe esa fila, el `INSERT ... SELECT` insertó **0 filas sin marcar error**, así que se
dio por corrida y el permiso nunca apareció en Gestión de roles. La versión `_fix` no depende de
ninguna fila ancla (inserta siempre una vez, y si no hay grupo "Sistema" la deja sin grupo) y
trae consultas de diagnóstico y de verificación comentadas al principio y al final.

**Lección para las próximas migraciones:** un `INSERT ... SELECT ... FROM tabla WHERE <ancla>`
falla en silencio si el ancla no existe. Cuando la fila a insertar sea obligatoria, usar
`FROM (SELECT 1) AS dummy` y dejar la condición solo en el `NOT EXISTS` de idempotencia, y
cerrar siempre con un `SELECT` de verificación que deba devolver al menos una fila.

Recordar el mapeo de bases: `dev` y `qa` apuntan ambas a `inventario_key_qa`, `main` a
`inventario_key`. Correrla en "qa" cubre dev y qa a la vez.

**Lección — tabla de una sola fila con id fijo (2026-09-30):** si una tabla guarda una sola fila
con `id` fijo (p. ej. `tiktok_token`, id=1) y su columna es `id INT PRIMARY KEY` sin AUTO_INCREMENT,
la entidad **no puede heredar `BaseId`**: su `@GeneratedValue(IDENTITY)` hace que Hibernate mande el
INSERT sin id y MySQL falla con "Field 'id' doesn't have a default value". La entidad lleva su propio
`@Id` asignado. En QA no se notó porque la fila ya existía; tronó en prod, la primera vez que hubo
que insertarla.

### Regla — ningún script SQL se entrega sin haberlo corrido

Antes de pasar cualquier `.sql` (migración, backfill o datos de prueba), leer
**`ESPECIFICACIONES_AMBIENTES.md`** (versión de MySQL, diferencias entre entidades y base real,
convenciones de datos) y seguir su checklist (sección 5): correrlo en una base desechable con el
esquema real, dos veces, y con consultas de verificación. Si falta un dato del ambiente, se le pide
al usuario con la consulta que trae ese documento; no se supone.

**Por qué:** el 2026-09-29 se entregó un script de 200 productos de prueba escrito de memoria:
usaba columnas que no existen (`producto.codigo`, `creacion`, `palabra_clave.palabra`…) y todos sus
INSERT fallaban. No dañó nada porque MySQL rechaza la sentencia completa, pero se corrió en la base
de QA confiando en que estaba revisado.


