# reglasnegocio — «⚙️ Reglas del negocio» (2026-12-22)

Pedido del dueño: «que todo lo que tenemos sea configurable». Lo que estaba fijo en el código ahora se cambia en
Sistema → ⚙️ Reglas del negocio, sin desplegar.

## Reglas del dominio
- **RN1** Cada regla tiene un valor de fábrica: el que tenía el código. Sin fila en `regla_negocio`, vale ese.
- **RN2** Un número entero tiene su mínimo y su máximo (ej. días para recoger 1–30); fuera de rango → 400.
- **RN3** Sí/No solo acepta `true` o `false`.
- **RN4** Un texto no puede quedar vacío ni pasar su largo; la presentación del bot tiene que seguir diciendo que es
  virtual o automático (regla de Meta y del dueño: nunca dice que es una persona).
- **RN5** Si lo guardado ya no es válido (alguien lo cambió en la base a mano), se usa el de fábrica.
- **RN6** Leer nunca falla: si la tabla no existe todavía, todo sale de fábrica (la venta y los schedulers siguen).
- «Volver al de fábrica» borra la fila.

## Qué se puede cambiar
| Grupo | Regla | Fábrica |
|---|---|---|
| Pedidos | `DIAS_PARA_RECOGER` | 3 |
| Pedidos | `DIAS_PARA_ATRASAR_SIN_FECHA` | 2 |
| Pedidos | `MESES_PARA_CANCELAR_PENDIENTE` | 1 |
| Pedidos | `PORCENTAJE_ANTICIPO_FLORES` | 50 |
| Pedidos | `PAGO_EN_LINEA_CLIENTES` | No |
| Revisión | `DIAS_AVISO_SIN_ENTREGAR`, `DIAS_DEUDA_VENCIDA`, `DIAS_REVISION_POR_DEFECTO` | 14, 30, 90 |
| Automáticos | `MINUTOS_CERRAR_CHAT_INACTIVO`, `SEGUNDOS_ESPERA_CHAT_HUMANO` | 5, 25 |
| Textos | `TEXTO_GRACIAS_TICKET`, `TEXTO_GARANTIA_TICKET`, `PRESENTACION_WHATSAPP`, `PRESENTACION_REDES`, `AVISO_CHAT_EN_VIVO` | los de siempre |

Se dejaron fijos a propósito: tiempos de seguridad (tokens, intentos de login), las horas de gracia del cliente sin
registro y la espera del modo bot.

## Piezas
- `dominio/modelo/ReglaDelNegocio`: el catálogo de reglas con su validación (sin Spring).
- `aplicacion/servicio/ReglasDelNegocioService`: consultar y cambiar.
- `infraestructura/salida/persistencia/ReglasGuardadasAdapter`: lee con JdbcTemplate (una tabla que falta no marca la
  transacción de quien pregunta) y guarda 60 s en memoria; escribe con `IReglaNegocioRepository`.
- `infraestructura/salida/bots/PresentacionesDeLosBots`: cada 60 s, y justo al guardar, pasa las presentaciones a los bots.
- `infraestructura/entrada/rest/ReglasDelNegocioController`: `/v1/reglas-negocio` (ver `docs/018_CAMBIOS_FRONT.md`).

Tabla: `regla_negocio` (`migration_regla_negocio.sql`).
