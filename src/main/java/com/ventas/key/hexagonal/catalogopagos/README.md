# catalogopagos — Comisiones, IVA y meses sin intereses editables (2026-12-22)

Parte de «⚙️ Reglas del negocio». Antes `tarifa_terminal`, `iva_terminal`, `meses_intereses` y `pagos_y_meses` solo se
cambiaban en la base. No hay tabla nueva.

## Reglas del dominio
- **CP1** Una comisión va de 0 a 50 %; un IVA de 0 a 30 %; se guardan con 2 decimales.
- **CP2** Un plan es de 1 a 48 pagos y lleva nombre (1–100 letras).
- **CP3** Comisión e IVA van juntos en un plan: los dos o ninguno.
- **CP4** Al poner o cambiar un plan en una forma de pago, existe su combinación forma-comisión-IVA en `detalle_pagos`
  (la venta la busca).
- **CP5** Después de cualquier cambio se limpian las cachés de pagos (al terminar la transacción).
- Nada se borra: un plan que ya no se usa se renombra o se deja.

**Cuidado:** los reportes de comisión (`ComisionDelCatalogoDePagos`) se calculan con el catálogo de hoy. Cambiar el
porcentaje de una comisión cambia también los reportes de ventas pasadas; para que cambie solo desde hoy, se agrega una
nueva y se pone en los planes. La pantalla lo avisa.

Endpoints: `/v1/catalogo-pagos` (ver `docs/018_CAMBIOS_FRONT.md`).
