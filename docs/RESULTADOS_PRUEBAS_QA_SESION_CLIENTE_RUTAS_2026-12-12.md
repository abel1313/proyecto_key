# Resultados — pruebas con sesión de cliente (2026-12-12)

Resultados de `docs/PRUEBAS_QA_SESION_CLIENTE_RUTAS_2026-12-12.md`, corridos en **QA**
(`https://qa.shop.novedades-jade.com.mx`) con la cuenta de cliente **C1** (`qa.reg.01`). El dueño escribió la
contraseña en el formulario seguro; aquí no se anota.

**Cómo leer cada prueba:**
- **Se tenía que hacer:** lo que pide el documento de pruebas.
- **Se hizo:** lo que hice de verdad, paso a paso.
- **Se encontró:** lo que salió. ✅ salió como debía · ❌ falla · ⚠️ funciona pero hay algo que revisar · ⏸️ no se pudo probar.

Horas en hora de México (UTC-6).

---

## A. Entrar como cliente y ver qué se ve

### A1. Entrar — ✅
- **Se tenía que hacer:** iniciar sesión con C1 y llegar a la tienda sin errores.
- **Se hizo:** abrí `/login`; el dueño llenó usuario y contraseña en el formulario seguro y se envió (15:50).
- **Se encontró:** entró directo a `/tienda/buscar` con el menú de cliente y la lista de artículos. Sin errores en pantalla.

### A2. Menú del cliente — ✅
- **Se tenía que hacer:** ver que el menú lateral solo tenga opciones de cliente.
- **Se hizo:** leí todas las opciones del menú lateral.
- **Se encontró:** 🏠 Inicio, 🛍️ Tienda, 📋 Mis pedidos, 🌹 Ramos de flores / Arma tu ramo, 📣 Promociones activas,
  ❤️ Favoritos, 💬 Chat, 📱 QR, botón de tema y el botón de la cuenta abajo. **Ninguna** opción de administración.

### A3. Recargar en la tienda — ✅
- **Se tenía que hacer:** recargar (F5) y seguir con sesión.
- **Se hizo:** cada prueba de las secciones A y C abre la dirección escrita a mano, que recarga toda la app.
- **Se encontró:** la sesión se mantuvo en todas las recargas; nunca regresó al login.

### A4. Abrir `/login` con sesión — ✅
- **Se tenía que hacer:** que con sesión no deje ver el login.
- **Se hizo:** escribí `/login` en la barra.
- **Se encontró:** me regresó a `/tienda/buscar`.

### A5. Abrir `/usuarios/registrar` con sesión — ✅
- **Se tenía que hacer:** que con sesión no deje ver el registro.
- **Se hizo:** escribí `/usuarios/registrar` en la barra.
- **Se encontró:** me regresó a `/tienda/buscar`.

---

## C. Rutas de administración escritas a mano

**Se tenía que hacer (todas):** escribir la dirección y que regrese a `/tienda/buscar` sin mostrar nada de administración.

| # | Se hizo: abrí… | Se encontró |
|---|---|---|
| C1 | `/productos/buscar` | ✅ regresó a `/tienda/buscar`, no se vio nada de productos |
| C3 | `/ventas/venta` | ✅ regresó a `/tienda/buscar` |
| C11 | `/admin/negocio` | ✅ regresó a `/tienda/buscar` |
| C13 | `/clientes/mostrar/1` | ✅ regresó a `/tienda/buscar` |

---

## Hallazgos

(Se van agregando conforme salen.)
