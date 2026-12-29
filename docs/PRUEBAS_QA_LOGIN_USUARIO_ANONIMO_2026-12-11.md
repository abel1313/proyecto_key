# Pruebas del login — lo que puede hacer un usuario anónimo (2026-12-11)

**Para qué es:** comprobar, paso a paso, todo lo que una persona **sin sesión** puede hacer desde la pantalla de
**Login** y las pantallas que salen de ella, y dejar anotado lo que no sale como se espera.

**De dónde salió (revisado en el código, no de memoria):**
- Front: `login-form` (`/login`), `olvide-password` (`/login/olvide-password`), `verificar-correo`
  (`/login/verificar-correo`), `add-usuarios` en modo registro (`/usuarios/registrar`), y los guards
  `UsuariosGuard` y `AuthGuard`.
- Back: `AuthController` (`/v1/auth/...`), `LoginRateLimiterService`, `PasswordResetService`,
  `UsuarioVerificacionService`, `RegistroService`, `RegistroRequest`, `SecurityConfig` (líneas 250-253).
- Antecedente: `docs/144_SEGURIDAD_AUTH.md` (auditoría de seguridad del login, 18 hallazgos).

---

## Cómo se usa este documento

- Cada prueba tiene **Haces** (lo que haces) y **Debes ver** (lo esperado).
- Marca `[x]` cuando salga como dice. Si **algo sale distinto, está mal**: escribe debajo `💬` con lo que
  hiciste, lo que esperabas, lo que salió (texto exacto en pantalla, código HTTP si lo ves) y la hora.
- Si el 💬 es un error real, se pasa a **"Hallazgos"** (al final) con su número.
- Las pruebas marcadas **⚠️ A observar** son diferencias entre front y back que se ven **leyendo el código**; no
  sé si ya las has visto en pantalla. Ahí lo importante es anotar **qué pasa de verdad**.

## Antes de empezar (para todo el documento)

| Qué | Detalle |
|---|---|
| Ambiente | QA: front del QA + API `https://qa.backend.novedades-jade.com.mx/mis-productos` (`docs/043_ESPECIFICACIONES_AMBIENTES.md`) |
| **⚠️ El límite de intentos está APAGADO en QA** | `application-qa.yml` trae `seguridad.rate-limit-habilitado: false`. En QA **nunca** saldrá el "429 / Demasiados intentos". Las pruebas de la sección **F** solo sirven en un ambiente con el límite encendido (dev local o prod). En QA lo que se comprueba es que **no bloquee** |
| Sin sesión | Abrir una **ventana de incógnito** nueva (sin token guardado y sin cookie). Cada vez que una prueba diga "sin sesión", cerrar y abrir otra incógnito |
| Cuentas de prueba | **C1** cuenta normal con correo verificado · **C2** cuenta con el correo **sin verificar** (se crea en la sección D) · **C3** cuenta **deshabilitada** (Sistema → Usuarios, desmarcar Habilitado) · **C4** cuenta con contraseña temporal (Sistema → Usuarios → Resetear contraseña) · **ADMIN** (el admin entra aunque no haya verificado correo) |
| Correo real | Para D, E y F2 hace falta un buzón al que puedas entrar (el código de 6 dígitos llega por correo) |
| Herramienta para las pruebas de API | `curl` o Postman. Todas las URLs van con `/v1/auth/...` al final de la API de QA |

> Los nombres de pantalla, botón y mensaje de abajo se copiaron de los `.html` / `.ts` del front y de los
> `.java` del back. Si en tu pantalla se ve distinto, **gana tu pantalla**: anótalo en 💬.

---

## A. Pantalla de Login: qué se ve sin sesión

**Ruta:** `/login` (pantalla `login-form`). Los guards `CarritoGuard` y `UsuariosGuard` van antes.

### A1. Abrir el login sin sesión
| Haces | Debes ver |
|---|---|
| Incógnito → abrir `/login` | Pantalla dividida: a la izquierda 3 imágenes (las de presentación tipo `LOGIN`; si no hay, 3 imágenes de respaldo) con la leyenda **Bolsas Key · Tu tienda de moda y accesorios**; a la derecha el formulario |
| Mirar el encabezado | Ícono de bolsa, **Bolsas Key**, texto **Inicia sesión para continuar** |
| Mirar debajo del encabezado | Una línea con el estado del negocio: **¡Local abierto! Puedes comprar hasta las X** si está abierto, o **Local cerrado — abrimos a las X** si está cerrado. Las horas con a.m./p.m. Si el admin nunca configuró horario: **Local abierto** / **Local cerrado por ahora** |
| Mirar el formulario | Campos **Usuario** (placeholder *Ingresa tu usuario*) y **Contraseña** (*Ingresa tu contraseña*) con el ojito; botón **Entrar**; enlaces **¿Olvidaste tu contraseña?** y **¿No tienes cuenta? Regístrate aquí** |
| Mirar al fondo | Mapa/dirección del local y los íconos de WhatsApp, Facebook, Instagram, TikTok **solo de las redes que estén configuradas** |

❌ Está mal si: la pantalla queda en blanco o sin estilos, el estado del negocio sale con hora de 24 h (`18:00`)
o con `null`, sale un ícono de red social sin link configurado, o el login pide token para abrirse.

### A2. El login no se rompe si fallan los datos de adorno
Los endpoints de estado del negocio, contactos e imágenes son públicos y el código **los ignora si fallan**.
| Haces | Debes ver |
|---|---|
| En las herramientas del navegador (pestaña Red) bloquear las peticiones a `negocio/estado`, `negocio/contactos` y `presentacion/` y recargar | El login abre igual; sin línea de estado, sin redes, con las 3 imágenes de respaldo. Se puede escribir y entrar |

### A3. Modo noche
| Haces | Debes ver |
|---|---|
| Poner la app en modo noche y abrir `/login` | Fondo animado azul (malla). Se lee todo: etiquetas, campos, enlaces, mensajes de error |
| Navegador sin WebGL (o desactivarlo) | Sin fondo animado, pero el login funciona (el código lo deja pasar a propósito) |

### A4. Botón Entrar con campos vacíos
| Haces | Debes ver |
|---|---|
| Dejar Usuario o Contraseña vacíos | **Entrar** deshabilitado (gris, no hace nada al tocarlo) |
| Escribir solo espacios en ambos | ⚠️ A observar: el formulario solo exige "no vacío" (`Validators.required`), así que con espacios el botón **sí** se habilita. Anota qué responde el servidor (esperado: no entra, mensaje de error) |

### A5. Ojito de la contraseña
| Haces | Debes ver |
|---|---|
| Escribir una contraseña y tocar el ojito | Se ve el texto; el ícono cambia a ojo tachado. Al tocar otra vez se oculta |

---

## B. Entrar con usuario y contraseña (`POST /v1/auth/login`)

Éxito → el front guarda el token, **limpia el carrito** y manda a `/productos/buscar`.

### B1. Credenciales correctas (C1)
| Haces | Debes ver |
|---|---|
| Usuario y contraseña de C1 → **Entrar** | Mientras responde, **Entrar** queda deshabilitado (no se puede mandar dos veces). Luego navega a `/productos/buscar` y el menú lateral muestra las opciones del rol |
| Ver cookies (herramientas → Aplicación) | Cookie del refresh token, `HttpOnly`, ruta que termina en `/v1/auth` |
| Ver el `localStorage` / `sessionStorage` | El **refresh token no aparece** (solo está en la cookie). El access token vive en memoria/almacén del front |

### B2. Mayúsculas en el usuario
| Haces | Debes ver |
|---|---|
| Entrar escribiendo el usuario de C1 en MAYÚSCULAS (si el login de la base no distingue) | Anota qué pasa. (El limitador sí trata `Admin`, `ADMIN` y `admin` como el mismo usuario; si la base distingue o no, no lo sé: **verifícalo y anótalo**) |

### B3. Contraseña incorrecta
| Haces | Debes ver |
|---|---|
| Usuario de C1 + contraseña mala → **Entrar** | Cuadro rojo bajo la contraseña: **Usuario o contraseña incorrectos**. No navega. **Entrar** vuelve a habilitarse |
| Repetir con un **usuario que no existe** | **El mismo mensaje exacto** (no debe revelar si el usuario existe) |

❌ Está mal si los dos mensajes son distintos, o si el mensaje dice "usuario no encontrado", o si el campo de contraseña queda con el texto visible.

### B4. Usuario o contraseña con caracteres raros
| Haces | Debes ver |
|---|---|
| Usuario `' OR '1'='1` y contraseña cualquiera | Mismo mensaje de B3. Sin error de servidor |
| Usuario `<script>alert(1)</script>` | Mismo mensaje de B3. **No** sale ninguna ventana de alerta |
| Usuario de 101 caracteres | El servidor lo rechaza (máximo 100). Anota qué se ve en pantalla (el front solo sabe mostrar el mensaje genérico) |
| Contraseña de 1 o 2 caracteres (mínimo del login = 3) | Rechazada; anota el mensaje |

### B5. Cuenta con correo sin verificar (C2)
Back: responde **403** *"Debes verificar tu correo antes de iniciar sesión"* (solo **después** de validar bien la contraseña; el ADMIN queda exento).
| Haces | Debes ver |
|---|---|
| Entrar con C2 y su contraseña **correcta** | El front manda el código por correo y te lleva a **Verifica tu correo** (`/login/verificar-correo?u=<usuario>`) |
| Entrar con C2 y contraseña **incorrecta** | **Usuario o contraseña incorrectos** (401), **no** la pantalla de verificar. Si te lleva a verificar, está mal: revela que la cuenta existe |

### B6. ⚠️ A observar — cuenta deshabilitada (C3)
Back: responde **403** *"Cuenta deshabilitada"*. Front: **cualquier 403** lo trata como "correo sin verificar".
| Haces | Debes ver |
|---|---|
| Entrar con C3 y su contraseña correcta | Lo esperado por el diseño: un mensaje claro de cuenta deshabilitada. **Por lo que dice el código**, el front la manda a **Verifica tu correo** y pide un código. Anota qué pasa de verdad y qué texto sale |

### B7. Contraseña temporal (C4)
| Haces | Debes ver |
|---|---|
| Entrar con C4 y la contraseña temporal | Ventana que **obliga a cambiar la contraseña** antes de seguir. Mientras está abierta, **Entrar** sigue bloqueado |
| Poner una nueva y confirmar | Aviso **¡Contraseña actualizada!** · *Vuelve a iniciar sesión con tu nueva contraseña.* y la sesión se cierra (el back invalida la sesión al cambiar la contraseña) |
| Volver a entrar con la **nueva** | Entra normal. Con la temporal vieja: **Usuario o contraseña incorrectos** |
| Cerrar la ventana de cambio sin confirmar | No queda dentro de la app con sesión a medias. Anota qué pasa |

### B8. Doble clic y Enter
| Haces | Debes ver |
|---|---|
| Dar doble clic rápido en **Entrar** con datos buenos | Solo se manda un login (en la pestaña Red, una sola petición) |
| Escribir y dar Enter en lugar del botón | Hace lo mismo que el botón |

### B9. Entrar estando sin conexión / servidor caído
| Haces | Debes ver |
|---|---|
| Apagar el internet (o poner la pestaña Red en *Offline*) → **Entrar** | **Entrar** vuelve a habilitarse. ⚠️ A observar: el código muestra **Usuario o contraseña incorrectos** para cualquier error que no sea 403/429, incluido "sin conexión" o 500. Anota si eso confunde |

---

## C. ¿Olvidaste tu contraseña? (`/login/olvide-password`)

Dos pasos: **1) correo** → **2) código + nueva contraseña**. Título: **Restablecer contraseña**.

### C1. Llegar a la pantalla
| Haces | Debes ver |
|---|---|
| En el login, tocar **¿Olvidaste tu contraseña?** | Pantalla **Restablecer contraseña** · *Ingresa tu correo y te enviaremos un código de verificación.* |
| Tocar **← Volver al login** | Regresa a `/login` |

### C2. Paso 1: validar el correo
| Haces | Debes ver |
|---|---|
| Dejar vacío / escribir `abc` | **Enviar código** deshabilitado; al tocar el campo y salir: **Ingresa un correo válido.** |
| Escribir el correo de C1 → **Enviar código** | Botón dice **Enviando…**; después pasa al paso 2: *Revisa tu correo **<correo>** e ingresa el código de 6 dígitos que enviamos.* |
| Escribir un correo que **no existe** → **Enviar código** | **Exactamente lo mismo** que con uno que sí existe: pasa al paso 2 (el back responde 200 *"Si el correo esta registrado, se envio un codigo de verificacion"* y no revela nada). **Pero no llega ningún correo** |

❌ Está mal si con un correo inexistente sale un error o un texto distinto (permitiría saber qué correos están registrados).

### C3. Paso 2: reglas de los campos
| Haces | Debes ver |
|---|---|
| Código con letras o de menos de 6 dígitos | **El código debe ser de exactamente 6 dígitos.** y **Restablecer contraseña** deshabilitado. El campo no deja más de 6 caracteres |
| Nueva contraseña de 7 caracteres | **Mínimo 8 caracteres.** |
| Confirmar distinta de la nueva | **Las contraseñas no coinciden.** |
| ⚠️ A observar: nueva contraseña de 8+ caracteres **sin** mayúscula/número/símbolo | En el **registro** se exige contraseña fuerte (mayúscula, minúscula, número y símbolo); aquí el front solo exige 8 caracteres y el back también (`@Size(min=8)`). Anota si te deja y si eso es lo que quiere el dueño |

### C4. Restablecer con el código bueno (C1)
| Haces | Debes ver |
|---|---|
| Pedir el código, abrir el correo, escribir el código y una contraseña nueva válida → **Restablecer contraseña** | Botón dice **Verificando…**; luego aviso **¡Contraseña actualizada!** · *Ya puedes iniciar sesión con tu nueva contraseña.* · botón **Ir al login** |
| En el login: entrar con la **nueva** | Entra |
| Entrar con la **vieja** | **Usuario o contraseña incorrectos** |
| Si C1 tenía otra sesión abierta en otro navegador, dejar pasar el vencimiento del access token (o usar el botón/acción que haga refresh) | La otra sesión **se cae** (restablecer cierra todas las sesiones de esa cuenta) |
| Usar **el mismo código otra vez** | **Código inválido o expirado.** (el código se borra al usarse) |

### C5. Código malo, vencido o de otra cuenta
| Haces | Debes ver |
|---|---|
| Escribir un código de 6 dígitos equivocado | Cuadro rojo **Código inválido o expirado.** (un solo mensaje para todo: no dice si el correo existe ni si el código ya venció) |
| Esperar más de **15 minutos** y usar el código correcto | Mismo mensaje **Código inválido o expirado.** |
| Pedir un código nuevo y usar el **anterior** | **Código inválido o expirado.** (solo sirve el último) |
| Fallar **5 veces** seguidas con el mismo código | A partir de ahí hasta el código **correcto** sale **Código inválido o expirado.**: el código se invalidó y hay que pedir otro desde el paso 1 |
| Poner el correo de otra persona y un código al azar | **Código inválido o expirado.** |

### C6. Cambiar de correo en pleno proceso
| Haces | Debes ver |
|---|---|
| En el paso 2 tocar **← Cambiar correo** | Regresa al paso 1 y el mensaje de error se borra |
| Recargar la página en el paso 2 | ⚠️ A observar: vuelve al paso 1 (el paso vive solo en memoria). Anota qué pasa; el código ya enviado sigue siendo válido 15 minutos |

### C7. Botones durante el envío
| Haces | Debes ver |
|---|---|
| Tocar dos veces **Enviar código** | Una sola petición; el botón queda en **Enviando…** y deshabilitado |

### C8. ⚠️ A observar — mensaje cuando hay límite de intentos (solo con límite encendido)
El back responde **429** con texto plano *"Demasiados intentos. Intente de nuevo en 15 minutos."* al abusar de `olvide-password` o `restablecer-password`.
| Haces | Debes ver |
|---|---|
| En paso 2, provocar el 429 (ver F3) y mandar otro restablecer | Lo ideal: el mensaje de "Demasiados intentos". **Por lo que dice el código**, el front solo lee `error.mensaje` / `error.message`; como el 429 llega como texto simple, mostraría **Código inválido o expirado.** Anota qué se ve |
| En paso 1, provocar el 429 en `olvide-password` | El front **avanza al paso 2 igual** (ignora el error a propósito). Anota si llega correo o no (no debería llegar) |

---

## D. Registrarse (`/usuarios/registrar`) y verificar el correo

### D1. Llegar al registro
| Haces | Debes ver |
|---|---|
| Login → **Regístrate aquí** | Pantalla con las mismas imágenes del login y el título **Crea tu cuenta para comenzar** |
| Sin sesión, escribir la URL `/usuarios/registrar` a mano | Abre (no pide sesión) |
| **Con** sesión iniciada (C1), escribir `/usuarios/registrar` o `/login` | No deja ver el registro ni el login: redirige a `/tienda/buscar` (⚠️ el login exitoso manda a `/productos/buscar`; son rutas distintas, anota a dónde te lleva cada una y si te parece bien) |
| Con sesión pero con el access token **vencido** | Te deja ver el login (borra el token vencido) |

### D2. Reglas de los campos
| Haces | Debes ver |
|---|---|
| Dejar el formulario vacío | **Registrarse** deshabilitado |
| Usuario vacío | **Campo requerido** |
| ⚠️ A observar: usuario de 3 caracteres | El texto del front dice **Mínimo 4 caracteres**, pero el front en código solo exige "obligatorio" y el back acepta de **3 a 100**. Anota qué pasa con 3 y con 2 caracteres |
| Usuario con `<`, `>`, `"`, `'`, `&` o `` ` `` | El back lo rechaza: *El nombre de usuario no puede llevar los signos < > " ' & `*. Anota lo que se ve en la pantalla (el front muestra el texto que mande el back; si no lo trae, **Ocurrió un error al registrarse.**) |
| Correo `abc` | **Formato inválido** |
| Correo vacío | **Campo requerido** |
| Contraseña: ir escribiendo | Aparece **Tu contraseña debe tener:** con 5 requisitos (8 caracteres, mayúscula, minúscula, número, carácter especial) que se van marcando ✔ y una barra de fuerza |
| Contraseña que cumple solo 4 de 5 | **Registrarse** sigue deshabilitado |
| Confirmar distinta | **Las contraseñas no coinciden** |
| Casillas legales | Hay dos: **Acepto el aviso de privacidad para crear mi cuenta** y **Acepto los Términos y condiciones de compra**. Sin marcar alguna: **Registrarse** deshabilitado y, al tocarla, *Debes aceptar el aviso de privacidad para registrarte* / *Debes aceptar los Términos y condiciones para registrarte* |
| **Leer el aviso de privacidad completo** y **Leer los Términos y condiciones** | Cada uno abre su página en **pestaña nueva** (`/privacidad` y `/termConditions`); la casilla **no** se marca sola al tocar el link |

### D3. Registro bueno (cuenta C2)
| Haces | Debes ver |
|---|---|
| Llenar todo bien y tocar **Registrarse** | El formulario se limpia y te lleva a **Verifica tu correo** (`/login/verificar-correo?u=<usuario>`), con el texto *Enviamos un código de **6 dígitos** al correo vinculado a **<usuario>**…* |
| Revisar el correo | Llega un código de 6 dígitos |
| Intentar entrar al login con esa cuenta antes de verificar | Ver B5 |

### D4. Registro con datos repetidos
| Haces | Debes ver |
|---|---|
| Registrar un **usuario que ya existe** | Aviso rojo **Error** con el texto del back, esperado: *El nombre de usuario ya está en uso*. Anota el texto real que sale |
| Registrar con el **correo de otra cuenta** | ⚠️ A observar: en el código de registro **no veo** validación de correo repetido (solo de usuario). Anota si lo deja crear y qué pasa después con el código y con "olvidé contraseña" para ese correo (el back usa el **primer** usuario con ese correo) |
| Registrar con el nombre de usuario en otras mayúsculas (`Maria` vs `maria`) | Anota si lo deja (depende de la base) |

### D5. Verificar el correo (`/login/verificar-correo`)
| Haces | Debes ver |
|---|---|
| Mirar la pantalla | Ícono ✉️, **Verifica tu correo**, campo de 6 casillas `● ● ● ● ● ●`, texto **El código vence en 15 minutos.**, botón **✓ Verificar y entrar**, **¿No llegó el correo? Reenviar código** y **← Volver al login** |
| Escribir letras | No se escriben (solo acepta números) |
| Menos de 6 dígitos | **✓ Verificar y entrar** deshabilitado |
| Código correcto | Botón dice **Verificando…**; entra solo (auto-login con la contraseña que se mandó desde el registro), limpia el carrito y va a `/productos/buscar` |
| Código **incorrecto** | Cuadro rojo con el texto del back, esperado: *Codigo de verificacion invalido* |
| Código **vencido** (más de 15 min) | *El codigo de verificacion expiro, solicita uno nuevo* |
| **5 fallos** seguidos | El código queda invalidado; pedir uno nuevo con **Reenviar código** |
| Sin teléfono/código: tocar **Reenviar código** | Sale un código nuevo; el campo se **vacía**; el botón queda **Reenviar en 60s** contando hacia atrás. El código **anterior ya no sirve** |
| Tocar **Reenviar código** durante la cuenta | No hace nada (deshabilitado) |
| Entrar a `/login/verificar-correo` **sin** `?u=` | Te regresa a `/login` |
| Abrir la liga de verificación en **otra pestaña/URL directa** (sin la contraseña en memoria) | Verifica, pero **no** entra solo: aviso **¡Correo verificado!** · *Ya puedes iniciar sesión.* · botón **Ir al login** |
| Recargar la pantalla de verificar justo después de pedir el código | **No** manda un código nuevo (se acuerda 15 minutos de que ya mandó uno). Si lo hiciera, el que estaba en tu correo dejaría de servir |
| Cuenta que **ya está verificada** y abrir su `verificar-correo?u=` | ⚠️ A observar: el back responde *El correo ya esta verificado*. Anota qué se ve |
| `verificar-correo?u=usuarioquenoexiste` | ⚠️ A observar: anota qué se ve; no debe decir "Usuario no encontrado" en verificar (se cuidó para no revelar qué usuarios existen) |

### D6. Volver al login desde registro
| Haces | Debes ver |
|---|---|
| **¿Ya tienes cuenta? Iniciar sesión** | Va a `/login` |

---

## E. Otras cosas que puede intentar un anónimo (guards y API pública)

### E1. Entrar a pantallas con sesión sin tenerla
| Haces | Debes ver |
|---|---|
| Sin sesión, escribir a mano `/productos/buscar`, `/ventas/venta`, `/gastos/buscar`, `/abonos`, `/usuarios/buscar`, `/reportes` (la lista completa está en la **sección H**) | Te manda a `/login` cada vez |
| Después de entrar, ¿te lleva a lo que querías? | Hoy **no hay regreso automático a la liga original** (el login manda siempre a `/productos/buscar`). Anota si lo quieren distinto |
| Sin sesión, abrir `/home`, `/tienda/buscar`, `/privacidad`, `/termConditions` | Abren (son públicas). Anota cualquiera que te mande al login; cuál es pública y cuál no lo decide el menú en base |

### E2. Mismo usuario, dos pestañas
| Haces | Debes ver |
|---|---|
| Iniciar sesión en la pestaña 1; en la pestaña 2 (misma ventana) abrir `/login` | Te lleva a `/tienda/buscar` (ya hay sesión). Anota si dice algo |

### E3. Salir (`POST /v1/auth/logout`)
(Se hace después de B1; es lo que cierra la sesión del anónimo recién convertido.)
| Haces | Debes ver |
|---|---|
| Cerrar sesión desde el menú | Vuelve a `/login`; cookie del refresh token **borrada**; el carrito y el token locales limpios |
| Con el botón Atrás del navegador | No se puede ver ninguna pantalla protegida sin volver a pasar por el login |
| Con `curl` guardar antes el refresh token, cerrar sesión y luego intentar `POST /v1/auth/refresh` con ese token | **401** *Sesión no válida, inicia sesión de nuevo* (el logout invalida el refresh en el servidor, no solo la cookie) |

### E4. Pruebas de API a mano (sin pantalla) — `curl`
Todas con `Content-Type: application/json`. Sustituir `API` por la URL de QA.

| # | Petición | Debes ver |
|---|---|---|
| E4.1 | `POST API/v1/auth/login` con cuerpo vacío `{}` | **400** (campos obligatorios) |
| E4.2 | `POST API/v1/auth/login` con credenciales buenas | **200**; cuerpo con `accessToken` y `debeCambiarPassword`; cabecera `Set-Cookie` con el refresh token, `HttpOnly` |
| E4.3 | `POST API/v1/auth/refresh` **sin** cabecera `X-Requested-With` | **403** *Falta el header X-Requested-With* |
| E4.4 | `POST API/v1/auth/refresh` con `X-Requested-With: XMLHttpRequest` y **sin cookie** | **401** *No hay refresh token* |
| E4.5 | `POST API/v1/auth/refresh` con la cookie del login (E4.2) y la cabecera | **200** con un `accessToken` nuevo y una **cookie nueva** |
| E4.6 | Repetir E4.5 con la cookie **anterior** (ya rotada) | **401** *Sesión no válida, inicia sesión de nuevo* y la cookie se borra (se detecta reuso: la sesión completa se cierra, incluso la nueva) |
| E4.7 | `POST API/v1/auth/logout` sin la cabecera `X-Requested-With` | **403** *Falta el header X-Requested-With* |
| E4.8 | `POST API/v1/auth/logout` con la cabecera, con o sin cookie | **200** *Sesión cerrada* |
| E4.9 | `GET API/v1/auth/validar` con `Authorization: Bearer <accessToken bueno>` | **200** |
| E4.10 | `GET API/v1/auth/validar` con un token inventado, vencido o con el **refresh token** pegado como Bearer | **401** *Token inválido* |
| E4.11 | `GET API/v1/auth/mi-perfil` **sin** token | **401** (no está en las rutas públicas) |
| E4.12 | `PUT API/v1/auth/cambiar-password` **sin** token | **401** |
| E4.13 | `POST API/v1/auth/registrar` con `aceptoPrivacidad: false` | **400** *Debes aceptar el aviso de privacidad para registrarte* |
| E4.14 | `POST API/v1/auth/registrar` con `aceptoTerminos: false` explícito | Rechazado: *Debes aceptar los Términos y condiciones para registrarte* |
| E4.15 | `POST API/v1/auth/registrar` **sin** el campo `aceptoTerminos` | ⚠️ A observar: el back lo deja pasar (queda sin aceptación de Términos). Anota que registra y que no queda fecha de aceptación |
| E4.16 | `POST API/v1/auth/registrar` con contraseña de 8 caracteres **sin** mayúscula/símbolo | ⚠️ A observar: el back solo exige 8 a 200 caracteres; la regla "fuerte" vive solo en el front. Anota si lo registra |
| E4.17 | `POST API/v1/auth/restablecer-password` con correo inventado y código `000000` | **400** *Codigo invalido o expirado* (igual que con un correo real) |
| E4.18 | `POST API/v1/auth/olvide-password` con un correo con formato malo | **400** (formato de correo) |
| E4.19 | Rutas protegidas sin token, ej. `GET API/v1/pedidos/...` o `GET API/v1/clientes/...` | **401**; no devuelven datos |
| E4.20 | `GET API/v1/productos/...` o `GET API/v1/variantes/...` sin token | **200** (catálogo público) |

### E5. Cookie del refresh token
| Haces | Debes ver |
|---|---|
| Después de E4.2, revisar `Set-Cookie` | `HttpOnly`; `Path` termina en `/v1/auth`; `Secure; SameSite=None` si el ambiente va con HTTPS y `SameSite=Lax` si no |
| Desde el JavaScript de la consola: `document.cookie` | El refresh token **no** aparece (HttpOnly) |

---

## F. Límite de intentos (solo en ambiente con `rate-limit-habilitado` encendido)

> **En QA no aplica** (está apagado). Hacerlo en dev local o en prod con cuidado: **bloquea la IP 15 minutos**, y el
> límite vive en la memoria del pod; con más de un pod el límite real es 5 por pod.

Regla del back: **5 intentos fallidos cada 15 minutos**, por IP y por usuario. Un login **bueno** no gasta intentos.

### F1. Login
| Haces | Debes ver |
|---|---|
| 5 logins seguidos con usuario C1 y contraseña mala | Cada uno: **Usuario o contraseña incorrectos** (401) |
| El sexto (aunque ahora pongas la contraseña **buena**) | Cuadro rojo con *Demasiados intentos fallidos. Intente de nuevo en 15 minutos.* (429). **Entrar** se vuelve a habilitar |
| Con **otro** usuario desde la misma IP | También 429 (límite por IP) |
| Con el mismo usuario desde **otra** IP | También 429 (límite por usuario). Anota: el dueño ya sabe que 5 fallos bloquean a ese usuario 15 min (#8 de `144_SEGURIDAD_AUTH.md`) |
| Esperar 15 minutos | Vuelve a dejar entrar |
| 4 fallos y luego un login **bueno** | Entra y **limpia** el historial de fallos de ese usuario |
| 5 logins **buenos** seguidos | Todos entran (no gastan intentos) |
| Usuario `Admin`, `ADMIN`, `admin` mezclados | Comparten el mismo cupo |
| ⚠️ Cuenta deshabilitada (C3) con contraseña buena, 5 veces | Cada intento **gasta** cupo (es a propósito) |

### F2. Verificar correo
| Haces | Debes ver |
|---|---|
| 5 códigos malos en `verificar-correo` | *Codigo de verificacion invalido*; el código se invalida. El sexto intento: 429 *Demasiados intentos. Intente de nuevo en 15 minutos.* |
| Pedir **Reenviar código** muchas veces seguidas | Un **cooldown de 60 s** en pantalla; si el back responde 429: *Demasiados intentos. Espera antes de solicitar otro código.* con la cuenta de 60 s |

### F3. Restablecer contraseña
| Haces | Debes ver |
|---|---|
| 5 códigos malos en el paso 2 | **Código inválido o expirado.** y el código ya no sirve aunque lo escribas bien |
| Más intentos | 429 (ver C8: qué mensaje sale en pantalla) |
| Pedir **olvide-password** más de 5 veces desde la misma IP | 429 y no llega correo; el front igual avanza al paso 2 |

### F4. Registro
| Haces | Debes ver |
|---|---|
| Intentar crear más de 5 cuentas desde la misma IP en 15 min | 429 *Demasiados intentos de registro. Intente de nuevo en 15 minutos.* ⚠️ A observar: el front muestra **Ocurrió un error al registrarse.** si el cuerpo no trae `mensaje`/`message` (viene como texto simple) |
| Mismo límite compartido | La clave por IP la comparten registro, login y olvidé-password: anota si 3 registros + 2 logins malos te bloquean |

---

## G. Revisión por aparato (lo que no se ve en la computadora)

| Haces | Debes ver |
|---|---|
| Login y registro en celular (ancho 360–414 px) | El panel de imágenes se acomoda o se oculta; el formulario cabe sin scroll horizontal; **Entrar** y **Registrarse** se alcanzan con el pulgar |
| El teclado del celular al escribir el código en **Verifica tu correo** | Teclado numérico (`inputmode=numeric`). El código del **correo** no se autocompleta con un SMS ajeno (el campo no lleva `one-time-code` a propósito) |
| El administrador de contraseñas del navegador | Propone guardar usuario/contraseña en login; en registro/reset propone **contraseña nueva** (campos con `autocomplete="new-password"`) |

---

## H. URLs que se escriben a mano en el navegador (el front debe cerrar el paso)

**Cómo se hace:** incógnito sin sesión → pegar la URL en la barra → Enter (recarga completa, no navegar desde un enlace).
Base: el dominio del front de QA. Sacado de `app-routing.module.ts` y de los `*-routing.module.ts` de cada módulo.

**Qué hace cada guard (en el código):**
- `AuthGuard`: sin token, token vencido o token ilegible → **`/login`** (y borra el token malo).
- `PantallaGuard`: sin token → `/login`; con token pero **sin esa pantalla en su JWT** → **`/tienda/buscar`**.
- `AdminGuardGuard`: sin token → `/login`; con token pero sin `ROLE_ADMIN` → **`/tienda/buscar`**.
- Dos columnas en las tablas: **Anónimo** (sin sesión) y **Cliente** (sesión de una cuenta normal, sin pantallas asignadas; usar C1).

> El front solo es la puerta de cortesía. La puerta de verdad es el back (E4.19: sin token → 401). Si una de estas URLs abre una pantalla a un anónimo, mira también si los datos de esa pantalla **se cargan** (pestaña Red): una pantalla vacía es un fallo del front; datos reales es un fallo grave del back.

### H1. Deben mandar al login a un anónimo (y el cliente debe rebotar a `/tienda/buscar` donde se indica)

| URL | Anónimo debe ir a | Cliente (C1) debe |
|---|---|---|
| `/productos/buscar` · `/productos/agregar` · `/productos/update` · `/productos/detalle-producto/1` | `/login` | `/tienda/buscar` (módulo con PantallaGuard) |
| `/productos/campanas` · `/productos/fletes` · `/productos/grupos-precio` | `/login` | `/tienda/buscar` |
| `/ventas/venta` · `/ventas/buscar` | `/login` | `/tienda/buscar` |
| `/gastos/buscar` | `/login` | `/tienda/buscar` |
| `/abonos` | `/login` | `/tienda/buscar` |
| `/carga-imagenes` | `/login` | `/tienda/buscar` |
| `/reportes` · `/reportes/corte-caja` | `/login` | `/tienda/buscar` |
| `/dashboard` | `/login` | `/tienda/buscar` |
| `/rifas/agregar` · `/rifas/buscar` · `/rifas/mes` · `/rifas/boletos` | `/login` | `/tienda/buscar` |
| `/palabras-clave` | `/login` | `/tienda/buscar` |
| `/lugares-entrega` · `/entregas-zona` | `/login` | `/tienda/buscar` |
| `/gestion-menu` · `/gestion-menu/roles` | `/login` | `/tienda/buscar` |
| `/personalizacion` | `/login` | `/tienda/buscar` |
| `/admin/cache` · `/admin/negocio` · `/admin/filtros-defecto` · `/admin/presentacion` · `/admin/diagnostico-imagenes` · `/admin/reconciliacion-imagenes` · `/admin/chat` · `/admin/whatsapp` · `/admin/promociones` · `/admin/cinta` · `/admin/facebook` · `/admin/hashtags` | `/login` | `/tienda/buscar` (módulo `admin` con AuthGuard + PantallaGuard) |
| `/usuarios/buscar` | `/login` | `/tienda/buscar` |
| `/usuarios/update` | `/login` | `/tienda/buscar` (AdminGuardGuard) |
| `/tienda/venta` · `/tienda/cargar-excel` · `/tienda/venta-directa` | `/login` | `/tienda/buscar` |
| `/tienda/update` | `/login` | `/tienda/buscar` (AdminGuardGuard) |
| `/clientes/buscar` | `/login` | `/tienda/buscar` |
| `/clientes/mostrar/1` | `/login` | `/tienda/buscar` (AdminGuardGuard) |
| `/flores/catalogos` · `/flores/entregas` · `/flores/ramos-admin` · `/flores/frases` | `/login` | `/tienda/buscar` |
| `/flores/zonas` | `/login` | `/tienda/buscar` (AdminGuardGuard) |
| `/pedidos/historial-mp` | `/login` | `/tienda/buscar` |

❌ Está mal si: un anónimo ve la pantalla (aunque sea vacía), si ve un parpadeo de la pantalla antes del salto, si va a una página en blanco o de error en vez de `/login`, o si un cliente (C1) logra ver una de la columna "Cliente".

### H2. Piden sesión pero **no** pantalla (el anónimo va al login; el cliente SÍ debe entrar)

Estas son pantallas del cliente comprador: un anónimo no entra, pero una cuenta normal sí. Comprueba las dos cosas.

| URL | Anónimo debe ir a | Cliente (C1) debe |
|---|---|---|
| `/pedidos` (redirige a `/pedidos/mis-pedidos`) · `/pedidos/mis-pedidos` | `/login` | Entrar |
| `/pedidos/pago-resultado` | `/login` | Entrar |
| `/clientes` (redirige a `/clientes/agregar`) · `/clientes/agregar` | `/login` | Entrar |
| `/clientes/mis-datos` · `/clientes/mi-perfil` · `/clientes/cambiar-password` · `/clientes/agregar-compra` | `/login` | Entrar |
| `/favoritos` | `/login` | Entrar |
| `/chat` | `/login` | Entrar |
| `/promociones` | `/login` | Entrar |
| `/escaner-celular` · `/escaner-qr` | `/login` | ⚠️ A observar: solo piden sesión (AuthGuard), así que una cuenta normal también entra. Anota si eso es lo que el dueño quiere |

### H3. Son **públicas** a propósito (un anónimo SÍ debe poder verlas; si mandan al login, está mal)

| URL | Debe pasar |
|---|---|
| `/` | Redirige a `/tienda/buscar` (la tienda pública), **no** al login |
| `/tienda/buscar` · `/tienda/carrito` · `/tienda/detalle/1` · `/tienda/detalle/producto/1` | Abren |
| `/flores/ramos` · `/flores/configurar` · `/flores` (redirige a `/flores/ramos`) | Abren |
| `/ruleta` | Abre (ruleta pública de rifas) |
| `/home` · `/qr` | Abren |
| `/privacidad` · `/eliminar-datos` · `/termConditions` | Abren sin sesión (Meta y TikTok lo exigen) |
| `/tiktok/callback` | Abre (TikTok redirige aquí antes de que exista sesión) |
| `/codigo-campana/<uuid>` | Abre y solo muestra el QR del código (sin datos personales) |
| `/login` · `/login/olvide-password` · `/login/verificar-correo?u=algo` · `/usuarios/registrar` | Abren (secciones A a D) |
| `/no-encontrada` y cualquier URL inventada (`/xyz`, `/admin/inventado`) | Página de "no disponible" (en el servidor, 404 real para `/no-encontrada`). ⚠️ `/admin/inventado` sin sesión: anota si cae al login o a la página de "no disponible" |
| `/demo-tablas` | ⚠️ A observar: no tiene ningún guard (es una pantalla de demostración). Anota qué muestra y si debería estar en un ambiente real |

### H4. Trampas con el token (la puerta se debe cerrar también aquí)

| Haces | Debes ver |
|---|---|
| Sin sesión, abrir `/productos/buscar`, **iniciar sesión como ADMIN** y ver si te deja en `/productos/buscar` | Hoy el login manda siempre a `/productos/buscar` (no regresa a la URL pedida). Anota cómo se siente |
| Con sesión de ADMIN, borrar el token del almacenamiento del navegador y **recargar** `/admin/negocio` | `/login` |
| Con sesión, pegar en el token guardado un texto inventado (`abc.def.ghi`) y recargar una URL protegida | `/login` (el token ilegible se borra); no pantalla blanca |
| Con sesión de C1, ir a `/admin/negocio` | `/tienda/buscar`, no el login |
| Con sesión de C1 abierta, pedir al admin que le **quite** una pantalla, **volver a entrar**, y probar esa URL | `/tienda/buscar` (los permisos viajan en el token: hasta volver a entrar, el token viejo todavía los trae) |
| Cuenta con el token **vencido** (esperar o dejar la pestaña abierta) y tocar un enlace del menú | Si el refresh sirve, sigue; si no, `/login`. Nunca queda una pantalla protegida visible con la sesión muerta |
| `/login` con sesión de ADMIN válida | Te saca a `/tienda/buscar` (no deja ver el login ya iniciado) |
| Botón **Atrás** después de cerrar sesión | No se ve ninguna pantalla protegida desde la caché del navegador, aunque se alcance a ver un instante |

### H5. Las mismas puertas, pero en la API (lo que de verdad protege)

Sin token, con `curl`: debe dar **401** (o **403** si el token es de un cliente sin ese permiso). Datos reales = fallo grave.

| Petición | Anónimo | Cliente (C1) |
|---|---|---|
| `GET API/v1/pedidos/...` · `GET API/v1/clientes/...` | 401 | Solo lo suyo |
| `GET API/v1/usuarios/...` (listar usuarios) | 401 | 403 |
| `GET API/v1/admin/...` o la configuración del negocio de admin | 401 | 403 |
| `POST API/v1/productos/save` · `PUT API/v1/productos/update` | 401 | 403 |
| `GET API/v1/productos/obtenerProductos` · `GET API/v1/variantes/buscar` | 200 (catálogo público) | 200 |
| `GET API/v1/negocio/estado` · `GET API/v1/negocio/contactos` · `GET API/v1/presentacion/imagenes` | 200 (los usa el login) | 200 |

> Cualquier endpoint que dé **200 con datos de clientes, pedidos, usuarios o configuración** a un anónimo se anota en Hallazgos como 🔴.

---

## Resumen — lo que más conviene vigilar

| # | Qué puede estar mal | Dónde |
|---|---|---|
| 1 | Cuenta **deshabilitada** (403 *Cuenta deshabilitada*) tratada por el front como "correo sin verificar" | B6 |
| 2 | Sin conexión / error 500 se ve como **Usuario o contraseña incorrectos** | B9 |
| 3 | Límite de intentos en restablecer/registro: el front muestra un texto distinto al del back | C8, F4 |
| 4 | Contraseña "fuerte" solo se exige en el front del registro; el back acepta 8 caracteres cualesquiera | D2, E4.16 |
| 5 | Registro sin `aceptoTerminos` pasa en el back | E4.15 |
| 6 | Correo repetido en dos cuentas | D4 |
| 7 | Texto del front **Mínimo 4 caracteres** vs. back **3** | D2 |
| 8 | Login exitoso va a `/productos/buscar` pero los guards mandan a `/tienda/buscar` | D1, E2 |
| 9 | QA no puede probar el límite de intentos | F |
| 10 | Una URL protegida que abre a un anónimo (pantalla o datos) | H1, H2, H5 |
| 11 | `/escaner-celular`, `/escaner-qr` y `/promociones` solo piden sesión, no permiso | H2 |
| 12 | `/demo-tablas` sin ningún guard | H3 |

---

## Hallazgos (llenar al probar)

| # | Prueba | Qué hice | Qué esperaba | Qué salió | Gravedad |
|---|---|---|---|---|---|
| | | | | | |

---

## Lo que **no** se pudo comprobar leyendo el código

- Si el nombre de usuario distingue mayúsculas en la base (B2, D4).
- Si el correo se puede repetir entre cuentas a nivel base (hay un `findFirstByEmailIgnoreCase`, que sugiere que no hay restricción de único) (D4).
- Los textos de los **correos** que se mandan (asunto/cuerpo), porque salen del servicio de correo y no los revisé.
- Qué pasa con el autoguardado de la contraseña y los navegadores específicos (G).
