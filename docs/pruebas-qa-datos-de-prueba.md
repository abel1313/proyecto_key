# Pruebas de QA: el botón 🧪 da de alta lo que la prueba necesita

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

## Regla — cada prueba de QA trae su botón 🧪 que da de alta lo que necesita (2026-10-13)

Pedido del dueño: *"que ya estén los pedidos de las pruebas como los pedí… dar de alta lo que se
necesita para las pruebas"*.

- **Ninguna prueba de `PRUEBAS_PENDIENTES_*.md` le pide al dueño que busque, anote o arme datos.** Si
  su "Antes de empezar" necesita algo en un estado dado (un artículo de $100, un modelo deshabilitado,
  un Ir pagando con $40, un pedido cancelado…), la prueba lleva su botón **🧪 Preparar prueba N**
  (Sistema → 🗑️ Limpiar caché → 🧪 Datos de prueba) y el documento dice *"toca 🧪 Preparar prueba N"*
  con la tabla de lo que crea. También existe **🧪 Preparar todas las pruebas**.
- Pedidos, ventas y abonos salen de los **servicios reales**, nunca de un `INSERT`. El catálogo, del
  generador de prueba y solo sobre modelos de marca "Prueba QA". Solo funciona en `inventario_key_qa`.
- **El nombre exacto de la prueba va en la venta (R20):** el cliente de cada pedido se llama "Prueba 24 K4" y los
  modelos "QA Prueba 17 Art-A". El documento de pruebas busca esos nombres, nunca una clave suelta (K4) ni nada de
  menos de 3 letras (regla de los buscadores).
- **Si una prueba sale mal se reinicia (R21):** tocar **🧪 Preparar prueba N** otra vez quita lo de esa prueba
  (pedidos cancelados con el servicio real, modelos dados de baja; nada se borra) y la vuelve a crear. **🗑 Quitar**
  solo quita.
- **También rifas, códigos de compra y usuarios de prueba (R23, 2026-10-14):** si una prueba pide "un usuario con tal rol",
  el 🧪 crea `qa.prueba{N}` con el rol `ROLE_QA_PRUEBA_{N}` y los permisos exactos; **la contraseña nunca la pone ni
  la muestra el código**: el documento dice *"Sistema → Usuarios → qa.pruebaN → Resetear contraseña"*.
- Cómo se agrega una prueba: skill **`preparar-prueba`**. Reglas: `hexagonal/datosprueba/README.md` (R16–R23).
- **Cuando el dueño pida "dame el caso", "la prueba", "lo que falta y lo que llevo" o "no entiendo el paso N"**: skill **`dar-el-caso`**. El caso se da **completo en el chat**, cada paso con *Dónde* (menú → submenú → pantalla), *Haz* (botón exacto y valor a escribir) y *Debes ver* (texto exacto), con ✅ en lo que ya pasó. Nunca una tabla de títulos ni "sigue el documento" (pedido del 2026-10-14).
- **Al terminar cualquier cambio, y antes de decir "ya quedó documentado" o de ofrecer "sube"**: skill **`documentar`** (qué documento recibe cada cosa —`CAMBIOS_FRONT.md`, `TESTS_PENDIENTES.md`, `PLAN_*.md`, `PRUEBAS_PENDIENTES_*.md`, README del dominio, inventario de tablas, registro de migraciones, bitácora de trámites— con su formato y el checklist). Reúne las reglas de documentación de este archivo; si chocan, gana este archivo.


