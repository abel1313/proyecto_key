# Resultados — Pruebas QA del registro (2026-12-12)

Basado en `docs/PRUEBAS_QA_REGISTRO_2026-12-12.md`. Ambiente: QA
(`https://qa.shop.novedades-jade.com.mx`, back en `qa.backend…`). Las pruebas se hicieron en el
navegador; las contraseñas y las dos casillas legales las puso el dueño (el navegador de pruebas no
escribe contraseñas ni acepta avisos). Los códigos de 📬 los pasó el dueño desde el buzón de pruebas.

Marcas: ✅ pasa · ⚠️ pasa con detalle · ❌ falla · 🔒 bloqueado (no se pudo probar) · 🟡 hallazgo.

> Las contraseñas de prueba ya están en el documento de pruebas (son de mentira y desechables). Aquí
> no se copia ninguna contraseña ni ningún código.

---

## A. Llegar a la pantalla

| # | Resultado | Notas |
|---|---|---|
| R-A1 | ✅ | Login → **Regístrate aquí** abre `/usuarios/registrar` con *Crea tu cuenta para comenzar*. |
| R-A2 | ⚠️ | **¿Ya tienes cuenta? Iniciar sesión** es un párrafo, no un link (sigue H-11). Las imágenes del carrusel izquierdo a veces cargan y a veces salen rotas (H-01). El menú lateral tapa el texto *Bolsas Key* (H-04). |

## B. Reglas de cada campo (sin mandar nada)

| # | Resultado | Notas |
|---|---|---|
| B1.1 | ✅ | Usuario vacío al salir del campo → *Campo requerido*. |
| B1.2 | ⚠️ 🟡 | Usuario de **1 letra** (`a`): la pantalla no avisa nada. El back exige 3–100, así que el error llega hasta mandar. |
| B1.6 | ⚠️ 🟡 | Usuario de **puros espacios**: la pantalla no avisa. El back lo rechaza (`@NotBlank`). |
| B2.1 | ✅ | Correo vacío → *Campo requerido*. |
| B2.2 | ✅ | `abc` → *Formato inválido*. |
| B2.4 | ⚠️ | `abc@dominio` (sin punto) lo acepta la pantalla. El back también (`@Email` lo deja pasar). |
| B2.7 | ✅ | Espacios antes y después del correo se quitan solos. |
| B2.10 | ✅ | `josé@dominio.com` → *Formato inválido*. |
| B2.12 | ✅ | `a@@b.com` → *Formato inválido*. |
| B3/B4 | 🔒 | Requisitos y confirmación de contraseña: el navegador de pruebas no escribe contraseñas. |

## C. API

🔒 Desde el ambiente de pruebas no se puede llamar al back con `curl` (lo bloquea el proxy). Todo C
queda para hacerlo con Postman o `curl` desde una máquina normal.

## D. Registro bueno

| # | Resultado | Notas |
|---|---|---|
| R-D1 | ✅ | `qa.reg.01` con el correo de pruebas: al presionar **Registrarse** pasa a `/login/verificar-correo?u=qa.reg.01`, sin aviso rojo, con **Reenviar en 60s** contando. El código llegó al buzón (lo pasó el dueño). |

## E. Datos repetidos

| # | Resultado | Notas |
|---|---|---|
| R-E2 | ✅ | `QA.REG.01` (mayúsculas) con `qa.reg.01` ya existente → aviso **Error · El nombre de usuario ya está en uso**. El usuario se compara sin importar mayúsculas. El formulario conserva lo escrito. |
| X-HTML | ✅ ⚠️ | Usuario `<b>qa.reg.03</b>`: la pantalla no avisa nada y deja presionar Registrarse; el back lo rechaza con **Datos invalidos: userName: El nombre de usuario no puede llevar los signos < > " ' & `**. No se crea cuenta. Bien protegido, pero el aviso llega tarde y muestra el nombre interno del campo (`userName`). Ver R-09. |
| R-E3 registro | ⚠️ | `qa.reg.02` con el **mismo** correo que `qa.reg.01`: deja registrar sin decir nada y llega otro código. |
| R-E3 por correo | ❌ 🟡 | Verificar escribiendo el **correo** en `?u=` con el código de `qa.reg.02` → **¡Correo verificado!**, pero `qa.reg.02` **sigue sin verificar** (después, `000000` en `qa.reg.02` dice *invalido*). El back tomó la primera cuenta con ese correo (`qa.reg.01`, ya verificada) y respondió éxito sin revisar el código. Ver R-08. |
| R-E3 por usuario | ✅ | Con `?u=qa.reg.02` y el mismo código: verifica. Como la pestaña ya no tenía la contraseña en memoria, sale **¡Correo verificado! · Ya puedes iniciar sesión** con **Ir al login** (igual que R-F3). |
| R-F8 | ✅ | Volver a abrir la pantalla de `qa.reg.02` en la misma pestaña no invalidó el código: el que ya estaba en el correo siguió sirviendo. |

## F. Verificar el correo

| # | Resultado | Notas |
|---|---|---|
| R-F1 (letras) | ❌ 🟡 | La caja del código **acepta letras**: `ab12cd` se escribe completo y habilita **Verificar y entrar**. El back responde *Codigo de verificacion invalido* y **cuenta como intento fallido** (5 fallos invalidan el código). Debería aceptar solo dígitos. |
| R-F2 | ⚠️ | Código bueno con la contraseña en memoria: **Verificando…** y entra solo. Llega a **`/tienda/buscar`** (no a `/productos/buscar` como dice el doc), con sesión (inicial **Q** y botón de salir). |
| R-F4 | ✅ | `111111` → *Codigo de verificacion invalido* (sin acentos, tal cual). El campo conserva lo escrito. Después de 2 fallos, el código bueno funciona. |
| R-F9 | ✅ | Sin `?u=` → manda a `/login`. `?u=<img src=x onerror=alert(1)>` se muestra como texto, no se ejecuta nada. |
| R-F9 (no existe) | ✅ | `?u=noexiste.qa.zz99` + `000000` → *Codigo de verificacion invalido*. |
| R-F10 | ❌ 🟡 | Cuenta **ya verificada** (`qa.reg.01`) + código cualquiera `000000` → **¡Correo verificado! · Ya puedes iniciar sesión.** Ver hallazgo R-03. |
| R-F10 (por correo) | ❌ 🟡 | `?u=claude-pruebas@…` (el **correo** en lugar del usuario) + `000000` → también **¡Correo verificado!** Ver R-03. |
| R-F5 | ✅ ⚠️ | `qa.reg.03` sin verificar: `000001` a `000005` → cada uno *Codigo de verificacion invalido*. El 6.º intento con el **código bueno** → **El codigo de verificacion expiro, solicita uno nuevo**. El bloqueo funciona, pero el mensaje dice *expiró* cuando en realidad se acabaron los intentos, y antes de eso no avisa cuántos intentos quedan. Ver R-10. |
| R-F7 | ✅ ⚠️ | **Reenviar código** (ya activo tras el bloqueo) → *Enviando…*, se vacía la caja y vuelve el contador *Reenviar en 59s*. No aparece ningún aviso de *Te enviamos un código nuevo*. |
| R-F7 (código viejo) | ✅ | Después del reenvío, el código anterior → *Codigo de verificacion invalido*. Solo sirve el nuevo. |
| R-F12 | ✅ | Login con `qa.reg.03` **sin verificar** (contraseña correcta) → no entra a la tienda: lo manda a **Verifica tu correo** de `qa.reg.03` y manda un código nuevo (contador *Reenviar en 60s*). Con ese código: **Verificando…** y entra solo a `/tienda/buscar` (otra vez con el filtro JUGUETES puesto, R-05). |
| Login usuario mal escrito | ✅ | Usuario que no existe + contraseña → *Usuario o contraseña incorrectos*, sin decir cuál de los dos falló. |
| Con sesión | ✅ | Abrir `/login/verificar-correo?u=qa.reg.01` estando dentro manda a la tienda. |

## G. Lo que queda creado

| # | Resultado | Notas |
|---|---|---|
| R-G1 menú | ✅ | Menú de cliente: inicio, tienda, mis pedidos, flores, promociones, favoritos, chat, QR. Nada de Sistema, Reportes ni Usuarios. |
| R-G1 rutas | ✅ | `/usuarios/buscar` y `/admin/negocio` escritas a mano mandan a la tienda. |
| R-G2 | ✅ | **Mi perfil** (`/clientes/mi-perfil`) muestra usuario `qa.reg.01`, el correo de pruebas y *Aceptaste el aviso de privacidad el 12/12/2026 11:21* (hora de CDMX, correcta). No muestra la aceptación de **términos** (solo la de privacidad). |
| Cerrar sesión | ✅ | El botón de salir lleva a `/login`. |

---

## Hallazgos

| ID | Gravedad | Qué pasa | Dónde | Recomendación |
|---|---|---|---|---|
| R-01 | 🟡 Media | Abrir `/login/verificar-correo?u=<usuario>` **manda pedir un código solo**, sin sesión y sin haberse registrado en ese navegador. A una cuenta sin verificar le llega un correo cada vez que alguien abre la liga en una pestaña nueva. Con el límite apagado (QA) se puede llenar de correos el buzón de alguien. | Front: pantalla de verificar (envío automático al abrir). Back: `/v1/auth/enviar-codigo-verificacion`. | Encender el límite en prod (ya existe: `verif-envio-ip` y `verif-usr`). En el front, mandar el código automático solo si viene del registro (`codigoEnviado` en el estado) y si no, esperar a que la persona toque **Reenviar código**. |
| R-02 | 🟢 Baja | La caja del código acepta letras y cada intento con letras **gasta** uno de los 5 intentos. | Front: input del código. | `inputmode="numeric"`, `pattern="[0-9]*"` y quitar lo que no sea dígito al escribir o pegar. En el back, rechazar con 400 sin contar intento si el código no son 6 dígitos (`@Pattern("\\d{6}")` en `VerificarCorreoUsuarioRequest`). |
| R-03 | 🟡 Media | **Se puede saber si una cuenta o un correo existe y ya está verificado.** Con una cuenta verificada, cualquier código responde éxito (*¡Correo verificado!*); con una que no existe, *Codigo de verificacion invalido*. Funciona también escribiendo el **correo** en `?u=`, así que cualquiera puede probar correos y saber cuáles tienen cuenta. | Back: `UsuarioVerificacionService.verificarCorreo` sale con `return` si `correoVerificado` es `true`, sin revisar el código. | Si ya está verificada, responder **igual** que un código inválido (o un mensaje neutro que no confirme nada), o comparar el código de todas formas. Encender el límite por IP en prod. Anotar en `TESTS_PENDIENTES.md`: *cuenta verificada + código equivocado → 400 igual que una cuenta que no existe*. |
| R-04 | 🟢 Baja | La pantalla no avisa usuario de 1 o 2 letras ni de puros espacios; el error llega hasta mandar. | Front: validadores del registro. | `Validators.minLength(3)`, `maxLength(100)` y un validador que rechace solo espacios, igual que el back. |
| R-05 | 🟢 Baja | Al verificar y entrar se llega a la tienda con el filtro **JUGUETES** ya puesto (*1 activo*), aunque la lista muestra bolsas y carteras. | Front: tienda (filtro guardado en el navegador). | Limpiar los filtros guardados al iniciar sesión con otra cuenta, y revisar que la etiqueta del filtro coincida con lo que se lista. |
| R-06 | 🟢 Baja | Al llegar a la tienda por una redirección se ve **No se encontraron productos** un momento antes de que carguen. | Front: tienda. | Mostrar "Cargando…" mientras llega la primera página. |
| R-08 | 🟡 Media | Con **dos cuentas con el mismo correo**, verificar escribiendo el correo dice *¡Correo verificado!* pero no verifica la cuenta nueva: el back toma la primera cuenta con ese correo. La persona cree que ya quedó y luego no puede entrar. Lo mismo pasará con **Olvidé mi contraseña** (cambia la contraseña de la primera cuenta). | Back: `buscarPorUsernameOEmail` → `findFirstByEmailIgnoreCase`; registro no revisa correo repetido. | Decisión del dueño: o **no permitir** correo repetido al registrar (lo más sencillo), o en verificar y olvidé aceptar solo el **usuario** cuando el correo tiene más de una cuenta. Arreglar también R-03. |
| R-09 | 🟢 Baja | La pantalla no avisa de los signos prohibidos en el usuario (`< > " ' &` y comilla invertida); solo el back los rechaza, y su mensaje muestra el nombre interno `userName`. | Front: validadores del formulario de registro. Back: mensaje de validación. | Front: `Validators.pattern` con los mismos signos y un texto en español. Back: que el mensaje diga "Usuario" en vez de `userName`. |
| R-10 | 🟢 Baja | Tras 5 códigos equivocados, el código bueno responde *El codigo de verificacion expiro*, no *demasiados intentos*; y en los fallos no se dice cuántos intentos quedan. La persona no entiende por qué su código "expiró" a los 2 minutos. | Back: `UsuarioVerificacionService.verificarCorreo` (mensaje al llegar a `MAX_INTENTOS_CODIGO`). Front: pantalla de verificar. | Mensaje propio: *Demasiados intentos, pide un código nuevo*, y desde el 3.er fallo *Te quedan N intentos*. Al reenviar, mostrar *Te enviamos un código nuevo*. |
| R-07 | 🟢 Baja | En una cuenta ya verificada, la pantalla de verificar dice *Enviamos un código de 6 dígitos…* aunque el back no manda nada. | Front: texto fijo. | Texto neutro: *Si tu cuenta necesita verificarse, te enviamos un código…*. |

## Cuentas creadas (para la limpieza)

| Usuario | Correo | ¿Verificada? | Notas |
|---|---|---|---|
| `qa.reg.01` | correo de pruebas | Sí | Creada 12/12/2026 11:21 (CDMX). Tiene cliente vinculado. |
| `qa.reg.02` | correo de pruebas (mismo) | Sí | Creada 12/12/2026 ~11:30 (CDMX). |
| `qa.reg.03` | correo de pruebas (mismo) | Sí | Creada 12/12/2026 11:56 (CDMX). Usada para 5 fallos, reenvío y login sin verificar; verificada 12:12. |

## Lo que queda bloqueado para mí

- Escribir contraseñas (lo hace el dueño tomando el control del navegador).
- Toda la sección C (API) y J (límite apagado en QA).
- K (celular, teclado, otros navegadores).
- G1 con ADMIN y M (limpieza): necesitan la cuenta de administrador.
- L (correos): falta que el dueño diga cuántos correos llegaron por registro, de qué remitente, con qué asunto y si cayeron en spam.

## Resumen de seguridad del registro

- **Lo que está bien:** usuario repetido (aunque cambie mayúsculas) se rechaza; signos HTML en el usuario se rechazan en el back; `?u=` con HTML se muestra como texto; 5 códigos malos bloquean el código; reenviar invalida el anterior; una cuenta sin verificar no entra; el login no dice si el usuario existe.
- **Lo que hay que arreglar primero (Media):** R-03 (cuenta verificada + cualquier código = éxito, deja saber qué correos tienen cuenta), R-08 (correo repetido: verificar y olvidé actúan sobre la primera cuenta) y R-01 (la liga de verificar manda correos a cualquiera sin límite en QA). Encender el límite por IP y por usuario en prod (`rateLimitHabilitado`).
- **Después (Baja):** R-02, R-04, R-09, R-10 y los textos R-07.
