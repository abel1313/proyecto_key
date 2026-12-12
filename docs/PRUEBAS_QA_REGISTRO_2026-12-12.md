# Pruebas del registro de usuarios — todo lo que se puede probar (2026-12-12)

**Para qué es:** comprobar, paso a paso, **todo** el camino de crear una cuenta: la pantalla de registro, las reglas de
cada campo, lo que responde el back, el código que llega por correo, la verificación y lo que pasa después. Es el
hermano de `docs/PRUEBAS_QA_LOGIN_USUARIO_ANONIMO_2026-12-11.md` (sección D de ese documento, pero a fondo). **Solo es un
documento de pruebas**: no cambia código.

**De dónde salió (revisado en el código, no de memoria):**
- Front (solo lectura): `add-usuarios.component.ts/.html` (modo registro, `/usuarios/registrar`), `verificar-correo.component.ts`
  (`/login/verificar-correo`), `validador.ts` (`passwordFuerte`, `passwordsIguales`).
- Back: `AuthController` (`/v1/auth/registrar`, `enviar-codigo-verificacion`, `verificar-correo`, `login`),
  `RegistroRequest`, `RegistroService`, `UsuarioVerificacionService`, `ClienteServiceImpl.crearClienteDesdeRegistro`,
  `LoginRateLimiterService`, `ExceptionGlobal`.
- Resultados de la ronda anterior (para no repetir hallazgos): `docs/RESULTADOS_PRUEBAS_QA_LOGIN_USUARIO_ANONIMO_2026-12-12.md`
  (H-02, H-03, H-10, H-11).

---

## Cómo se usa este documento

- Cada prueba tiene **Haces** y **Debes ver**. Marca `[x]` cuando salga como dice. Si **algo sale distinto, está mal**:
  escribe debajo `💬` con lo que hiciste, lo que esperabas, lo que salió (texto exacto, código HTTP si lo ves) y la hora.
- Los 💬 que sean errores reales se pasan a **Hallazgos** (al final) con su número.
- 📬 **Pide código** = esa prueba necesita que el dueño pase el código de 6 dígitos que llega al buzón. Se anota en la
  tabla **Registro de códigos** (al final) para no perder cuál código es de cuál cuenta.
- ⚠️ **A observar** = diferencia entre front y back que se ve leyendo el código; lo importante es anotar **qué pasa de verdad**.
- 🔌 **API** = se prueba con `curl` o Postman, sin pantalla.

## Antes de empezar

| Qué | Detalle |
|---|---|
| Ambiente | QA: front del QA + API `https://qa.backend.novedades-jade.com.mx/mis-productos` |
| **Correo de pruebas** | `claude-pruebas@novedades-jade.com.mx`. **Es un buzón real que el dueño borrará al terminar.** Todas las cuentas de prueba se registran con este correo (el back **no** exige correo único, ver R-E3); el dueño pasa cada código cuando se pida 📬 |
| **⚠️ Límite de intentos APAGADO en QA** | `seguridad.rate-limit-habilitado: false`. En QA nunca sale el 429; la sección **J** solo sirve con el límite encendido |
| Sin sesión | Ventana de **incógnito** nueva (sin token ni cookie). Cuando diga "sin sesión", cerrar y abrir otra |
| Cambios del 12-dic en QA | Si ya se subió lo del 12-dic: `enviar-codigo-verificacion` responde **siempre 200** con el mismo texto (H-10). Si no se ha subido, responde 400 «Usuario no encontrado» / «ya esta verificado». **Anota cuál de los dos ves** |
| Cuenta con sesión | **C1** (cuenta normal verificada) para las pruebas "con sesión" · **ADMIN** para revisar y borrar cuentas de prueba |
| Contraseñas de prueba | Son **inventadas y desechables** (el repo es público, no usar jamás una real): ver tabla siguiente |

### Datos para escribir (copiar tal cual)

| Nombre | Valor |
|---|---|
| Correo | `claude-pruebas@novedades-jade.com.mx` |
| Contraseña buena (**PW-OK**) | `Prueba#2026a` (12 car.: mayúscula, minúscula, número y especial) |
| Contraseña otra buena (**PW-OK2**) | `Otra-Clave_77x` |
| Usuarios | `qa.reg.01`, `qa.reg.02`, … (uno por prueba; se indica cuál en cada una) |
| Texto de 100 caracteres | `a` repetida 100 veces |
| Texto de 101 caracteres | `a` repetida 101 veces |
| Correo de 150 car. | `a` × 138 + `@novedades-jade.com.mx` ≈ 160 → armar uno de **exactamente 150** y otro de **151** |

> Los nombres de pantalla, botón y mensaje se copiaron de los `.html`/`.ts` y `.java`. Si en tu pantalla se ve
> distinto, **gana tu pantalla**: anótalo en 💬.

### Reglas que el código impone (para saber qué esperar)

| Campo | Front (pantalla) | Back (`RegistroRequest`) |
|---|---|---|
| Usuario | Obligatorio. La pantalla trae el texto *Mínimo 4 caracteres*, pero **no** hay `minLength` en el código (H-03) | Obligatorio, **3 a 100** caracteres, sin los signos `< > " ' & `` ` `` |
| Correo | Obligatorio y formato de correo | Obligatorio, formato de correo, máx. **150** |
| Contraseña | Mín. 8 + mayúscula + minúscula + número + especial (`! @ # $ % ^ & * ( ) - _ = + [ ] { } ; : ' " , . < > ? / \ | `` ` `` ~`) | Solo **8 a 200** caracteres. **No** revisa mayúscula/número/especial |
| Confirmar | Debe ser igual | No existe (el front no la manda) |
| Aviso de privacidad | Casilla obligatoria | `aceptoPrivacidad` debe ser `true` |
| Términos | Casilla obligatoria | `aceptoTerminos` puede faltar (`null` pasa); `false` se rechaza |
| Usuario repetido | — | `existsByUsername` → «El nombre de usuario ya está en uso» |
| Correo repetido | — | **No se revisa** |

---

## A. Llegar a la pantalla de registro

### R-A1. Desde el login
- [ ] **Haces:** incógnito → `/login` → **¿No tienes cuenta? Regístrate aquí**.
  **Debes ver:** `/usuarios/registrar`, título **Crea tu cuenta para comenzar**, imágenes de presentación a la izquierda.
- [ ] **Haces:** escribir `/usuarios/registrar` directo, sin sesión. **Debes ver:** abre, no pide login.
- [ ] **Haces:** con sesión de C1, escribir `/usuarios/registrar`. **Debes ver:** no deja ver el registro; manda a `/tienda/buscar`. Anota a dónde fue.
- [ ] **Haces:** recargar (F5) la pantalla de registro con campos a medio llenar. **Debes ver:** el formulario queda vacío (no se guarda nada). Anota si guarda algo.

### R-A2. Lo que se ve
- [ ] **Debes ver:** campos **Usuario**, **Correo**, **Contraseña** (placeholder *Mínimo 8 caracteres*), **Confirmar contraseña**, dos casillas (privacidad y términos), botón **Registrarse** (deshabilitado), y al final **¿Ya tienes cuenta? Iniciar sesión**. Sin rol ni "Habilitado" (eso es solo del admin).
- [ ] Modo noche y modo día: todo se lee, el botón deshabilitado se distingue del habilitado (H-05).
- [ ] El menú lateral no tapa el borde de las imágenes (H-04).

---

## B. Reglas de cada campo (pantalla, sin mandar nada)

Para cada fila: escribir, **salir del campo** (para que aparezca el aviso) y mirar si **Registrarse** queda deshabilitado.

### R-B1. Usuario
| # | Haces | Debes ver |
|---|---|---|
| B1.1 | Vacío y salir | **Campo requerido** |
| B1.2 | 1 carácter (`a`) | ⚠️ El front no dice nada y **Registrarse** podría quedar habilitado; el back lo rechazará (ver C3). Anota qué ves |
| B1.3 | 2 caracteres (`ab`) | ⚠️ Igual (H-03): sin mensaje en pantalla. Anota |
| B1.4 | 3 caracteres (`abc`) | ⚠️ El back lo acepta (mín. 3); el texto del front dice «Mínimo 4». Anota si pantalla y back se contradicen |
| B1.5 | 4 caracteres | Sin aviso |
| B1.6 | Solo espacios (`····`) | ⚠️ Anota: ¿el front lo acepta? El back lo rechaza por vacío (`@NotBlank`) |
| B1.7 | Espacios al principio y al final (` qa.reg.99 `) | ⚠️ Anota: ¿se recorta? ¿se registra con espacios? (el back no recorta) |
| B1.8 | Con acento o ñ (`josé.peña`) | Anota si lo deja; el back lo acepta |
| B1.9 | Con emoji (`qa😀reg`) | Anota qué pasa (puede fallar al guardar en la base) |
| B1.10 | Con mayúsculas (`QA.Reg.10`) | Se escribe como lo pusiste; ver R-E2 para el login después |
| B1.11 | 100 caracteres | Lo deja escribir |
| B1.12 | 101 caracteres | ⚠️ El front no avisa; el back lo rechaza (C3) |
| B1.13 | Pegar un texto largo con copiar/pegar | Igual que escribirlo |
| B1.14 | Con los signos `<` `>` `"` `'` `&` `` ` `` | ⚠️ El front los deja; el back los rechaza (C3). Anota |

### R-B2. Correo
| # | Haces | Debes ver |
|---|---|---|
| B2.1 | Vacío y salir | **Campo requerido** |
| B2.2 | `abc` | **Formato inválido** |
| B2.3 | `abc@` | **Formato inválido** |
| B2.4 | `abc@dominio` (sin punto) | ⚠️ Angular lo acepta; el back también (según `@Email`). Anota |
| B2.5 | `abc@dominio.com` | Sin aviso |
| B2.6 | Con espacio (`abc @dominio.com`) | **Formato inválido** |
| B2.7 | Con espacios al inicio/final (` claude-pruebas@novedades-jade.com.mx `) | ⚠️ Anota: ¿lo acepta? ¿llega el código? |
| B2.8 | Con mayúsculas (`Claude-Pruebas@Novedades-Jade.com.mx`) | Lo acepta (se usa para buscar sin importar mayúsculas) |
| B2.9 | Con `+` (`claude-pruebas+1@novedades-jade.com.mx`) | Lo acepta |
| B2.10 | Con acento (`josé@dominio.com`) | Anota |
| B2.11 | 150 caracteres exactos / 151 | 150 pasa; 151 → ⚠️ el front no avisa, el back rechaza (C3) |
| B2.12 | Dos arrobas (`a@@b.com`) | **Formato inválido** |

### R-B3. Contraseña (los 5 requisitos)
Mientras se escribe aparece **Tu contraseña debe tener:** con 5 renglones que se marcan ✔ (*Mínimo 8 caracteres*, *Una mayúscula*, *Una minúscula*, *Un número*, *Un carácter especial*) y una barra de fuerza.

| # | Escribo | Marcados | Barra | **Registrarse** |
|---|---|---|---|---|
| B3.1 | (vacío) | ninguno | vacía | deshabilitado |
| B3.2 | `abc` | solo minúscula | débil (≤2) | deshabilitado |
| B3.3 | `abcdefgh` | longitud + minúscula | débil | deshabilitado |
| B3.4 | `Abcdefgh` | longitud + mayús. + minús. | media (3) | deshabilitado |
| B3.5 | `Abcdefg1` | 4 de 5 (falta especial) | fuerte (4) | deshabilitado |
| B3.6 | `Abcdef#1` | los 5 | fuerte | habilitado (si lo demás está bien) |
| B3.7 | `Ab#1` (muy corta, 4 de 5 sin longitud) | falta longitud | media/fuerte | deshabilitado |
| B3.8 | `abcdefg#1` (sin mayúscula) | falta mayúscula | — | deshabilitado |
| B3.9 | `ABCDEFG#1` (sin minúscula) | falta minúscula | — | deshabilitado |
| B3.10 | `Abcdefgh#` (sin número) | falta número | — | deshabilitado |
| B3.11 | `Abc def#1` (con espacio) | los 5 | — | ⚠️ Anota si lo acepta; el espacio **no** cuenta como especial. El back no recorta |
| B3.12 | `Abcdefg¡1` (¡ no está en la lista) | falta especial | — | deshabilitado. Anota si el signo ¡ / ñ / € cuentan o no |
| B3.13 | Una de **200** caracteres | — | — | pasa |
| B3.14 | Una de **201** caracteres | — | — | ⚠️ El front no avisa; el back rechaza (C3) |
| B3.15 | Borrar un carácter después de cumplir todo | los ✔ se actualizan al instante; el botón vuelve a deshabilitarse |

- [ ] **Ojito:** mostrar/ocultar la contraseña (y la de confirmar) funciona; al ocultar vuelve a puntos.
- [ ] **Pegar** la contraseña en los dos campos funciona.
- [ ] Gestor de contraseñas del navegador: ofrece **guardar** (autocomplete `new-password`) y no rellena solo el usuario de otra cuenta.

### R-B4. Confirmar contraseña
| # | Haces | Debes ver |
|---|---|---|
| B4.1 | Vacío y salir | **Campo requerido** o botón deshabilitado |
| B4.2 | Distinta a la contraseña | **Las contraseñas no coinciden**; botón deshabilitado |
| B4.3 | Igual pero con otra mayúscula (`prueba#2026a`) | **Las contraseñas no coinciden** |
| B4.4 | Igual, luego **cambiar la contraseña de arriba** | Vuelve a salir *no coinciden* (se revisa de nuevo) |
| B4.5 | Igual a la contraseña | Aviso desaparece |

### R-B5. Casillas legales
| # | Haces | Debes ver |
|---|---|---|
| B5.1 | Todo bien pero **sin marcar privacidad** | **Registrarse** deshabilitado; al marcar y desmarcar sale *Debes aceptar el aviso de privacidad para registrarte* |
| B5.2 | Todo bien pero **sin marcar términos** | Deshabilitado; sale *Debes aceptar los Términos y condiciones para registrarte* (⚠️ solo aparece al salir de la casilla) |
| B5.3 | **Leer el aviso de privacidad completo** | `/privacidad` abre en **pestaña nueva**; la casilla **no** se marca sola |
| B5.4 | **Leer los Términos y condiciones** | `/termConditions` en pestaña nueva; la casilla **no** se marca sola |
| B5.5 | Marcar las dos casillas y el resto bien | **Registrarse** se habilita |
| B5.6 | Marcar con el teclado (Tab + espacio) | Funciona |
| B5.7 | Tocar el **texto** de la casilla (no el cuadrito) | ⚠️ Anota si marca o no |

### R-B6. Habilitar el botón y el orden
- [ ] Llenar todo bien salvo una cosa cada vez (usuario, correo, contraseña, confirmar, privacidad, términos): en los 6 casos **Registrarse** queda deshabilitado.
- [ ] Llenar todo bien: **Registrarse** se habilita. Vaciar el usuario: se deshabilita otra vez.
- [ ] Enter en el último campo: manda el formulario **solo si** es válido (no manda uno inválido).

---

## C. Lo que responde el back (🔌 API, sin pantalla)

**Petición base** (todas con `Content-Type: application/json`):
```
POST https://qa.backend.novedades-jade.com.mx/mis-productos/v1/auth/registrar
{"userName":"qa.reg.c01","password":"Prueba#2026a","email":"claude-pruebas@novedades-jade.com.mx","aceptoPrivacidad":true,"aceptoTerminos":true}
```
**⚠️ Cada petición buena crea una cuenta real.** Para las pruebas que deben **fallar**, usa nombres distintos; para las que **pasan**, anótalas en **Limpieza** (sección M). Anota el código HTTP y el texto exacto.

| # | Cambio al cuerpo | Debes ver |
|---|---|---|
| C1 | Petición base | **200** con los datos del usuario (`id`, `username`, `email`, `enabled`…). **No** debe venir `password`, `codigoVerificacion` ni ningún código |
| C2 | `userName` ausente / `""` / `"   "` | **400** «El nombre de usuario es obligatorio» (mensaje de `RegistroRequest`) |
| C3 | `userName` de 2 caracteres | **400** «El nombre de usuario debe tener entre 3 y 100 caracteres» |
| C4 | `userName` de 3 caracteres | **200** (acepta; anota, ver B1.4) |
| C5 | `userName` de 100 / de 101 | 100 → **200**; 101 → **400** (entre 3 y 100) |
| C6 | `userName` con `<script>alert(1)</script>` | **400** «…no puede llevar los signos < > " ' & `» |
| C7 | `userName` con cada uno de `"`, `'`, `&`, `` ` `` (una prueba por signo) | **400** igual |
| C8 | `userName` `' OR '1'='1` | **400** (lleva `'`); no debe haber error 500 |
| C9 | `userName` con espacios dentro (`qa reg`) | Anota (el back lo acepta) |
| C10 | `userName` `ADMIN`, `admin`, `Admin` (si existe `admin`) | **Error** «El nombre de usuario ya está en uso» en el que ya exista; anota cuál mayúscula pasa (depende de la base) |
| C11 | `password` ausente / `""` / de 7 caracteres | **400** «La contrasena es obligatoria» / «…debe tener entre 8 y 200 caracteres» |
| C12 | `password` `aaaaaaaa` (8, sin mayúscula, número ni especial) | ⚠️ **200**: el back **no** revisa la fortaleza (solo la pantalla). Anota: si es así, quien use la API se salta las reglas |
| C13 | `password` de 200 / de 201 | 200 → pasa; 201 → **400** |
| C14 | `email` ausente / `""` | **400** «El email es obligatorio» |
| C15 | `email` `abc` / `abc@` / `a@@b.com` | **400** «El email debe tener un formato valido» |
| C16 | `email` de 151 caracteres | **400** «El email no puede superar los 150 caracteres» |
| C17 | `aceptoPrivacidad` `false` / ausente | **400** «Debes aceptar el aviso de privacidad para registrarte» |
| C18 | `aceptoTerminos` `false` | **Error** «Debes aceptar los Términos y condiciones para registrarte» |
| C19 | `aceptoTerminos` ausente o `null` | **200** (un front de antes no lo manda); anota |
| C20 | Cuerpo vacío `{}` | **400** con **todos** los avisos juntos o el primero; anota si el texto es entendible |
| C21 | Sin cuerpo / JSON roto (`{"userName":`) | **400**, **nunca 500**. Anota el texto |
| C22 | `userName` como número (`123`) o `null` | **400**; sin 500 |
| C23 | Campos de más (`"enabled":false`, `"rol":"ADMIN"`, `"correoVerificado":true`, `"roles":{...}`) | **200** pero esos campos **se ignoran**: la cuenta queda con rol de usuario y **sin verificar** (revisar en R-G3). Si queda ADMIN o verificada → 🔴 muy grave |
| C24 | `Content-Type: text/plain` o formulario | **415** u otro rechazo; sin 500 |
| C25 | `GET /v1/auth/registrar` | **405** (solo POST); sin 500 |
| C26 | Mismo usuario dos veces seguidas | 1.ª **200**, 2.ª error «El nombre de usuario ya está en uso» (ver también R-E1) |
| C27 | Petición con usuario nuevo **sin** token | Funciona (la ruta es pública) |
| C28 | Petición con un token **vencido o basura** en `Authorization` | ⚠️ Anota: debe seguir funcionando o dar 401; no 500 |

---

## D. Registro bueno 📬

### R-D1. El camino completo con pantalla (cuenta `qa.reg.01`)
- [ ] **Haces:** `/usuarios/registrar`, llenar: usuario `qa.reg.01`, correo `claude-pruebas@novedades-jade.com.mx`, contraseña **PW-OK** en las dos, las dos casillas → **Registrarse**.
  **Debes ver:** el formulario se limpia y te lleva a `/login/verificar-correo?u=qa.reg.01` (✉️ **Verifica tu correo**, *Enviamos un código de **6 dígitos** al correo vinculado a **qa.reg.01**…*).
- [ ] **Debes ver** (⚠️ mira las dos cosas): que **no** salga el aviso rojo **Error**; que el botón **Reenviar código** quede en **Reenviar en 60s** contando (porque ya se mandó el código al registrarte).
- [ ] 📬 **Pide código:** llega **un solo** correo con un código de 6 dígitos (no dos). Anota hora de envío, hora de llegada, remitente y asunto en la sección L.

### R-D2. Mientras se registra
- [ ] Doble clic rápido en **Registrarse**: se crea **una** cuenta (la segunda petición da «ya está en uso», pero la pantalla no debe quedarse con un error si la primera funcionó). Anota qué ves. Si llegan **dos** correos, anótalo.
- [ ] Mientras carga, **Registrarse** se deshabilita o muestra "cargando" (⚠️ anota; el código de `darAltaUser` no bloquea el botón).
- [ ] Apagar la conexión (modo avión) y tocar **Registrarse**: sale un aviso entendible (*Ocurrió un error al registrarse.*), el formulario **conserva** lo escrito y no se crea nada.
- [ ] Registrar y, **antes** de que cargue la pantalla de verificar, cerrar la pestaña: la cuenta **sí** queda creada (sin verificar). Ver R-H1.

### R-D3. ¿Qué pasa si falla el envío del correo? ⚠️
El front manda el código **después** de registrar; si esa llamada falla igual te lleva a verificar (sin `codigoEnviado`), y esa pantalla lo reintenta.
- [ ] Anota si alguna vez llegas a **Verifica tu correo** **sin** haber recibido correo. Debe bastar **Reenviar código** (o esperar el reintento automático).

---

## E. Datos repetidos

### R-E1. Usuario repetido
- [ ] **Haces:** registrar de nuevo `qa.reg.01` (ya existe) con el mismo correo. **Debes ver:** aviso rojo **Error** con *El nombre de usuario ya está en uso*. Anota el texto exacto. La pantalla **no** cambia a verificar y **no** llega otro correo.
- [ ] Repetirlo con otra contraseña y otro correo: igual (el usuario manda).

### R-E2. Mayúsculas en el usuario ⚠️
- [ ] Registrar `QA.REG.01` (existe `qa.reg.01`). Anota: ¿**deja** o dice «ya está en uso»? (depende de cómo compare la base).
- [ ] Si lo dejó: ¿en el login se distingue cuál cuenta abre cada uno? Anota (riesgo: dos cuentas casi iguales).
- [ ] Verificar y entrar con `qa.reg.01` escrito `QA.Reg.01` (R-F11).

### R-E3. Correo repetido ⚠️ (el back no lo revisa)
- [ ] **Haces:** registrar `qa.reg.02` con el **mismo** correo `claude-pruebas@…` (otra cuenta, otro usuario). **Debes ver:** lo deja registrar (anota si dice algo). 📬 llega otro código, **distinto** del de `qa.reg.01`.
- [ ] 📬 **Verificar por usuario:** con el código de `qa.reg.02`, verificar `qa.reg.02`. **Debe pasar** y `qa.reg.01` debe seguir **sin verificar**.
- [ ] 🔌 **Verificar escribiendo el correo en vez del usuario** (`userName` = `claude-pruebas@…`) con el código de `qa.reg.02`. ⚠️ El back toma el **primer** usuario con ese correo (`findFirstByEmailIgnoreCase`). Anota **a cuál cuenta** se le marcó el correo como verificado. Si es la equivocada → 🟡 hallazgo (dos cuentas, mismo correo, código de una valida la otra).
- [ ] **Olvidé mi contraseña** con ese correo: ⚠️ anota **a qué cuenta** le cambia la contraseña (también toma la primera). Debe avisarse al dueño: con correo repetido, el reseteo es ambiguo.
- [ ] Anota la decisión que queda por tomar: ¿se debe **impedir** el correo repetido?

### R-E4. Misma persona en dos pestañas
- [ ] Abrir el registro en dos pestañas, llenar las dos con el **mismo usuario**, tocar **Registrarse** en la primera y luego en la segunda. **Debe:** la primera crea la cuenta; la segunda avisa «ya está en uso». Anota si llegan 1 o 2 correos.

---

## F. Verificar el correo 📬 (`/login/verificar-correo`)

Se prueba con las cuentas que ya registraste (usa `qa.reg.01` salvo que diga otra).

### R-F1. La pantalla
- [ ] **Debes ver:** ✉️, **Verifica tu correo**, 6 casillas `● ● ● ● ● ●`, *El código vence en 15 minutos.*, **✓ Verificar y entrar** (deshabilitado), **¿No llegó el correo? Reenviar código**, **← Volver al login**.
- [ ] Escribir **letras** → no se escriben. Pegar `12ab56` → anota qué queda (H: solo dígitos).
- [ ] Menos de 6 dígitos → **Verificar y entrar** deshabilitado. Más de 6 → no deja pasar de 6.
- [ ] Escribir los dígitos con espacios (` 123 456 `) o pegarlos con espacios → anota si limpia los espacios o los rechaza.

### R-F2. Código bueno con la contraseña en memoria (el camino normal)
- [ ] 📬 **Haces:** registrarte con `qa.reg.03` y, **sin recargar**, escribir el código que pase el dueño → **Verificar y entrar**.
  **Debes ver:** botón **Verificando…**, luego entra solo (auto-login), limpia el carrito y va a `/productos/buscar`.
- [ ] ⚠️ Anota a dónde llegas: esta cuenta es de **cliente**; ¿`/productos/buscar` es una pantalla de admin? Si te manda a login o a "sin permiso", anótalo (el login normal manda a otro lado).
- [ ] Revisa que ahora **sí** hay sesión (menú de usuario, botón de salir).

### R-F3. Código bueno desde URL directa (sin la contraseña en memoria)
- [ ] 📬 **Haces:** registrar `qa.reg.04`, copiar la URL `/login/verificar-correo?u=qa.reg.04`, abrirla en **otra pestaña** (nueva) e ingresar el código.
  **Debes ver:** verifica, pero **no** entra solo: aviso **¡Correo verificado!** · *Ya puedes iniciar sesión.* · botón **Ir al login**.
- [ ] **Ir al login** lleva a `/login` y, con **PW-OK**, entra bien.

### R-F4. Código incorrecto
- [ ] 📬 **Haces:** escribir `000000` (que no sea el real). **Debes ver:** cuadro rojo con *Codigo de verificacion invalido* (sin acentos, tal cual lo manda el back). El campo conserva lo escrito o se limpia (anota).
- [ ] Escribir el código **bueno** después de un fallo: **debe** funcionar (un fallo no bloquea).

### R-F5. Cinco fallos seguidos 📬
- [ ] **Haces:** con `qa.reg.05`, escribir **5 códigos malos** seguidos (cada uno con 6 dígitos). **Debes ver:** los 5 dicen *Codigo de verificacion invalido*.
- [ ] **El sexto intento con el código bueno** (el original): **debe fallar** con *El codigo de verificacion expiro, solicita uno nuevo* (el código se invalida a los 5 fallos).
- [ ] **Reenviar código** → llega uno nuevo → ese sí funciona.
- [ ] ⚠️ Anota: ¿el contador de fallos se reinicia con el código nuevo? (sí: `intentos = 0`).

### R-F6. Código vencido (15 minutos) 📬
- [ ] **Haces:** registrar `qa.reg.06`, **esperar 16 minutos** sin verificar, escribir el código bueno. **Debes ver:** *El codigo de verificacion expiro, solicita uno nuevo*.
- [ ] **Reenviar código** → llega uno nuevo y ese sí funciona.
- [ ] Anota la hora exacta de envío y la de rechazo (el borde está en los 15:00).

### R-F7. Reenviar código 📬
- [ ] **Haces:** tocar **Reenviar código** (cuando ya pasaron los 60 s). **Debes ver:** el campo se **vacía**, botón **Reenviar en 60s** contando, llega **un** correo con código **distinto**.
- [ ] El código **anterior ya no sirve** (probarlo: *Codigo de verificacion invalido*).
- [ ] Tocar **Reenviar** durante la cuenta atrás: no hace nada (deshabilitado).
- [ ] Doble clic en **Reenviar código**: sale **un** correo, no dos.
- [ ] Pedir 3 reenvíos seguidos: solo sirve el **último** código. Anota cuántos correos llegaron y cuál sirve.

### R-F8. Recargar y volver atrás 📬
- [ ] **Haces:** en la pantalla de verificar, **recargar** (F5) justo después de registrarte. **Debes ver:** **no** manda un código nuevo (se acuerda 15 minutos en `sessionStorage`); el código que ya tenías en el correo sigue sirviendo. ⚠️ Anota si llegó un segundo correo.
- [ ] Recargar **después de 15 minutos**: sí pide uno nuevo solo (porque el anterior ya venció).
- [ ] Cerrar la pestaña y abrir `…/verificar-correo?u=qa.reg.07` en una pestaña nueva (sesión del navegador distinta): ⚠️ al no recordar el envío manda un código **no forzado**: si ya había uno vigente, el back lo **reutiliza** (no invalida el del correo). Anota si el código viejo sirve.
- [ ] Botón **Atrás** del navegador desde la pantalla de verificar: vuelve al registro (vacío). Anota si queda algo raro.
- [ ] **← Volver al login**: lleva a `/login`.

### R-F9. Entrar sin `?u=` o con un `u` raro
- [ ] `/login/verificar-correo` **sin** `?u=` → manda a `/login`.
- [ ] `?u=` vacío → manda a `/login`.
- [ ] `?u=usuarioquenoexiste` → ⚠️ la pantalla se ve igual; al verificar debe decir **Codigo de verificacion invalido** (no «Usuario no encontrado»). Con los cambios del 12-dic en QA, el reenviar responde 200 igual. Anota lo que se ve (H-10).
- [ ] `?u=<script>alert(1)</script>` → **no** se ejecuta nada; el texto se muestra como texto (o no se muestra). Anota.
- [ ] `?u=qa.reg.01%20` (con espacio) y `?u=QA.REG.01` → anota si encuentra la cuenta.

### R-F10. Cuenta que ya está verificada
- [ ] 📬 **Haces:** abrir `/login/verificar-correo?u=qa.reg.02` (ya verificada en R-E3) y tocar **Reenviar código**. **Debes ver:** ⚠️ antes del 12-dic: «El correo ya esta verificado»; después: 200 y mismo texto de siempre (y **no** llega correo). Anota lo que ves.
- [ ] Escribir cualquier código de 6 dígitos en esa cuenta: ⚠️ el back responde **éxito** si ya estaba verificada (`verificarCorreo` sale sin revisar el código). Anota: ¿entra? ¿qué mensaje? (revisar si esto deja saber qué cuentas existen y están verificadas).

### R-F11. Verificar con el usuario escrito de otra manera 🔌📬
- [ ] `POST /v1/auth/verificar-correo` con `userName` = `QA.REG.01` y el código bueno. Anota: ¿verifica? (la búsqueda por usuario depende de la base).
- [ ] Con `userName` = el **correo** y el código bueno de una cuenta (ver R-E3).
- [ ] Con `codigo` con espacios, con 5 o 7 dígitos, con letras, vacío, ausente → siempre **400** (sin 500); anota el texto.
- [ ] `userName` ausente/vacío → **400** «El nombre de usuario o correo es obligatorio».

### R-F12. Ir al login con la cuenta sin verificar (B5 del otro documento)
- [ ] Con `qa.reg.08` **sin verificar**: login con la contraseña **buena** → **403** «Debes verificar tu correo antes de iniciar sesión»; el front manda el código y te lleva a verificar.
- [ ] Con contraseña **incorrecta** → **401**, **no** la pantalla de verificar (no debe revelar que la cuenta existe).
- [ ] `POST /v1/auth/refresh` con una cuenta sin verificar: debe rechazar.

---

## G. Lo que queda creado al verificar

### R-G1. La sesión nueva
- [ ] Menú: ve lo de un **cliente** (tienda, pedidos, favoritos, mi perfil). **No** ve Sistema, Reportes, Usuarios, etc.
- [ ] Escribir a mano `/usuarios/buscar`, `/dashboard`, `/admin/negocio`, `/productos/agregar`: **no** deja entrar (a `/login` o a la tienda).
- [ ] Cerrar sesión y volver a entrar con la contraseña **PW-OK**: funciona; el `¿Olvidaste?` no se activa solo.
- [ ] Revisar con **ADMIN** (Sistema → Usuarios): la cuenta aparece **habilitada**, con rol de usuario normal, correo `claude-pruebas@…`, **aceptó privacidad** y **aceptó términos** con fecha y hora de hoy.

### R-G2. El cliente que se crea solo
- [ ] **Mi perfil** de la cuenta nueva (`/clientes/mi-perfil`): existe un cliente vinculado, con el correo `claude-pruebas@…` y **datos incompletos** (nombre y apellido vacíos). Anota qué dice la pantalla y si pide completar datos.
- [ ] Verificar **dos** veces la misma cuenta (R-F10) **no** crea un segundo cliente.
- [ ] ⚠️ Con dos cuentas con el mismo correo (R-E3): cada una crea **su** cliente con ese mismo correo. Anota si algún cliente falla o si luego un pedido se confunde (ver `docs/reglas-de-negocio-comprador-y-cache-pedidos.md`).

### R-G3. Que no se pueda saltar nada 🔌
- [ ] La cuenta de la prueba **C23** (con `"rol":"ADMIN"`, `"correoVerificado":true`): **sin verificar**, rol de usuario normal. Si no es así → 🔴.
- [ ] La respuesta de `/registrar` y la de `/verificar-correo` no traen ni la contraseña ni el hash ni el código.
- [ ] Un usuario nuevo **no** puede entrar a pantallas de admin ni llamar endpoints de admin (`GET /v1/usuarios` con su token → **403**).

---

## H. Cuentas a medias

### R-H1. Registrarse y abandonar
- [ ] **Haces:** registrar `qa.reg.09` y **cerrar** la pestaña sin verificar. **Debes ver (después):** la cuenta existe y **no** puede entrar (403); el nombre queda **ocupado**.
- [ ] ⚠️ Intentar registrar **otra vez `qa.reg.09`** (porque no se acuerda): sale «ya está en uso». Anota: ¿el usuario puede **recuperar** su cuenta? (debe entrar al login con su contraseña → manda a verificar → Reenviar código).
- [ ] ⚠️ Anota: ¿hay un límite de tiempo para que la cuenta sin verificar se **borre sola**? (no lo veo en el código: una cuenta abandonada ocupa el usuario para siempre). Si no hay, queda como decisión del dueño.
- [ ] ⚠️ Alguien que registra una cuenta con el **correo de otra persona** (el back no pide probar el correo antes de crear): la cuenta queda sin verificar y no sirve para entrar, pero el correo recibe un código. Anota qué ve la persona dueña del correo (remitente, texto) y si se entiende que debe ignorarlo.

### R-H2. Olvidé mi contraseña con cuenta sin verificar
- [ ] **Haces:** `/login/olvide-password` con `claude-pruebas@…` cuando **todas** las cuentas con ese correo están sin verificar. Anota: ¿manda código? ¿Se puede cambiar la contraseña y entrar? ¿Esa cuenta sigue marcada sin verificar al entrar? (riesgo: saltarse la verificación del correo usando "olvidé").

---

## I. Seguridad y cosas raras

- [ ] **Texto como código HTML** en usuario, correo y contraseña: el usuario **no** se ejecuta como HTML en ninguna pantalla (verificar, Sistema → Usuarios, avisos del admin).
- [ ] **Inyección** en usuario y correo (`'; DROP TABLE usuarios;--`): el usuario se rechaza por el `'`; el correo da *Formato inválido*. Sin errores 500 ni mensajes de base de datos.
- [ ] **Mensajes de error** que no deben aparecer: nombres de clases Java, `SQLException`, `Duplicate entry`, `could not execute`, trazas, nombres de tablas. Si sale cualquiera → hallazgo.
- [ ] **Sin saber si existe un usuario:** `/registrar` con un usuario existente **sí** lo dice («ya está en uso»); eso es normal en registro, pero anota si el mensaje es el mismo para todos los casos.
- [ ] **Cabecera `Origin` de otro sitio**: la petición de otro dominio es rechazada por CORS desde el navegador (probar desde la consola de otro sitio si es posible; si no, anotar «no se pudo»).
- [ ] **Enviar el mismo formulario 10 veces seguidas** con `curl` (usuarios distintos): en QA todas pasan (el límite está apagado). No debe haber 500. Anota el tiempo por petición.
- [ ] **Texto en otro idioma / caracteres raros** en el correo y el usuario (RTL, ceros de ancho, caracteres que se ven iguales: `qa.reg.01` con una `а` cirílica): anota si lo deja; riesgo de cuentas "gemelas".
- [ ] **Contraseña en la URL o el log:** al registrarse, la URL **no** lleva la contraseña (`/login/verificar-correo?u=qa.reg.01` solo lleva el usuario). Revisar la barra y el historial. ⚠️ La contraseña viaja en el `history.state` (en memoria) para el auto-login: anota si se queda al volver atrás y adelante.
- [ ] Revisar con ADMIN o en el log del back que la **contraseña no se guarde en claro** ni salga en el log (`log.info` con el cuerpo). Anota.

---

## J. Límite de intentos (solo en un ambiente con `rate-limit-habilitado` encendido: local o prod)

| # | Haces | Debes ver |
|---|---|---|
| J1 | 6 registros seguidos desde la misma IP en 15 min | El 6.º → **429** «Demasiados intentos de registro. Intente de nuevo en 15 minutos.» ⚠️ El front muestra **Ocurrió un error al registrarse.** (el cuerpo viene como texto simple). Anota qué ves |
| J2 | Mismo límite compartido | La clave por IP la comparten registro, login y olvidé-password (usa la IP sola como clave). Anota si 3 registros + 2 logins malos bloquean |
| J3 | `enviar-codigo-verificacion` 6 veces seguidas para el mismo usuario | 429 «Demasiados intentos. Intente de nuevo en 15 minutos.» (clave `verif-usr:<usuario>` y también por IP). El front dice *Demasiados intentos. Espera antes de solicitar otro código.* |
| J4 | `verificar-correo` 6 veces seguidas | 429 igual (clave por IP y por usuario) |
| J5 | Esperar 15 minutos | Vuelve a funcionar |
| J6 | Que 5 fallos de **otra** persona (otra IP) no bloqueen a un usuario legítimo | Solo si el límite por usuario no lo permite; anota (riesgo de bloquear la verificación de una cuenta ajena) |

En **QA** (límite apagado) lo único que se comprueba: **nunca** sale 429, aunque repitas 10 veces.

---

## K. Aparatos, navegadores y formas de usarlo

- [ ] **Celular** (Android e iPhone): el teclado correcto en cada campo (correo con `@`, código con números), no se pierde el formulario al abrir el aviso de privacidad (que abre pestaña nueva), todo cabe sin deslizar de lado.
- [ ] **Autocompletar:** el navegador no rellena el usuario con el de otra cuenta; no rellena la contraseña vieja.
- [ ] **Cambiar de aplicación a mitad** (ir a ver el correo y volver): en celular, la pantalla de verificar sigue ahí con el usuario correcto (R-F8).
- [ ] **Copiar el código del correo** y pegarlo: funciona.
- [ ] **Navegador en otro idioma** y **zoom al 200 %**: los avisos se leen.
- [ ] **Teclado solo** (Tab, Espacio, Enter): se llega a todos los campos, las casillas y los dos botones (**Registrarse** y **Reenviar código**); el link **¿Ya tienes cuenta? Iniciar sesión** se alcanza con Tab (H-11).
- [ ] **Modo noche:** todo se lee, incluidos los avisos de requisitos de contraseña, la barra de fuerza y el cuadro rojo de error.
- [ ] **Conexión lenta** (3G simulada): **Registrarse** no deja mandar dos veces; el aviso de espera se ve.

---

## L. El correo que llega 📬

Para cada correo recibido anota (el dueño o quien lo vea):

| Qué revisar | Debe ser |
|---|---|
| Remitente | Un nombre/dirección del negocio (anota cuál) |
| Asunto | Entendible y relacionado con verificar el correo (anota el texto) |
| Código | 6 dígitos, legible, fácil de copiar |
| Vigencia | Dice que dura **15 minutos** (si lo dice) |
| Contraseña | **Nunca** viene la contraseña en el correo |
| Saludo/nombre | Si trae el usuario, que sea el correcto |
| Acentos y símbolos | Se leen bien (sin `Ã©`) |
| Carpeta | Anota si llegó a **Recibidos** o a **Spam** |
| Tiempo | Segundos entre tocar **Registrarse** y que llegue (anota; >1 min es lento) |
| Celular | Se ve bien en el correo del teléfono |
| Enlaces | Si trae enlaces, llevan al sitio de QA (no a producción) |
| Correos de más | Un registro = **un** correo (no dos); un reenvío = un correo |

---

## M. Limpieza al terminar (no olvidar)

El dueño borrará el buzón `claude-pruebas@…`, pero **las cuentas y los clientes de prueba quedan en la base de QA**.

- [ ] Con **ADMIN** → Sistema → Usuarios: buscar `qa.reg.` y anotar cuáles quedaron (tabla de abajo).
- [ ] Deshabilitar o borrar esas cuentas **y** sus clientes vinculados (no se puede borrar si tienen pedidos; estas no deberían tener). ⚠️ No verifiqué en el código si hay una opción de **borrar** usuario en esa pantalla: si solo deja deshabilitar, anota que el nombre `qa.reg.xx` seguirá ocupado.
- [ ] Revisar que no quedaron pedidos, favoritos ni carritos de las cuentas de prueba.
- [ ] Confirmar que el buzón **ya no recibe** correos del sistema antes de borrarlo (si queda una cuenta sin verificar con ese correo, los códigos de "olvidé" y reenvío llegarán a un buzón borrado).

---

## Registro de códigos 📬 (llenar durante las pruebas)

| Prueba | Usuario | Hora en que se pidió | Código que pasó el dueño | Resultado |
|---|---|---|---|---|
| R-D1 | `qa.reg.01` | | | |
| R-E3 | `qa.reg.02` | | | |
| R-F2 | `qa.reg.03` | | | |
| R-F3 | `qa.reg.04` | | | |
| R-F5 | `qa.reg.05` | | | |
| R-F6 | `qa.reg.06` | | | |
| R-F8 | `qa.reg.07` | | | |
| R-F12 | `qa.reg.08` | | | |
| R-H1 | `qa.reg.09` | | | |

## Cuentas creadas (para la limpieza)

| Usuario | Cómo se creó (prueba) | Verificada | Borrada/deshabilitada |
|---|---|---|---|
| | | | |

---

## Resumen — lo que más conviene vigilar

1. **La fortaleza de la contraseña solo se revisa en la pantalla** (C12): el back acepta cualquier cosa de 8 a 200 caracteres.
2. **El correo no es único** (R-E3, R-H2): con dos cuentas con el mismo correo, el código por correo y "olvidé mi contraseña" toman **la primera** cuenta que encuentren.
3. **Verificar una cuenta ya verificada responde éxito sin revisar el código** (R-F10).
4. **Cuentas abandonadas** (R-H1): se quedan con el usuario ocupado y sin límite de tiempo.
5. **Usuario**: el front dice *Mínimo 4*, el back acepta 3 (B1.2–B1.4, H-03).
6. **H-02 / H-10 / H-11** de la ronda anterior: confirmar si ya están corregidas cuando se suba el back y el front.
7. **El orden del código y del correo**: un registro debe mandar **un** correo, y el código anterior debe dejar de servir al reenviar (R-F7, R-F8).

## Hallazgos (llenar al probar)

| # | Prueba | Qué hice | Qué esperaba | Qué salió | Gravedad |
|---|---|---|---|---|---|
| R-01 | | | | | |

## Lo que **no** se pudo comprobar leyendo el código

- **Cómo se ve el correo** (asunto, texto, diseño): lo arma `EmailService`, no lo leí línea por línea; se ve al recibirlo (sección L).
- **Si la base distingue mayúsculas** en el usuario (R-E2): depende del collation de MySQL; solo se sabe probando.
- **Si hay opción de borrar un usuario** desde Sistema → Usuarios (sección M).
- **Cómo cierra el servidor de correo si el buzón no existe**: al borrar `claude-pruebas@…`, el envío de códigos a una cuenta que aún lo use puede fallar o rebotar.
- **Tiempos reales de llegada del correo** (sección L).
