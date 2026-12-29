package com.ventas.key.mis.productos.security;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.ventas.key.hexagonal.apikey.dominio.puerto.entrada.ValidarApiKeyCasoUso;
import com.ventas.key.hexagonal.apikey.infraestructura.entrada.seguridad.ApiKeyFilter;
import com.ventas.key.hexagonal.apikey.infraestructura.entrada.seguridad.IdentidadDeApiKey;
import com.ventas.key.mis.productos.filter.JwtAuthenticationFilter;

@Configuration
@EnableMethodSecurity
@Slf4j
public class SecurityConfig {

    @Autowired
    private JwtAuthenticationFilter jwtFilter;

    /**
     * Origenes CORS permitidos, por perfil (hallazgo 10 de SEGURIDAD_AUTH.md). Antes la lista
     * estaba hardcodeada aqui y era la misma para todos los ambientes, asi que produccion
     * aceptaba con credenciales dos origenes HTTP planos de desarrollo.
     */
    @Value("${seguridad.cors.origenes-permitidos}")
    private String[] origenesPermitidos;

    /** Simulador del bot (solo QA): clave propia para entrar sin token de admin. Vacía o simulador apagado = no hace nada. */
    @Value("${whatsapp.simulador.habilitado:false}")
    private boolean simuladorHabilitado;

    @Value("${whatsapp.simulador.clave:}")
    private String simuladorClave;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** API keys para asistentes externos (header X-API-Key), ver hexagonal/apikey. */
    @Autowired
    private ValidarApiKeyCasoUso validarApiKey;

    @Autowired
    private IdentidadDeApiKey identidadDeApiKey;

    /**
     * Fase 2 de PLAN_PERMISOS_PANTALLAS.md: en vez de hasRole("ADMIN") fijo, los endpoints con
     * una pantalla equivalente en el catálogo Menu/Submenu piden ROLE_ADMIN O cualquiera de las
     * authorities "PANTALLA_&lt;ruta&gt;" que {@link JwtAuthenticationFilter} calcula en cada
     * request (ver esa clase). ROLE_ADMIN sigue explícito aquí a propósito, como red de
     * seguridad: hoy ya tiene todas las pantallas via rol_submenu, pero si esa tabla alguna vez
     * queda incompleta para una pantalla nueva (como pasó con gestion-menu, ver
     * migration_fix_submenu_gestion_menu.sql) el admin no se queda bloqueado de su propio
     * endpoint mientras se corrige el catálogo.
     */
    private static String[] pantalla(String... rutas) {
        String[] authorities = new String[rutas.length + 1];
        authorities[0] = "ROLE_ADMIN";
        for (int i = 0; i < rutas.length; i++) {
            authorities[i + 1] = JwtAuthenticationFilter.PREFIJO_AUTORIDAD_PANTALLA + rutas[i];
        }
        return authorities;
    }

    // H-12 (QA 2026-12-12): el constructor de ResponseGeneric pone code=404 cuando data es null,
    // asi que un 401/403 HTTP llevaba "code":404 en el cuerpo. Aqui el code coincide con el HTTP.
    private static ResponseGeneric<Void> respuestaConCodigo(int codigo, String mensaje) {
        ResponseGeneric<Void> respuesta = new ResponseGeneric<>();
        respuesta.setCode(codigo);
        respuesta.setMensaje(mensaje);
        return respuesta;
    }

    /**
     * Fase 2 de permisos de accion (2026-08-27): igual que {@link #pantalla}, pero para las
     * operaciones de ESCRITURA (crear/editar/borrar) de una pantalla -- exige la authority
     * "PANTALLA_&lt;ruta&gt;_ESCRIBIR" que {@link JwtAuthenticationFilter} solo agrega cuando el
     * rol tiene esa pantalla en rol_submenu_escritura, no solo en rol_submenu. Antes de esto,
     * dar de alta una pantalla alcanzaba automaticamente para escribir en ella; ahora es un
     * segundo permiso explicito. Los GET de cada bloque siguen pidiendo {@link #pantalla} (ver
     * la pantalla no cambia), solo los metodos que modifican datos piden este.
     */
    private static String[] pantallaEscribir(String... rutas) {
        String[] authorities = new String[rutas.length + 1];
        authorities[0] = "ROLE_ADMIN";
        for (int i = 0; i < rutas.length; i++) {
            authorities[i + 1] = JwtAuthenticationFilter.PREFIJO_AUTORIDAD_PANTALLA + rutas[i]
                    + JwtAuthenticationFilter.SUFIJO_AUTORIDAD_ESCRITURA;
        }
        return authorities;
    }

    /**
     * Junta dos grupos de authorities para un endpoint que acepta cualquiera de los dos criterios
     * (ej. "tener la pantalla Agregar modelo" O "tener Escritura en Modelos"). Sirve para aflojar
     * un endpoint puntual sin aflojar el catch-all que lo cubria.
     */
    private static String[] unir(String[] a, String[] b) {
        // Deduplica: hasAnyAuthority() arma un Set.of() por dentro y este revienta el arranque
        // entero con "duplicate element: ROLE_ADMIN" si le llega repetida. Los dos grupos que se
        // unen aqui siempre traen ROLE_ADMIN, asi que concatenar a secas siempre lo duplicaba.
        Set<String> union = new LinkedHashSet<>();
        Collections.addAll(union, a);
        Collections.addAll(union, b);
        return union.toArray(new String[0]);
    }

    /**
     * Fase 3 de permisos (2026-08-27, piloto en Modelos): exige una accion puntual dentro de una
     * pantalla (ej. "eliminar" en "productos/buscar"), no solo el Editar general de esa pantalla
     * -- ver {@link JwtAuthenticationFilter#SUFIJO_AUTORIDAD_ACCION} y {@code AccionSubmenu}. Se
     * usa para los endpoints de UNA sola pantalla que antes caian en el catch-all de
     * {@link #pantallaEscribir}, compartido con otras pantallas hermanas (Modelos/Agregar
     * modelo/Agregar producto) -- separarlos permite, por ejemplo, dar "eliminar" sin dar
     * "habilitar" en Modelos, cosa que pantallaEscribir no podia distinguir.
     */
    private static String[] accion(String ruta, String clave) {
        return new String[] { "ROLE_ADMIN",
                JwtAuthenticationFilter.PREFIJO_AUTORIDAD_PANTALLA + ruta
                        + JwtAuthenticationFilter.SUFIJO_AUTORIDAD_ACCION + clave };
    }

    /** Cualquiera de varias acciones de la misma pantalla (o admin). */
    private static String[] acciones(String ruta, String... claves) {
        String[] authorities = new String[claves.length + 1];
        authorities[0] = "ROLE_ADMIN";
        for (int i = 0; i < claves.length; i++) {
            authorities[i + 1] = JwtAuthenticationFilter.PREFIJO_AUTORIDAD_PANTALLA + ruta
                    + JwtAuthenticationFilter.SUFIJO_AUTORIDAD_ACCION + claves[i];
        }
        return authorities;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        log.info("SecurityConfig cargado");
        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(ex -> ex
                        // No autenticado (token ausente, inválido o expirado) -> 401
                        // para que el interceptor del front dispare el refresh
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write(objectMapper.writeValueAsString(
                                    respuestaConCodigo(401, "Token inválido o expirado")));
                        })
                        // Autenticado pero sin el rol/permiso requerido -> 403
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write(objectMapper.writeValueAsString(
                                    respuestaConCodigo(403, "No tiene permisos para acceder a este recurso")));
                        })
                )
                .authorizeHttpRequests(auth -> auth

                        // ── Despacho ASINCRONO ────────────────────────────────────────────
                        // Un endpoint que devuelve DeferredResult (la pregunta abierta del escaner del celular, ver hexagonal/escanercodigo) pasa por
                        // los filtros una segunda vez (dispatch ASYNC) donde el filtro JWT -un OncePerRequestFilter- no corre y, al ser STATELESS, no
                        // hay contexto guardado: sin esta regla contestaba 401 aun con token valido. Es seguro: el primer pase (REQUEST) ya autorizo.
                        .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ASYNC, jakarta.servlet.DispatcherType.ERROR).permitAll()

                        // ── Preflight CORS ────────────────────────────────────────────────
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // ── Archivos de static/ que NO son del publico (hotfix 4, 2026-11-26) ─
                        // Spring publica classpath:/static/ en /**. Ahi viven los .sql de migracion (nombres de tablas, columnas, roles y permisos
                        // internos) y openapi.yml; el anyRequest().authenticated() del final dejaba que CUALQUIER cuenta con sesion (una clienta de
                        // la tienda) los bajara con GET /mis-productos/migration_xxx.sql. Se niegan para todos, tambien al admin: los .sql se corren
                        // a mano en la base, no por HTTP. Ant sobre la ruta (sin query string) y sin distinguir mayusculas. Los logos PNG se quedan.
                        // Ojo: "/x.sql/" (con diagonal final) tambien lo servia el handler de recursos; por eso los dos patrones llevan "/**" al final.
                        .requestMatchers(new org.springframework.security.web.util.matcher.AntPathRequestMatcher("/**/*.sql", null, false),
                                new org.springframework.security.web.util.matcher.AntPathRequestMatcher("/**/*.sql/**", null, false),
                                new org.springframework.security.web.util.matcher.AntPathRequestMatcher("/openapi.yml", null, false),
                                new org.springframework.security.web.util.matcher.AntPathRequestMatcher("/openapi.yml/**", null, false)).denyAll()

                        // ── Documentación / herramientas externas ─────────────────────────
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // Consulta de codigo postal: solo GET (revision de seguridad 2026-11-05: antes aceptaba cualquier metodo sin sesion).
                        .requestMatchers(HttpMethod.GET, "/v1/dipomex/**").permitAll()

                        // ── Chatbot (público para todos los visitantes) ───────────────────
                        .requestMatchers("/v1/chatbot/**").permitAll()
                        // Escanear un código de barras con el celular y recibirlo en la PC (tambien lo usa el buscador publico de la tienda)
                        // El canal de la CUENTA (PC y celular de la misma persona, sin QR) exige sesion iniciada; el resto del escaner es publico.
                        // Las FOTOS pesan (hasta ~500 KB cada una): solo el administrador (quien da de alta productos) puede mandarlas.
                        .requestMatchers(HttpMethod.POST, "/v1/escaner/canal/fotos").hasRole("ADMIN")
                        // Desde 2026-12-12 el canal pide la pantalla 'escaner-celular' (solo ROLE_ADMIN de entrada; se da a otro
                        // rol en Gestion de roles). Antes bastaba la sesion y un cliente podia usarlo. Ver migration_pantalla_escaner_celular.sql.
                        // Desde 2026-12-22 el escáner de QR de clientes tiene su propia pantalla 'escaner-qr' (migration_menu_desde_la_base.sql).
                        .requestMatchers("/v1/escaner/canal/**").hasAnyAuthority(pantalla("escaner-celular", "escaner-qr"))
                        .requestMatchers("/v1/escaner/**").permitAll()

                        // ── Destinos del generador de QR ──────────────────────────────────
                        // Cuelgan del permiso de la pantalla "Código QR de la tienda" (ruta 'qr')
                        // que ya existe en el menu -- no se invento una pantalla nueva. Ver la
                        // lista de destinos va con Ver; darlos de alta o cambiarlos, con Editar,
                        // que en esta pantalla si controla botones reales.
                        .requestMatchers(HttpMethod.GET, "/v1/qr-destinos/**").hasAnyAuthority(pantalla("qr"))
                        .requestMatchers("/v1/qr-destinos/**").hasAnyAuthority(pantallaEscribir("qr"))

                        // ── Filtros guardados (dominio preferenciafiltro) ─────────────────
                        // Basta con VER la pantalla: guardar tus filtros no cambia datos del negocio.
                        // Que no sea cliente se revisa en el servicio (un cliente puede tener
                        // "tienda/buscar"). Una pantalla desconocida pasa y el servicio responde 400.
                        .requestMatchers("/v1/preferencias-filtro/tienda-buscar").hasAnyAuthority(pantalla("tienda/buscar"))
                        .requestMatchers("/v1/preferencias-filtro/productos-buscar").hasAnyAuthority(pantalla("productos/buscar"))
                        .requestMatchers("/v1/preferencias-filtro/pedidos-mis-pedidos").hasAnyAuthority(pantalla("pedidos/mis-pedidos"))
                        .requestMatchers("/v1/preferencias-filtro/**").authenticated()

                        // ── Estado del negocio e imágenes de presentación (GET público) ──
                        // Vista previa para compartir un artículo (WhatsApp/Facebook): pública, solo lectura, sin datos internos.
                        .requestMatchers(HttpMethod.GET, "/v1/compartir/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/negocio/estado").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/negocio/contactos").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/negocio/redes-sociales/publico").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/presentacion/imagenes").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/presentacion/v3/imagenes").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/presentacion/imagenes/*/imagen").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/presentacion/v3/imagenes/*/imagen").permitAll()
                        // Datos legales del negocio (LFPC 76 bis III): los lee cualquiera (pie de página,
                        // Términos, Aviso de privacidad); los cambia quien escribe en Configuración del negocio.
                        .requestMatchers(HttpMethod.GET, "/v1/datos-legales").permitAll()
                        .requestMatchers("/v1/datos-legales/**", "/v1/datos-legales").hasAnyAuthority(pantallaEscribir("admin/negocio"))
                        // Categoría por defecto de los buscadores: la lee cualquiera, también un visitante sin sesión (tienda/buscar aplica los filtros a todos; no es información sensible); cambiarla pide escribir en «Filtros por defecto».
                        .requestMatchers(HttpMethod.GET, "/v1/negocio/filtros-por-defecto").permitAll()
                        .requestMatchers("/v1/negocio/filtros-por-defecto").hasAnyAuthority(pantallaEscribir("admin/filtros-defecto"))
                        .requestMatchers(HttpMethod.GET, "/v1/negocio/**").hasAnyAuthority(pantalla("admin/negocio"))
                        .requestMatchers("/v1/negocio/**").hasAnyAuthority(pantallaEscribir("admin/negocio"))
                        // «⚙️ Reglas del negocio» (2026-12-22): las públicas (días para recoger, textos del ticket, pago en
                        // línea…) las lee cualquiera; ver y cambiar el resto pide esa pantalla. Comisiones, IVA y meses
                        // van en la misma pantalla.
                        .requestMatchers(HttpMethod.GET, "/v1/reglas-negocio/publicas").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/reglas-negocio", "/v1/reglas-negocio/**").hasAnyAuthority(pantalla("admin/reglas-negocio"))
                        .requestMatchers("/v1/reglas-negocio", "/v1/reglas-negocio/**").hasAnyAuthority(pantallaEscribir("admin/reglas-negocio"))
                        .requestMatchers(HttpMethod.GET, "/v1/catalogo-pagos", "/v1/catalogo-pagos/**").hasAnyAuthority(pantalla("admin/reglas-negocio"))
                        .requestMatchers("/v1/catalogo-pagos", "/v1/catalogo-pagos/**").hasAnyAuthority(pantallaEscribir("admin/reglas-negocio"))
                        .requestMatchers(HttpMethod.GET, "/v1/presentacion/**").hasAnyAuthority(pantalla("admin/presentacion"))
                        .requestMatchers("/v1/presentacion/**").hasAnyAuthority(pantallaEscribir("admin/presentacion"))

                        // ── Personalización de tema -- catálogo dinámico de variables (GET
                        //    /activo público: hasta un visitante anónimo necesita el tema activo
                        //    para pintar la tienda; el resto del CRUD es solo ADMIN) ──────────
                        .requestMatchers(HttpMethod.GET, "/v1/tema-variable/activo").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/tema-variable/**").hasAnyAuthority(pantalla("personalizacion"))
                        .requestMatchers("/v1/tema-variable/**").hasAnyAuthority(pantallaEscribir("personalizacion"))

                        // ── Logos (misma pantalla "personalizacion" -- es parte de la marca).
                        //    GET /activo y GET /{id}/imagen públicos: el correo lo carga sin
                        //    sesión, y hasta un visitante anónimo puede necesitar mostrarlo. ────
                        .requestMatchers(HttpMethod.GET, "/logos/activo").permitAll()
                        .requestMatchers(HttpMethod.GET, "/logos/*/imagen").permitAll()
                        .requestMatchers(HttpMethod.GET, "/logos/**").hasAnyAuthority(pantalla("personalizacion"))
                        .requestMatchers("/logos/**").hasAnyAuthority(pantallaEscribir("personalizacion"))

                        // ── Auth ──────────────────────────────────────────────────────────
                        .requestMatchers("/v1/auth/login", "/v1/auth/registrar", "/v1/auth/refresh", "/v1/auth/validar",
                                "/v1/auth/olvide-password", "/v1/auth/restablecer-password",
                                "/v1/auth/enviar-codigo-verificacion", "/v1/auth/verificar-correo").permitAll()
                        .requestMatchers("/v1/auth/logout").permitAll()

                        // ── Cobro con tarjeta (dominio hexagonal pagotarjeta) ──────────────
                        // Devolver, solo administrador. El resto exige sesion; el controller comprueba que el
                        // pedido o cobro es del cliente (o que es admin) y responde 404 si no.
                        // Casilla "Acepta meses sin intereses" de productos y articulos (solo administrador).
                        .requestMatchers("/v1/acepta-msi/**").hasRole("ADMIN")
                        // Aviso (webhook) de Mercado Pago del pago en linea: sin sesion; se valida su firma x-signature
                        // dentro del controller (sin firma valida responde 401 y no hace nada).
                        .requestMatchers(HttpMethod.POST, "/v1/pagos-tarjeta/webhook").permitAll()
                        .requestMatchers(HttpMethod.POST, "/v1/pagos-tarjeta/*/devolver").hasRole("ADMIN")
                        .requestMatchers("/v1/pagos-tarjeta/**").authenticated()

                        // ── Webhook MercadoPago (llamada sin auth desde MP) ────────────────
                        .requestMatchers("/v1/mp/webhook").permitAll()

                        // ── Webhook Facebook -- comentarios (llamada sin auth desde Meta,
                        // validado por firma X-Hub-Signature-256 dentro del controlador) ──────
                        .requestMatchers("/v1/redes-sociales/facebook/webhook").permitAll()

                        // ── WhatsApp (API de Meta) ────────────────────────────────────────
                        // El webhook lo llama Meta sin nuestro JWT: la protección es la firma
                        // X-Hub-Signature-256 (WHATSAPP_APP_SECRET) que valida el controlador. Todo lo demás
                        // de /v1/whatsapp/** es la pantalla del panel (conversaciones, historial, contestar a
                        // mano): los GET piden la pantalla 'admin/whatsapp' y contestar, tomar o devolver al
                        // bot piden además su permiso de Escritura. El webhook va ANTES: el primero que
                        // coincide gana.
                        .requestMatchers("/v1/whatsapp/webhook").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/whatsapp/**").hasAnyAuthority(pantalla("admin/whatsapp"))
                        .requestMatchers("/v1/whatsapp/**").hasAnyAuthority(pantallaEscribir("admin/whatsapp"))

                        // ── Palabras clave (GET público; escritura solo ADMIN) ────────────
                        .requestMatchers(HttpMethod.GET, "/v1/palabras-clave/**").permitAll()
                        // Fase 3 de permisos (2026-09-05): "eliminar" separado del resto de
                        // escritura (crear/editar, que se quedan en pantallaEscribir abajo) --
                        // mismo criterio que ya se uso en Modelos/Tienda, para poder dar Editar
                        // sin dar Eliminar en Categorías.
                        .requestMatchers(HttpMethod.DELETE, "/v1/palabras-clave/delete")
                                .hasAnyAuthority(accion("palabras-clave", "eliminar"))
                        .requestMatchers("/v1/palabras-clave/**").hasAnyAuthority(pantallaEscribir("palabras-clave"))

                        // ── Productos (GETs públicos; escritura solo ADMIN) ────────────────
                        // Varias pantallas distintas escriben aca (Modelos, Agregar modelo,
                        // Agregar producto) -- cualquiera de las tres basta.
                        // Fase 3 de permisos (piloto en Modelos): estas 4 rutas son acciones
                        // puntuales de la tarjeta de producto en "Modelos" -- antes de que
                        // pantallaEscribir las capturara junto con todo lo demas de Productos,
                        // se separan para poder dar "eliminar" sin dar "habilitar", etc.
                        .requestMatchers(HttpMethod.DELETE, "/v1/productos/deleteBy/**")
                                .hasAnyAuthority(accion("productos/buscar", "eliminar"))
                        .requestMatchers(HttpMethod.PUT, "/v1/productos/*/habilitar", "/v1/productos/admin/habilitar-lote")
                                .hasAnyAuthority(accion("productos/buscar", "habilitar"))
                        // QA 2026-12-15 (Detalle de producto): "Compartir imágenes" del Detalle
                        // copia las fotos del producto a sus articulos. Antes solo lo veia
                        // ROLE_ADMIN en pantalla; ahora es una accion que se da desde Gestion de
                        // roles (migration_accion_productos_detalle.sql).
                        .requestMatchers(HttpMethod.POST, "/v1/productos/compartir-imagenes-variantes", "/v1/productos/compartir-imagenes-articulos")
                                .hasAnyAuthority(accion("productos/buscar", "compartir-imagenes-articulos"))
                        .requestMatchers(HttpMethod.GET, "/v1/productos/admin/sin-variantes/reporte", "/v1/productos/admin/sin-articulos/reporte")
                                .hasAnyAuthority(accion("productos/buscar", "descargar-excel"))
                        .requestMatchers(HttpMethod.GET, "/v1/productos/admin/**")
                                .hasAnyAuthority(pantalla("productos/buscar", "productos/agregar", "tienda/venta"))
                        .requestMatchers(HttpMethod.GET, "/v1/productos/**").permitAll()
                        // "Agregar Modelo" no tiene nada que editar: su unico boton crea el modelo.
                        // Exigirle Escritura obligaba a marcar en Gestion de roles un checkbox
                        // "\u270f\ufe0f Editar" que en esa pantalla no controla ningun boton visible, y
                        // dejaba la pantalla concedida pero inservible: entrabas y el guardar tronaba
                        // con 403 (reportado 2026-09-17, "solo con el permiso ya iba a poder entrar y
                        // agregar producto"). Crear queda cubierto por tener la pantalla; update,
                        // delete y habilitar siguen pidiendo Escritura/accion en los matchers de
                        // arriba y en el catch-all de abajo. Se conservan las authorities de
                        // Escritura de las 3 pantallas hermanas para no quitarle el alta a ningun
                        // rol que hoy la tenga por esa via.
                        .requestMatchers(HttpMethod.POST, "/v1/productos/save")
                                .hasAnyAuthority(unir(
                                        pantalla("productos/agregar"),
                                        pantallaEscribir("productos/buscar", "productos/agregar", "tienda/venta")))
                        .requestMatchers("/v1/productos/**")
                                .hasAnyAuthority(pantallaEscribir("productos/buscar", "productos/agregar", "tienda/venta"))

                        // ── Tienda / variantes (GETs públicos; escritura solo ADMIN) ────────
                        // Gestionar promociones usa /tienda/v1/admin/filtrar para su buscador de
                        // variantes embebido -- sin admin/promociones aca, ese permiso solo
                        // alcanzaba para el CRUD propio de promociones pero no para buscar la
                        // variante a promocionar.
                        // Stock disponible: cuanto queda libre para armar modelos. Nunca publico --
                        // expone el inventario real del negocio, que no es asunto del cliente.
                        // El reporte de descuadres va aparte porque es diagnostico de datos rotos.
                        // Agregar/quitar stock al modelo desde Agregar articulo (2026-10-08): el mismo
                        // permiso que ya pedia el ajuste dentro del guardado del articulo (B1) y que
                        // actualizar el modelo.
                        .requestMatchers(HttpMethod.PUT, "/v1/stock/producto/*/ajuste")
                                .hasAnyAuthority(pantallaEscribir("productos/buscar", "productos/agregar", "tienda/venta"))
                        .requestMatchers(HttpMethod.GET, "/v1/stock/admin/**")
                                .hasAnyAuthority(pantalla("productos/buscar"))
                        .requestMatchers(HttpMethod.GET, "/v1/stock/**")
                                .hasAnyAuthority(pantalla("productos/buscar", "productos/agregar", "tienda/venta",
                                        "tienda/update"))

                        // Renombre variante -> articulo (2026-10-01): /v2/articulos es el mismo
                        // recurso que /v1/variantes (mismo controller). Cada regla de abajo lleva
                        // las dos rutas, en el mismo lugar, para que se evaluen en el mismo orden.
                        // Si se agrega una regla de /v1/variantes, va tambien con /v2/articulos:
                        // si no, la ruta /v2 cae en el GET publico de abajo (ver TESTS_PENDIENTES.md).
                        // Buscador del detalle de pedido: lo usa quien puede agregar o cambiar
                        // articulos de un pedido. Va antes del GET /v1/variantes/** publico.
                        .requestMatchers(HttpMethod.GET, "/v1/variantes/para-pedido", "/v2/articulos/para-pedido")
                                .hasAnyAuthority(unir(accion("pedidos/mis-pedidos", "agregar-articulo"),
                                        accion("pedidos/mis-pedidos", "cambiar-articulo")))
                        // Filtros de Tienda → Buscar (2026-10-08): quien tiene en Gestión de roles alguno de
                        // los filtros de admin de Tienda (stock, imágenes, habilitados, código, fecha) busca
                        // por admin/filtrar aunque no tenga las pantallas de Catálogo. Antes la pantalla le
                        // ofrecía el filtro y aquí le tocaba 403. Mismos datos que el catálogo público (sin
                        // costos). /v2/articulos va en espejo para cuando llegue el renombrado.
                        .requestMatchers(HttpMethod.GET, "/v1/variantes/admin/filtrar", "/v2/articulos/admin/filtrar")
                                .hasAnyAuthority(unir(pantalla("productos/buscar", "productos/agregar", "tienda/venta",
                                        "admin/promociones"),
                                        acciones("tienda/buscar", "filtro-con-stock", "filtro-sin-stock",
                                                "filtro-con-imagenes", "filtro-sin-imagenes", "filtro-habilitados",
                                                "filtro-no-habilitados", "filtro-codigo-generado", "filtro-codigo-real",
                                                "filtro-fecha-creacion")))
                        .requestMatchers(HttpMethod.GET, "/v1/variantes/admin/**", "/v2/articulos/admin/**")
                                .hasAnyAuthority(pantalla("productos/buscar", "productos/agregar", "tienda/venta",
                                        "admin/promociones"))
                        // El CRUD generico heredado de AbstractController devuelve la entidad
                        // Variantes cruda -> arrastra el Producto completo, con precio_costo y
                        // precio_rebaja, y sin el filtro de catalogo publico (listaba tambien
                        // variantes deshabilitadas y sin stock). Estaba cayendo en el permitAll de
                        // abajo, asi que cualquiera sin token podia sacar el margen de la tienda
                        // con /v1/variantes/getAll?page=0&size=1000. El front no los usa (usa
                        // /v1/variantes/buscar y /v1/variantes/buscar-filtrado), asi que pasan a ADMIN.
                        .requestMatchers(HttpMethod.GET, "/v1/variantes/getAll", "/v1/variantes/getOne/**",
                                "/v2/articulos/getAll", "/v2/articulos/getOne/**")
                                .hasAnyAuthority(pantalla("productos/buscar", "productos/agregar", "tienda/venta"))
                        .requestMatchers(HttpMethod.GET, "/v1/variantes/**", "/v2/articulos/**").permitAll()
                        // Fase 3 de permisos (piloto en Modelos): "Crear variantes" (🧩) de la
                        // tarjeta de producto en Modelos, antes capturado por el catch-all de abajo.
                        .requestMatchers(HttpMethod.POST, "/v1/variantes/inicializarDesdeProducto", "/v2/articulos/inicializarDesdeProducto")
                                .hasAnyAuthority(accion("productos/buscar", "crear-variantes"))
                        // Fase 3 de permisos, extendida a "tienda/buscar" (2026-09-04): habilitar
                        // /deshabilitar variante (individual y en lote) desde la vitrina Tienda --
                        // antes caia en el catch-all de pantallaEscribir de abajo, que ni siquiera
                        // incluye "tienda/buscar" en su lista, asi que un rol no-ADMIN con esa
                        // pantalla nunca podia usar este boton pese a tenerla asignada.
                        .requestMatchers(HttpMethod.PUT, "/v1/variantes/*/habilitar", "/v1/variantes/admin/habilitar-lote",
                                "/v2/articulos/*/habilitar", "/v2/articulos/admin/habilitar-lote")
                                .hasAnyAuthority(accion("tienda/buscar", "habilitar"))
                        // Baja logica del modelo (habilitado=0 + borra sus imagenes). Accion
                        // propia como el "eliminar" de Modelos: se puede dar sin dar "habilitar".
                        // Ver migration_accion_tienda_eliminar.sql.
                        .requestMatchers(HttpMethod.DELETE, "/v1/variantes/deleteBy/**", "/v2/articulos/deleteBy/**")
                                .hasAnyAuthority(accion("tienda/buscar", "eliminar"))
                        // Cambiar precio normal / con descuento desde la tarjeta de Tienda (💲).
                        // Desde 2026-09-29 es por articulo (PUT) y DELETE lo regresa al del
                        // producto. Ver migration_accion_tienda_cambiar_precio.sql.
                        .requestMatchers(HttpMethod.PUT, "/v1/precios/**")
                                .hasAnyAuthority(accion("tienda/buscar", "cambiar-precio"))
                        .requestMatchers(HttpMethod.DELETE, "/v1/precios/**")
                                .hasAnyAuthority(accion("tienda/buscar", "cambiar-precio"))
                        // Consultar el precio con descuento de un articulo (R9): ya no viaja en las
                        // listas de la tienda. Lo pide el carrito del admin (👁 / "Usar"), el detalle
                        // del pedido ("Otro precio") y el 💲 al abrirse.
                        .requestMatchers(HttpMethod.GET, "/v1/precios/**")
                                .hasAnyAuthority(accion("tienda/buscar", "cambiar-precio"))
                        // Catalogos de flores y Administrar ramos armados suben fotos de sus
                        // variantes via /v1/variantes/guardarConImagenes (mismo endpoint generico de
                        // Variantes) -- sin esto, dar solo el permiso de esas pantallas no alcanzaba
                        // para guardar una foto y el usuario se topaba con un 403 "escondido".
                        //
                        // "tienda/buscar" agregado 2026-09-08: el boton ✏️ Editar de la tarjeta de
                        // variante EN Tienda (buscar.component.ts, editarVariante()) pega a este
                        // mismo endpoint -- antes su Editar dependia "prestado" del permiso de
                        // tienda/venta (front) sin que el back siquiera lo aceptara para tienda/buscar,
                        // asi que un rol con Editar en tienda/buscar pero no en tienda/venta se topaba
                        // con un 403, y el checkbox de Editar de esa pantalla en Gestion de roles no
                        // controlaba nada real (reportado por el usuario con capturas, 2026-09-08).
                        .requestMatchers("/v1/variantes/**", "/v2/articulos/**")
                                .hasAnyAuthority(pantallaEscribir("productos/buscar", "productos/agregar", "tienda/venta",
                                        "tienda/buscar", "flores/catalogos", "flores/ramos-admin"))

                        // ── Carga rápida de imágenes (crea producto+variante borrador) ─────
                        .requestMatchers(HttpMethod.GET, "/v1/carga-imagenes/**").hasAnyAuthority(pantalla("carga-imagenes"))
                        .requestMatchers("/v1/carga-imagenes/**").hasAnyAuthority(pantallaEscribir("carga-imagenes"))

                        // ── Imágenes (GETs públicos excepto caché; escritura solo ADMIN) ────
                        .requestMatchers(HttpMethod.GET, "/v1/imagenes/cache/**", "/v1/imagenes/v3/cache/**").hasRole("ADMIN")
                        // HEAD solo del archivo y la miniatura (nunca de /cache/**): Meta puede revisar la liga de una foto de WhatsApp con HEAD antes de bajarla.
                        .requestMatchers(HttpMethod.HEAD, "/v1/imagenes/file/*", "/v1/imagenes/thumbnail/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/imagenes/**").permitAll()
                        // QA 2026-12-15: quitar varias fotos desde el Detalle de producto (✕ y
                        // "Eliminar"). Es una accion de productos/buscar que se da desde Gestion
                        // de roles; lo demas de imagenes sigue siendo solo ADMIN.
                        .requestMatchers(HttpMethod.DELETE, "/v1/imagenes/*/imagenes", "/v1/imagenes/v3/*/imagenes")
                                .hasAnyAuthority(accion("productos/buscar", "quitar-imagenes"))
                        .requestMatchers("/v1/imagenes/**").hasRole("ADMIN")

                        .requestMatchers("/v1/api-keys", "/v1/api-keys/**").hasRole("ADMIN")
                        .requestMatchers("/v1/correos-enviados", "/v1/correos-enviados/**").hasRole("ADMIN")

                        // ── Usuarios (gestion de cuentas/roles/permisos: solo ADMIN) ──────
                        // Antes publico: devolvia el id de cliente de CUALQUIER usuario. El front solo lo llama con sesion y con el id propio; el controlador
                        // ademas exige que sea el mismo usuario o un administrador (revision de seguridad 2026-11-05).
                        .requestMatchers(HttpMethod.GET, "/v1/usuarios/buscarClientePorIdUsuario/**").authenticated()
                        // Menú izquierdo de quien tiene sesión: cada quien recibe solo sus pantallas (2026-12-14, falla 1.1.3).
                        .requestMatchers(HttpMethod.GET, "/v1/usuarios/mi-menu").authenticated()
                        // Menú izquierdo de quien no ha entrado (2026-12-22): solo lo marcado TODOS o SIN_SESION en la base.
                        .requestMatchers(HttpMethod.GET, "/v1/menu-lateral/sin-sesion").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/usuarios/**").hasAnyAuthority(pantalla("usuarios/buscar"))
                        .requestMatchers("/v1/usuarios/**").hasAnyAuthority(pantallaEscribir("usuarios/buscar"))

                        // ── Clientes (alta/edicion propia para autenticado — control de
                        //    propiedad en ClienteControllerImpl; busqueda y baja solo ADMIN) ──
                        .requestMatchers(HttpMethod.GET, "/v1/clientes/buscar").hasAnyAuthority(pantalla("clientes/buscar"))
                        .requestMatchers(HttpMethod.DELETE, "/v1/clientes/**").hasAnyAuthority(pantallaEscribir("clientes/buscar"))
                        // CRUD heredado de AbstractController: devolvia a CUALQUIER usuario con sesion todos los clientes (nombre, correo,
                        // telefono, direcciones) con getAll?size=100000 / getOne/{id}, y update/{id} guardaba un Cliente crudo sin revisar
                        // dueno. El front no los usa (usa buscar, buscarPorIdCliente y save, que si revisan al dueno): quedan para quien
                        // tiene la pantalla Clientes.
                        .requestMatchers(HttpMethod.GET, "/v1/clientes/getAll", "/v1/clientes/getOne/**").hasAnyAuthority(pantalla("clientes/buscar"))
                        .requestMatchers(HttpMethod.PUT, "/v1/clientes/update/**").hasAnyAuthority(pantallaEscribir("clientes/buscar"))
                        // Baja sin borrar / reactivar: solo quien puede editar Clientes (2026-12-25).
                        .requestMatchers(HttpMethod.PUT, "/v1/clientes/*/baja", "/v1/clientes/*/reactivar").hasAnyAuthority(pantallaEscribir("clientes/buscar"))
                        .requestMatchers("/v1/clientes/**").authenticated()

                        // ── Cliente sin registro (alta + verificacion de correo, solo ADMIN
                        //    lo captura durante la venta directa) ──────────────────────────
                        .requestMatchers(HttpMethod.GET, "/v1/clientes-sin-registro/**").hasAnyAuthority(pantalla("tienda/venta-directa"))
                        .requestMatchers("/v1/clientes-sin-registro/**").hasAnyAuthority(pantallaEscribir("tienda/venta-directa"))

                        // ── Pedidos (consulta y alta para autenticado; gestión solo ADMIN) ──
                        // buscarClientePedido busca SIN filtro de dueño en TODOS los pedidos de
                        // TODOS los clientes (PedidoServiceImpl.buscarClientePorPedido) -- es la
                        // busqueda global del admin, nunca fue pensada para un cliente. Estaba
                        // cayendo en el .authenticated() de abajo, asi que cualquier usuario
                        // logueado podia buscar y ver los pedidos de cualquier otro cliente
                        // (encontrado 2026-08-27, junto con la misma IDOR en findPedido/**).
                        .requestMatchers(HttpMethod.GET, "/v1/pedidos/buscarClientePedido").hasRole("ADMIN")
                        // La lista con todos los filtros (dominio busquedapedido, 2026-10-06): misma
                        // busqueda global que buscarClientePedido, mismo permiso.
                        .requestMatchers(HttpMethod.GET, "/v1/pedidos/buscar").hasRole("ADMIN")
                        // Cuantos pedidos Pendiente van atrasados, para el aviso junto al sobre (hexagonal/pedidoatrasado,
                        // 2026-12-17). Se abre a otros roles con la accion "aviso-atrasados" de Mis pedidos.
                        .requestMatchers(HttpMethod.GET, "/v1/pedidos/atrasados/conteo")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "aviso-atrasados"))
                        // CRUD heredado de AbstractController (PedidoController): getAll/getOne devolvian TODOS los pedidos (direccion, lat/long,
                        // receptor, totales) a cualquier usuario con sesion, y save/update/delete guardaban un Pedido crudo SIN pasar por
                        // savePedido (que es lo que valida precios y estados): un cliente podia marcar su pedido como pagado o con total 1.
                        // El front solo usa savePedido, findPedido, detalle y los endpoints propios, asi que se cierran.
                        .requestMatchers(HttpMethod.GET,    "/v1/pedidos/getAll", "/v1/pedidos/getOne/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST,   "/v1/pedidos/save").denyAll()
                        .requestMatchers(HttpMethod.PUT,    "/v1/pedidos/update/**").denyAll()
                        .requestMatchers(HttpMethod.DELETE, "/v1/pedidos/delete").denyAll()
                        .requestMatchers(HttpMethod.GET,    "/v1/pedidos/**").authenticated()
                        .requestMatchers(HttpMethod.POST,   "/v1/pedidos/savePedido").authenticated()
                        .requestMatchers(HttpMethod.POST,   "/v1/pedidos/*/notificar").hasRole("ADMIN")
                        // El cliente edita los datos de entrega (direccion, mapa, zona) de SU
                        // PROPIO pedido -- PedidoServiceImpl.editarDatosEntrega ya valida dueno
                        // vs ADMIN (mismo patron que ResenaServiceImpl). Antes esta ruta caia en
                        // el hasRole("ADMIN") de abajo: el front ya tenia el modal "Info de
                        // entrega" armado para el cliente (mapa, zona) pero el back lo rechazaba
                        // con 403 en cualquier intento real de un cliente (encontrado 2026-08-25,
                        // curl real de un ROLE_USUARIO contra PUT /v1/pedidos/99/entrega).
                        .requestMatchers(HttpMethod.PUT,    "/v1/pedidos/*/entrega").authenticated()
                        // Cambiar la forma de cobro de un pedido ya creado (2026-09-22). Va como
                        // accion puntual y no en el hasRole("ADMIN") de abajo porque es una
                        // accion de dinero que el negocio quiere poder delegar a quien cobra en
                        // mostrador sin darle el resto de la gestion de pedidos. accion() ya deja
                        // pasar a ROLE_ADMIN, asi que el admin no pierde nada.
                        .requestMatchers(HttpMethod.PUT,    "/v1/pedidos/*/tipo")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "cambiar-tipo"))
                        // Regresar a «Falta pagar» un pedido de contado cobrado por error (2026-12-22): mismo permiso que anular un pago.
                        .requestMatchers(HttpMethod.PUT,    "/v1/pedidos/*/regresar-a-falta-pagar")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "anular-abono"))
                        // Editar los articulos de un pedido ya creado (2026-09-22, dominio
                        // hexagonal pedidoarticulo). Tres acciones separadas a proposito: se
                        // puede querer que alguien agregue articulos sin poder desarmar una
                        // promocion, que es una decision de dinero mas grande. Van ANTES de los
                        // catch-all de abajo, que si no se los comen.
                        .requestMatchers(HttpMethod.POST,   "/v1/pedidos/*/articulos")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "agregar-articulo"))
                        // Agregar los datos del cliente a un pedido que no los tiene: solo el administrador.
                        .requestMatchers(HttpMethod.POST,   "/v1/pedidos/*/datos-cliente").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT,    "/v1/pedidos/*/datos-cliente").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT,    "/v1/pedidos/*/datos-visibles").hasRole("ADMIN")
                        // Pasar un articulo de un pedido a otro cliente (pedido nuevo): decision de dinero, solo el administrador.
                        .requestMatchers(HttpMethod.POST,   "/v1/pedidos/*/articulos/*/pasar-a-cliente").hasRole("ADMIN")
                        // Cambiar SOLO el precio de una linea del pedido: decision de dinero, solo el administrador.
                        .requestMatchers(HttpMethod.PUT,    "/v1/pedidos/*/articulos/*/precio").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT,    "/v1/pedidos/*/articulos/*")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "cambiar-articulo"))
                        .requestMatchers(HttpMethod.DELETE, "/v1/pedidos/*/promociones/*")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "quitar-promocion"))
                        // Entrega aparte del pago (2026-10-06, dominio hexagonal entrega):
                        // 📦 Entregar y regresarlo a "Falta entregar" son acciones separadas
                        // (regresar es solo admin por default). Antes del catch-all.
                        .requestMatchers(HttpMethod.POST,   "/v1/pedidos/*/entrega")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "entregar"))
                        .requestMatchers(HttpMethod.DELETE, "/v1/pedidos/*/entrega")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "regresar-entrega"))
                        .requestMatchers(HttpMethod.PUT,    "/v1/pedidos/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/v1/pedidos/**").hasRole("ADMIN")

                        // Unir pedidos (dominio hexagonal grupopedido). Abonar al grupo usa la
                        // misma accion que abonar a un pedido suelto; consultar lo puede quien
                        // tenga cualquiera de las dos, para que quien cobra vea el grupo.
                        .requestMatchers(HttpMethod.POST, "/v1/grupos-pedido/*/abonos")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "abonar"))
                        // Cobrar el grupo de contado confirma cada pedido igual que
                        // PUT /v1/pedidos/confirmar/{id}, que es solo ADMIN: mismo nivel aqui.
                        .requestMatchers(HttpMethod.POST, "/v1/grupos-pedido/*/cobrar-contado").hasRole("ADMIN")
                        // Cambiar la forma de cobro del grupo completo (R20): el mismo permiso que
                        // "🔁 Cambiar forma de cobro" de un pedido suelto (PUT /v1/pedidos/*/tipo).
                        .requestMatchers(HttpMethod.PUT, "/v1/grupos-pedido/*/tipo")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "cambiar-tipo"))
                        // El buscador de "Unir pedidos" solo le sirve a quien puede unir.
                        .requestMatchers(HttpMethod.GET, "/v1/grupos-pedido/candidatos")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "unir-pedidos"))
                        .requestMatchers(HttpMethod.GET, "/v1/grupos-pedido/**")
                                .hasAnyAuthority(unir(accion("pedidos/mis-pedidos", "unir-pedidos"),
                                        accion("pedidos/mis-pedidos", "abonar")))
                        .requestMatchers("/v1/grupos-pedido/**")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "unir-pedidos"))

                        // "Entregas por zona" (2026-09-04, permisos finos agregados 2026-09-05):
                        // el cliente en el checkout solo elige la zona, nunca ve ni toca esto. Ver
                        // pendientes (View) vs programar/avisar por correo (Escritura) -- ver
                        // migration_submenu_entregas_zona.sql.
                        .requestMatchers(HttpMethod.GET, "/v1/entregas-zona/**").hasAnyAuthority(pantalla("entregas-zona"))
                        .requestMatchers("/v1/entregas-zona/**").hasAnyAuthority(pantallaEscribir("entregas-zona"))

                        // ── Dinero al cancelar (R-D1, dominio dinerodevuelto, 2026-12-17) ──
                        // Lo consultan los diálogos de Cancelar y de Abonar de Mis pedidos; las salidas de dinero, solo ADMIN.
                        .requestMatchers(HttpMethod.GET, "/v1/dinero-devuelto/salidas").hasRole("ADMIN")
                        // El detalle del pedido también lo consulta después de editar artículos, para ver si sobró dinero (R-E1).
                        .requestMatchers(HttpMethod.GET, "/v1/dinero-devuelto/pedido/*")
                                .hasAnyAuthority(acciones("pedidos/mis-pedidos", "cancelar-pedido", "abonar",
                                        "cambiar-articulo", "quitar-promocion", "devolver-articulos"))
                        // Regresar o dejar a favor el dinero de más (R-E1): quien puede bajar el total de un pedido
                        // (cambiar un artículo, quitar una promoción) o decidir el dinero al cancelarlo. El − y Pasar a
                        // cliente son solo de ADMIN, que ya entra con cualquiera de estas.
                        .requestMatchers(HttpMethod.POST, "/v1/dinero-devuelto/pedido/*/dinero-de-mas")
                                .hasAnyAuthority(acciones("pedidos/mis-pedidos", "cambiar-articulo", "quitar-promocion",
                                        "cancelar-pedido"))
                        // Venta directa de contado (R12): el saldo a favor del cliente sin registro elegido; mismo nivel que /v1/ventas/**.
                        .requestMatchers(HttpMethod.GET, "/v1/dinero-devuelto/cliente-sin-registro/*").hasRole("ADMIN")
                        .requestMatchers("/v1/dinero-devuelto/**").denyAll()

                        // ── Devolver artículos de un pedido ya cobrado (R-G2, dominio devolucion, 2026-12-18) ──
                        // Acción propia de Mis pedidos: mueve stock, la venta y dinero (migración #30).
                        .requestMatchers(HttpMethod.POST, "/v1/devoluciones/pedido/*")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "devolver-articulos"))
                        // Corregir el precio de un pedido ya cobrado (2026-12-22): mueve la venta y el dinero igual que devolver.
                        .requestMatchers(HttpMethod.POST, "/v1/devoluciones/pedido/*/corregir-precio")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "devolver-articulos"))
                        .requestMatchers("/v1/devoluciones/**").denyAll()

                        // ── Abonos (apartado / fiado) ────────────────────────────────────
                        // Anular un pago (2026-12-11): acción propia de Mis pedidos, con motivo obligatorio.
                        // Va antes del comodín. Ver migration_abono_anulado.sql.
                        .requestMatchers(HttpMethod.PUT, "/v1/abonos/pago/*/anular")
                                .hasAnyAuthority(accion("pedidos/mis-pedidos", "anular-abono"))
                        .requestMatchers(HttpMethod.GET, "/v1/abonos/*/anulados")
                                .hasAnyAuthority(java.util.stream.Stream.of(pantalla("abonos"), pantalla("pedidos/mis-pedidos"))
                                        .flatMap(java.util.Arrays::stream).distinct().toArray(String[]::new))
                        .requestMatchers(HttpMethod.GET, "/v1/abonos/**").hasAnyAuthority(pantalla("abonos"))
                        .requestMatchers("/v1/abonos/**").hasAnyAuthority(pantallaEscribir("abonos"))

                        // ── Menu/Submenu (catalogo de pantallas, Fase 1 de PLAN_PERMISOS_PANTALLAS.md
                        //    -- repo compartido). Fase 2: ya hay pantallas dedicadas para esto
                        //    (gestion-menu / gestion-menu/roles), asi que dejan de ser hasRole fijo.
                        .requestMatchers(HttpMethod.GET, "/v1/menu/**").hasAnyAuthority(pantalla("gestion-menu"))
                        .requestMatchers("/v1/menu/**").hasAnyAuthority(pantallaEscribir("gestion-menu"))
                        .requestMatchers(HttpMethod.GET, "/v1/submenu/**").hasAnyAuthority(pantalla("gestion-menu"))
                        .requestMatchers("/v1/submenu/**").hasAnyAuthority(pantallaEscribir("gestion-menu"))
                        // Catalogo de acciones granulares por pantalla (Fase 3 de permisos,
                        // piloto en Modelos) -- solo lectura, mismo gate que Menu/Submenu porque
                        // Gestión de roles ya depende de esa pantalla para pintar el catalogo.
                        .requestMatchers(HttpMethod.GET, "/v1/accion-submenu/**").hasAnyAuthority(pantalla("gestion-menu"))
                        // rol_submenu -- CRUD de roles + asignacion de pantallas por rol.
                        .requestMatchers(HttpMethod.GET, "/v1/roles/**").hasAnyAuthority(pantalla("gestion-menu/roles"))
                        .requestMatchers("/v1/roles/**").hasAnyAuthority(pantallaEscribir("gestion-menu/roles"))

                        // ── Lugares de entrega (catalogo; lectura publica -- mismo criterio que
                        //    los catalogos de flores de abajo: nombre de zona y costo de envio,
                        //    nada sensible. Antes era solo "autenticado", lo que dejaba fuera al
                        //    visitante anonimo del configurador publico de flores (2026-08-14);
                        //    alta/edicion/baja sigue solo ADMIN) ──────────────────────────────
                        .requestMatchers(HttpMethod.GET, "/v1/lugares-entrega/**").permitAll()
                        // calcular-costo (anillos) lo llama el checkout ANTES de que el cliente tenga
                        // sesion necesariamente (visitante anonimo cotizando) -- ver DISENO_ZONAS_POR_ANILLO.md.
                        .requestMatchers(HttpMethod.POST, "/v1/lugares-entrega/*/calcular-costo").permitAll()
                        // "eliminar" es su propia accion puntual (2026-09-05, mismo criterio que
                        // palabras-clave) -- alta/edicion/anillos siguen bajo el Editar general de
                        // la pantalla. Ver migration_accion_lugares_entrega_eliminar.sql.
                        .requestMatchers(HttpMethod.DELETE, "/v1/lugares-entrega/delete")
                                .hasAnyAuthority(accion("lugares-entrega", "eliminar"))
                        .requestMatchers("/v1/lugares-entrega/**").hasAnyAuthority(pantallaEscribir("lugares-entrega"))

                        // ── Promociones (catalogo publico -- mismo criterio que la cinta de
                        //    promociones de abajo: el listado de "hay promos activas" lo pinta la
                        //    tienda para CUALQUIER visitante, incluso sin login. Estaba en
                        //    ".authenticated()" -- el visitante anonimo de /tienda/buscar recibia
                        //    401 en esta llamada de fondo (BuscarComponent.ngOnInit la dispara
                        //    siempre), lo que el interceptor del front interpretaba como "sesion
                        //    muerta" y lo mandaba al login sin haber iniciado sesion nunca
                        //    (encontrado 2026-08-25, al arreglar el redirect raiz que antes
                        //    tapaba este bug enviando a todos al login de todas formas). Gestion
                        //    (crear/editar/borrar) sigue solo ADMIN) ────────────────────────────
                        .requestMatchers(HttpMethod.GET, "/v1/promociones/admin/**").hasAnyAuthority(pantalla("admin/promociones"))
                        .requestMatchers(HttpMethod.GET, "/v1/promociones/activas").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/promociones/**").hasAnyAuthority(pantalla("admin/promociones"))
                        .requestMatchers("/v1/promociones/**").hasAnyAuthority(pantallaEscribir("admin/promociones"))

                        // ── Flores eternas — catalogos (lectura publica: el cliente configura
                        //    y cotiza su ramo sin necesidad de estar logueado, igual que la
                        //    cinta de promociones; alta/edicion/baja solo ADMIN) ────────────
                        .requestMatchers(HttpMethod.GET, "/v1/tipos-flor/**").permitAll()
                        .requestMatchers("/v1/tipos-flor/**").hasAnyAuthority(pantallaEscribir("flores/catalogos"))
                        .requestMatchers(HttpMethod.GET, "/v1/cantidades-flor/**").permitAll()
                        .requestMatchers("/v1/cantidades-flor/**").hasAnyAuthority(pantallaEscribir("flores/catalogos"))
                        .requestMatchers(HttpMethod.GET, "/v1/accesorios-ramo/**").permitAll()
                        .requestMatchers("/v1/accesorios-ramo/**").hasAnyAuthority(pantallaEscribir("flores/catalogos"))
                        .requestMatchers(HttpMethod.GET, "/v1/frases-liston/**").permitAll()
                        .requestMatchers("/v1/frases-liston/**").hasAnyAuthority(pantallaEscribir("flores/catalogos"))
                        // Colores de cada especie -- publico para que el cliente elija color tras la cantidad.
                        .requestMatchers(HttpMethod.GET, "/v1/colores-flor/**").permitAll()
                        .requestMatchers("/v1/colores-flor/**").hasAnyAuthority(pantallaEscribir("flores/catalogos"))
                        .requestMatchers(HttpMethod.GET, "/v1/ramos-armados/admin").hasAnyAuthority(pantalla("flores/ramos-admin"))
                        .requestMatchers(HttpMethod.GET, "/v1/ramos-armados/**").permitAll()
                        .requestMatchers("/v1/ramos-armados/**").hasAnyAuthority(pantallaEscribir("flores/ramos-admin"))
                        // "Ticket de produccion" de un ramo, colgado de un Pedido ya creado -- requiere
                        // sesion igual que el resto de /v1/pedidos/**; validar la frase y la bandeja
                        // de frases pendientes de TODOS los pedidos son solo ADMIN.
                        .requestMatchers(HttpMethod.PUT, "/v1/flores/pedidos/detalle/*/validar-frase").hasAnyAuthority(pantallaEscribir("flores/frases"))
                        .requestMatchers(HttpMethod.GET, "/v1/flores/pedidos/frases-pendientes").hasAnyAuthority(pantalla("flores/frases"))
                        .requestMatchers("/v1/flores/pedidos/**").authenticated()
                        // Motor de calculo (validar cantidad / cotizar precio): publico, solo lectura/calculo.
                        .requestMatchers(HttpMethod.POST, "/v1/flores/validar-cantidad", "/v1/flores/calcular-precio", "/v1/flores/fechas-disponibles").permitAll()
                        // Cualquier otra ruta bajo /v1/flores/ queda cerrada (antes era permitAll para TODOS los metodos y rutas: una ruta nueva nacia publica).
                        .requestMatchers("/v1/flores/**").denyAll()

                        // ── Cinta de promociones (letrero corrido; el GET /activos lo pinta
                        //    la tienda para CUALQUIER visitante, incluso sin login -- si exigiera
                        //    auth el cliente anonimo la veria vacia. Alta/edicion/baja solo ADMIN) ─
                        .requestMatchers(HttpMethod.GET, "/v1/cinta/activos").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/cinta/**").hasAnyAuthority(pantalla("admin/cinta"))
                        .requestMatchers("/v1/cinta/**").hasAnyAuthority(pantallaEscribir("admin/cinta"))

                        // ── Favoritos (100% del cliente autenticado, sin vista admin) ───────
                        .requestMatchers("/v1/favoritos/**").authenticated()

                        // ── Reseñas (lectura publica; crear/editar/borrar autenticado -- el
                        //    service decide si es dueno o ADMIN el que puede borrar) ─────────
                        .requestMatchers(HttpMethod.GET, "/v1/resenas/mis-resenas").authenticated()
                        .requestMatchers(HttpMethod.GET, "/v1/resenas/**").permitAll()
                        .requestMatchers(HttpMethod.PUT, "/v1/resenas/*/responder").hasRole("ADMIN")
                        .requestMatchers("/v1/resenas/**").authenticated()

                        // ── Carritos guardados (2026-12-22): el admin guarda un carrito sin cliente y aparta su stock. Solo ROLE_ADMIN ──
                        .requestMatchers("/v1/carritos-guardados", "/v1/carritos-guardados/**").hasRole("ADMIN")

                        // ── Ventas (reclamo de compra es del cliente autenticado; el resto ADMIN) ──
                        .requestMatchers(HttpMethod.POST, "/v1/ventas/reclamar").authenticated()
                        .requestMatchers("/v1/ventas/**").hasRole("ADMIN")

                        // ── MercadoPago (resto) ────────────────────────────────────────────
                        .requestMatchers("/v1/mp/**").hasRole("ADMIN")

                        // ── Pagos catálogo ────────────────────────────────────────────────
                        .requestMatchers("/v1/pagos/**").hasRole("ADMIN")

                        // ── Gastos ────────────────────────────────────────────────────────
                        .requestMatchers(HttpMethod.GET, "/v1/gastos/**").hasAnyAuthority(pantalla("gastos/buscar"))
                        .requestMatchers("/v1/gastos/**").hasAnyAuthority(pantallaEscribir("gastos/buscar"))

                        // ── Reportes de ventas ───────────────────────────────────────────
                        // Revisión de ventas (alertas de cosas raras en pedidos, ventas, abonos y stock): solo administrador.
                        .requestMatchers(HttpMethod.GET, "/v1/reportes/revision-ventas", "/v1/reportes/corte-caja").hasRole("ADMIN")
                        // Reporte por categoría / por productos elegidos (2026-11-10): trae costo y ganancia; HECHO EN DURO solo para administrador (pendiente: acción del menú).
                        .requestMatchers("/v1/reportes/ventas/por-categoria/**").hasRole("ADMIN")
                        // Grupos de precio por cantidad: desde QA 2026-12-15 cuelga de la pantalla 'productos/grupos-precio' (antes era
                        // solo ROLE_ADMIN fijo). Verla pide la pantalla; crear, cambiar, apagar y eliminar piden además ✏️ Editar en
                        // Gestión de roles. ROLE_ADMIN sigue pasando siempre.
                        .requestMatchers(HttpMethod.GET, "/v1/grupos-precio-cantidad/**").hasAnyAuthority(pantalla("productos/grupos-precio"))
                        .requestMatchers("/v1/grupos-precio-cantidad/**").hasAnyAuthority(pantallaEscribir("productos/grupos-precio"))
                        // Campañas: desde QA 2026-12-15 la CONFIGURACIÓN cuelga de la pantalla 'productos/campanas' (antes solo ROLE_ADMIN fijo).
                        // Siguen solo para administrador: la vigente y las personas con código (Venta directa, Detalle del pedido, calculadora),
                        // el reporte (trae datos de contacto de las personas) y reenviar el código de un pedido. Van primero para que no los tape
                        // la regla general. Ver la lista pide la pantalla; crear, cambiar, activar, apagar, duplicar y eliminar piden ✏️ Editar.
                        .requestMatchers("/v1/campanas/activa", "/v1/campanas/personas/**", "/v1/campanas/pedidos/**", "/v1/campanas/*/reporte").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/v1/campanas", "/v1/campanas/**").hasAnyAuthority(pantalla("productos/campanas"))
                        .requestMatchers("/v1/campanas", "/v1/campanas/**").hasAnyAuthority(pantallaEscribir("productos/campanas"))
                        .requestMatchers("/v1/fletes/**").hasRole("ADMIN")
                        // Cálculos de precio de un producto (2026-11-09): guardar y consultar lo que se calculó; solo administrador.
                        .requestMatchers("/v1/calculos-precio/**").hasRole("ADMIN")
                        // Calcula a qué productos les toca su precio de grupo; con sesión (carrito del cliente y Venta directa del admin).
                        .requestMatchers(HttpMethod.POST, "/v1/precio-cantidad/calcular").authenticated()
                        .requestMatchers(HttpMethod.GET, "/v1/reportes/**").hasAnyAuthority(pantalla("reportes"))
                        .requestMatchers("/v1/reportes/**").hasAnyAuthority(pantallaEscribir("reportes"))

                        // ── Dashboard ─────────────────────────────────────────────────────
                        .requestMatchers(HttpMethod.GET, "/v1/dashboard/**").hasAnyAuthority(pantalla("dashboard"))
                        .requestMatchers("/v1/dashboard/**").hasAnyAuthority(pantallaEscribir("dashboard"))

                        // ── Redes sociales (publicar variantes en Facebook) ───────────────
                        .requestMatchers(HttpMethod.GET, "/v1/redes-sociales/**").hasAnyAuthority(pantalla("admin/facebook", "admin/hashtags"))
                        .requestMatchers("/v1/redes-sociales/**").hasAnyAuthority(pantallaEscribir("admin/facebook", "admin/hashtags"))

                        // ── Rifas y concursantes ──────────────────────────────────────────
                        // La ruleta de la rifa PLATAFORMAS tiene pagina publica (la comparte el
                        // negocio para que los clientes vean el sorteo). Solo eso es abierto, y va
                        // recortado desde el service: sin URLs de evidencia ni datos de contacto.
                        // Girar/reiniciar por ahi solo funciona mientras la rifa sea de prueba
                        // (lo valida BoletoRifaServiceImpl) -- la rifa real la mueve el admin.
                        .requestMatchers("/v1/boletoRifa/publico/**").permitAll()

                        // Boletos agrupados por perfil (formato nuevo). Van ANTES del bloque de
                        // abajo porque son acciones puntuales configurables por rol, no el
                        // permiso general de la pantalla: cargar y quitar boletos mueve las
                        // probabilidades del sorteo. Ver migration_accion_rifa_boletos_agrupados.sql
                        .requestMatchers(HttpMethod.GET,    "/v1/rifas/*/boletos-agrupados")
                                .hasAnyAuthority(pantalla("rifas/boletos"))
                        .requestMatchers(HttpMethod.POST,   "/v1/rifas/*/boletos-agrupados")
                                .hasAnyAuthority(accion("rifas/boletos", "cargar-boletos-agrupado"))
                        .requestMatchers(HttpMethod.POST,   "/v1/rifas/*/boletos-agrupados/participaciones")
                                .hasAnyAuthority(accion("rifas/boletos", "agregar-participacion"))
                        // Editar un boleto usa el mismo permiso que agregarlo: no cambia cuantos
                        // boletos hay, y asi no hace falta una migracion nueva.
                        .requestMatchers(HttpMethod.PUT,    "/v1/rifas/*/boletos-agrupados/participaciones/*")
                                .hasAnyAuthority(accion("rifas/boletos", "agregar-participacion"))
                        .requestMatchers(HttpMethod.DELETE, "/v1/rifas/*/boletos-agrupados/participaciones/*")
                                .hasAnyAuthority(accion("rifas/boletos", "quitar-participacion"))
                        .requestMatchers(HttpMethod.GET,
                                "/v1/rifa/**", "/v1/ganadorRifa/**", "/v1/boletoRifa/**",
                                "/v1/configurarRifa/**", "/v1/configurarRifaVariante/**", "/v1/concursante/**",
                                "/v2/configurarRifaArticulo/**"
                        ).hasAnyAuthority(pantalla("rifas/agregar", "rifas/mes", "rifas/buscar", "rifas/boletos"))
                        .requestMatchers(
                                "/v1/rifa/**", "/v1/ganadorRifa/**", "/v1/boletoRifa/**",
                                "/v1/configurarRifa/**", "/v1/configurarRifaVariante/**", "/v1/concursante/**",
                                "/v2/configurarRifaArticulo/**"
                        ).hasAnyAuthority(pantallaEscribir("rifas/agregar", "rifas/mes", "rifas/buscar", "rifas/boletos"))

                        // ── Carga de documentos (Excel) ───────────────────────────────────
                        .requestMatchers(HttpMethod.GET, "/v1/documentos/**").hasAnyAuthority(pantalla("tienda/cargar-excel"))
                        .requestMatchers("/v1/documentos/**").hasAnyAuthority(pantallaEscribir("tienda/cargar-excel"))

                        // ── Admin (gestión interna del servidor) ──────────────────────────
                        // Reconciliacion de imagenes ya tiene su propia pantalla en el catalogo
                        // (admin/reconciliacion-imagenes) -- antes vivia bajo admin/cache, asi que
                        // dar solo ese permiso especifico no alcanzaba para usarla.
                        .requestMatchers(HttpMethod.GET, "/v1/admin/reconciliacion/**")
                                .hasAnyAuthority(pantalla("admin/reconciliacion-imagenes"))
                        .requestMatchers("/v1/admin/reconciliacion/**")
                                .hasAnyAuthority(pantallaEscribir("admin/reconciliacion-imagenes"))
                        // Generador de datos de prueba (dominio datosprueba): llena la base de QA con
                        // miles de modelos y pedidos. Solo ADMIN, no basta con la pantalla de cache
                        // (R2). Ademas el servicio se niega fuera de inventario_key_qa (R1).
                        .requestMatchers("/v1/admin/datos-prueba/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/v1/admin/**").hasAnyAuthority(pantalla("admin/cache"))
                        .requestMatchers("/v1/admin/**").hasAnyAuthority(pantallaEscribir("admin/cache"))

                        // ── Actuator ──────────────────────────────────────────────────────
                        // qa/docker exponen 'caches' ademas de 'health'. Sin esta regla caian en
                        // el anyRequest().authenticated() del final, asi que CUALQUIER usuario con
                        // sesion (un cliente de la tienda) podia listar y vaciar los caches del
                        // micro (DELETE /actuator/caches) y degradar la tienda a voluntad.
                        // health queda abierto porque lo consulta el probe de k8s.
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")

                        // ── WebSocket (handshake HTTP público) ────────────────────────────
                        .requestMatchers("/ws/**").permitAll()

                        // ── Chat en vivo (panel admin requiere ADMIN; conexión pública) ───
                        .requestMatchers(HttpMethod.GET, "/v1/chat/admin/**").hasAnyAuthority(pantalla("admin/chat"))
                        .requestMatchers("/v1/chat/admin/**").hasAnyAuthority(pantallaEscribir("admin/chat"))
                        // El historial por usuarioId/clienteId es SOLO para el chat de un usuario
                        // ya autenticado (ver ChatLiveService.conectar() en el front -- nunca lo
                        // llama si no hay usuarioId). Estaba cayendo en el permitAll de abajo sin
                        // ni siquiera pedir sesion, y el controller tampoco validaba dueno --
                        // cualquiera en internet, sin login, podia leer el chat privado de
                        // CUALQUIER cliente solo cambiando el numero en la URL (encontrado
                        // 2026-08-27, junto con la misma IDOR de Pedidos/Flores). El historial
                        // por sesionId (chat anonimo) SI sigue publico a proposito: sesionId es
                        // un UUID random generado por el cliente, imposible de adivinar -- ver
                        // ChatAdminController.historialUsuario().
                        .requestMatchers("/v1/chat/historial/usuario/**", "/v1/chat/historial/cliente/**").authenticated()
                        .requestMatchers("/v1/chat/**").permitAll()

                        .anyRequest().authenticated()
                )
                .sessionManagement(sess -> sess.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new ApiKeyFilter(validarApiKey, identidadDeApiKey), JwtAuthenticationFilter.class)
                .addFilterBefore(new com.ventas.key.hexagonal.whatsapp.infraestructura.simulador.SimuladorClaveFilter(
                        simuladorHabilitado, simuladorClave), JwtAuthenticationFilter.class)
                .build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    // El bean PasswordEncoder se movio a PasswordEncoderConfig -- rompe una dependencia
    // circular con JwtAuthenticationFilter/UsuarioServiceImpl (ver esa clase para el detalle).

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(origenesPermitidos));
        log.info("CORS habilitado para {} origenes", origenesPermitidos.length);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}