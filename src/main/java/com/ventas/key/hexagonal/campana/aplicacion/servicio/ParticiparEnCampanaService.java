package com.ventas.key.hexagonal.campana.aplicacion.servicio;

import com.ventas.key.hexagonal.campana.dominio.modelo.Campana;
import com.ventas.key.hexagonal.campana.dominio.modelo.ClienteDeCodigo;
import com.ventas.key.hexagonal.campana.dominio.modelo.ContactoCliente;
import com.ventas.key.hexagonal.campana.dominio.modelo.DecisionDeCampana;
import com.ventas.key.hexagonal.campana.dominio.modelo.FormaDeCobro;
import com.ventas.key.hexagonal.campana.dominio.modelo.PersonaCampana;
import com.ventas.key.hexagonal.campana.dominio.modelo.RegistroDeCompra;
import com.ventas.key.hexagonal.campana.dominio.modelo.PrecioDeCampana;
import com.ventas.key.hexagonal.campana.dominio.modelo.ReglasCampana;
import com.ventas.key.hexagonal.campana.dominio.modelo.SolicitudDeCampana;
import com.ventas.key.hexagonal.campana.dominio.modelo.VerificacionDeCodigo;
import com.ventas.key.hexagonal.campana.dominio.puerto.entrada.ConsultarCampanaActivaCasoUso;
import com.ventas.key.hexagonal.campana.dominio.puerto.entrada.ParticiparEnCampanaCasoUso;
import com.ventas.key.hexagonal.campana.dominio.puerto.salida.AvisarCodigoCampanaPort;
import com.ventas.key.hexagonal.campana.dominio.puerto.salida.PersonasCampanaPort;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * [Clean: Use Case] La campaña vigente frente a una venta: decide los precios de campaña, registra a la persona al cerrar la venta y verifica
 * códigos. Java puro. Reglas vigentes (2026-11-10):
 * <ul>
 *   <li>El cliente se reconoce por su código (solo si es de ESE cliente: correo, teléfono o cliente) o, sin código, por su correo, su teléfono o
 *       su cliente (registrado o sin registro). Sin datos del cliente no hay descuento, salvo la casilla «Cliente recurrente» marcada a mano.</li>
 *   <li>Para la meta suma TODO lo pagado entre la fecha de inicio y la de fin de la campaña (Contado y abonos de Apartado / Ir pagando, juguetes
 *       incluidos) MÁS los artículos de la compra en curso que no son juguetes de la campaña (solo si es Contado); los juguetes no cuentan para
 *       calificarse a sí mismos.</li>
 *   <li>Ir pagando nunca lleva precio de campaña.</li>
 *   <li>A quien compra con sus datos y acepta el aviso de privacidad se le crea su código.</li>
 * </ul>
 */
public class ParticiparEnCampanaService implements ParticiparEnCampanaCasoUso {

    private final ConsultarCampanaActivaCasoUso activa;
    private final PersonasCampanaPort personas;
    private final AvisarCodigoCampanaPort aviso;
    private final LimiteDeIntentos limite;
    private final Supplier<String> nuevoCodigo;

    public ParticiparEnCampanaService(ConsultarCampanaActivaCasoUso activa, PersonasCampanaPort personas, AvisarCodigoCampanaPort aviso,
                                      LimiteDeIntentos limite, Supplier<String> nuevoCodigo) {
        this.activa = activa;
        this.personas = personas;
        this.aviso = aviso;
        this.limite = limite;
        this.nuevoCodigo = nuevoCodigo;
    }

    @Override
    public DecisionDeCampana decidir(SolicitudDeCampana s) {
        if (!personas.disponible()) {
            return DecisionDeCampana.NINGUNA;
        }
        Optional<Campana> vigente = activa.vigente();
        if (vigente.isEmpty()) {
            return DecisionDeCampana.NINGUNA;
        }
        Campana campana = vigente.get();

        // El código vale solo si es de este cliente; uno ajeno o inexistente se ignora (se cobra normal).
        PersonaCampana persona = null;
        if (s.codigo() != null && !s.codigo().isBlank()) {
            persona = personas.porUuid(s.codigo().trim().toLowerCase()).filter(p -> p.coincideCon(s.contacto())).orElse(null);
        }

        // "Sin juguetes": solo sirve para lo que se anota en la liga del pedido. Para la meta TODO suma (juguetes incluidos).
        BigDecimal sinJuguetes = BigDecimal.ZERO;
        BigDecimal totalTicket = BigDecimal.ZERO;
        for (SolicitudDeCampana.Linea l : s.lineas()) {
            BigDecimal importe = l.precioBase().multiply(BigDecimal.valueOf(l.cantidad()));
            totalTicket = totalTicket.add(importe);
            if (campana.precioDe(l.productoId()).isEmpty()) {
                sinJuguetes = sinJuguetes.add(importe);
            }
        }
        // Lo que lleva de la campaña = lo YA PAGADO entre su fecha de inicio y de fin, MÁS (regla del dueño 2026-11-10) los artículos de esta venta que
        // NO son juguetes de la campaña, solo si la venta es Contado (se paga ahora). Los juguetes no cuentan para calificarse a sí mismos.
        // Esto reemplaza la regla del 2026-11-08 («la compra en curso no cuenta»).
        // Sin código (o con uno ajeno) el cliente se reconoce igual por su correo, su teléfono o su cliente (registrado o sin registro): regla del
        // dueño 2026-11-10, «el cliente reconocido sin QR también califica». Solo sirve para el precio; ligar la compra sigue la regla de abajo.
        ContactoCliente contacto = s.contacto();
        PersonaCampana reconocida = persona;
        if (reconocida == null && contacto != null) {
            if (contacto.tieneDatos()) {
                reconocida = personas.porContacto(contacto.correo(), contacto.telefono()).orElse(null);
            }
            if (reconocida == null) {
                reconocida = personas.porCliente(contacto.clienteId(), contacto.clienteSinRegistroId()).orElse(null);
            }
        }
        boolean hayCliente = contacto != null && (contacto.clienteId() != null || contacto.clienteSinRegistroId() != null);
        BigDecimal acumulado;
        if (reconocida != null) {
            acumulado = personas.acumulado(campana, reconocida);
        } else if (hayCliente) {
            // Cliente conocido que todavía no tiene código: lo pagado por ese cliente entre las fechas de la campaña.
            acumulado = personas.acumuladoDeCliente(campana, contacto.clienteId(), contacto.clienteSinRegistroId());
        } else {
            acumulado = BigDecimal.ZERO;
        }
        // Sin datos del cliente (ni código, ni correo, ni teléfono, ni cliente) solo vale la casilla manual.
        boolean recurrente = reconocida != null || hayCliente
                ? ReglasCampana.califica(acumulado, s.cobro() != FormaDeCobro.IR_PAGANDO ? sinJuguetes : BigDecimal.ZERO, campana.metaMonto(), s.recurrenteManual())
                : s.recurrenteManual();

        Map<Integer, BigDecimal> precios = new HashMap<>();
        for (SolicitudDeCampana.Linea l : s.lineas()) {
            Optional<PrecioDeCampana> pc = campana.precioDe(l.productoId());
            if (pc.isPresent()) {
                BigDecimal precio = ReglasCampana.precioParaLinea(s.cobro(), recurrente, l.precioBase(), pc.get().precio());
                if (precio.compareTo(l.precioBase()) < 0) {
                    precios.put(l.productoId(), precio);
                }
            }
        }

        // Quien compra con sus datos y acepta el aviso de privacidad tiene (o recibe) su código, para acumular hacia la meta.
        // Con la casilla «Cliente recurrente» marcada a mano NO se crea persona ni QR (a quien ya se conoce no hace falta); si ya existía
        // una persona con esos datos, solo se liga la compra a ella.
        PersonaCampana candidata = null;
        if (persona == null && s.aceptaPrivacidad() && s.contacto() != null && s.contacto().tieneDatos()) {
            Optional<PersonaCampana> existente = personas.porContacto(s.contacto().correo(), s.contacto().telefono());
            if (existente.isPresent()) {
                persona = existente.get();
            } else if (!s.recurrenteManual()) {
                candidata = new PersonaCampana(null, nuevoCodigo.get(), s.contacto().nombre(), s.contacto().correo(),
                        s.contacto().telefono(), true, s.contacto().clienteId(), s.contacto().clienteSinRegistroId());
            }
        }
        return new DecisionDeCampana(campana.id(), campana.nombre(), precios, persona, candidata, sinJuguetes, recurrente,
                s.contacto() == null ? null : s.contacto().clienteId(), s.contacto() == null ? null : s.contacto().clienteSinRegistroId(),
                s.contacto() == null ? null : s.contacto().correo());
    }

    @Override
    public Optional<RegistroDeCompra> registrarCompra(DecisionDeCampana d, int pedidoId, FormaDeCobro cobro, boolean mandarCorreo) {
        if (d == null || !d.hayCampana()) {
            return Optional.empty();
        }
        PersonaCampana persona = d.persona();
        boolean nueva = false;
        if (persona == null && d.candidata() != null) {
            persona = personas.guardar(d.candidata());
            nueva = true;
        }
        if (persona == null) {
            return Optional.empty();
        }
        if (!nueva) {
            // Una persona anterior al ligado con el cliente: se le anota el cliente de esta compra (si todavía no lo tenía).
            personas.completarCliente(persona.id(), d.clienteId(), d.clienteSinRegistroId());
        }
        BigDecimal monto = cobro == FormaDeCobro.CONTADO ? d.ticketSinJuguetes() : BigDecimal.ZERO;
        personas.ligarPedido(d.campanaId(), persona.id(), pedidoId, monto);
        // El código sale en el correo de CADA compra (no solo la primera): así la persona siempre lo tiene a la mano. Va al correo de la venta,
        // y si no trae, al de la persona; sin ninguno no se manda nada (el código existe igual y el administrador lo ve).
        // Con mandarCorreo=false quien llama lo incluye en otro correo (un solo correo por compra).
        String destino = d.correoDeLaVenta() != null && !d.correoDeLaVenta().isBlank() ? d.correoDeLaVenta().trim() : persona.correo();
        if (mandarCorreo && destino != null && !destino.isBlank()) {
            try {
                aviso.enviar(persona, d.nombreCampana(), destino, nueva);
            } catch (RuntimeException e) {
                // El correo nunca hace caer la venta; el código existe igual y el administrador lo ve.
            }
        }
        return Optional.of(new RegistroDeCompra(persona, nueva, d.nombreCampana()));
    }

    @Override
    public VerificacionDeCodigo verificar(String quien, String codigo, ContactoCliente contacto) {
        limite.registrar(quien);
        Optional<Campana> vigente = personas.disponible() ? activa.vigente() : Optional.empty();
        BigDecimal meta = vigente.map(Campana::metaMonto).orElse(BigDecimal.ZERO);
        if (codigo == null || codigo.isBlank()) {
            return new VerificacionDeCodigo(VerificacionDeCodigo.Estado.NO_EXISTE, "", BigDecimal.ZERO, meta);
        }
        Optional<PersonaCampana> p = personas.disponible() ? personas.porUuid(codigo.trim().toLowerCase()) : Optional.empty();
        if (p.isEmpty()) {
            return new VerificacionDeCodigo(VerificacionDeCodigo.Estado.NO_EXISTE, "", BigDecimal.ZERO, meta);
        }
        if (!p.get().coincideCon(contacto)) {
            return new VerificacionDeCodigo(VerificacionDeCodigo.Estado.NO_COINCIDE, "", BigDecimal.ZERO, meta);
        }
        BigDecimal acumulado = vigente.isPresent() ? personas.acumulado(vigente.get(), p.get()) : BigDecimal.ZERO;
        return new VerificacionDeCodigo(VerificacionDeCodigo.Estado.OK, p.get().nombre(), acumulado, meta);
    }

    @Override
    public VerificacionDeCodigo acumuladoDelCliente(String quien, ContactoCliente contacto) {
        // Elegir a un cliente no es adivinar un código: no gasta los intentos de verificar ni de escanear.
        Optional<Campana> vigente = personas.disponible() ? activa.vigente() : Optional.empty();
        BigDecimal meta = vigente.map(Campana::metaMonto).orElse(BigDecimal.ZERO);
        if (vigente.isEmpty() || contacto == null) {
            return new VerificacionDeCodigo(VerificacionDeCodigo.Estado.NO_EXISTE, "", BigDecimal.ZERO, meta);
        }
        if (personas.clienteEsDelUsuario(contacto.clienteId(), quien)) {
            // Es la cuenta de quien vende: al cobrar tampoco cuenta como cliente, así que aquí no se muestra avance ni precio de campaña.
            return new VerificacionDeCodigo(VerificacionDeCodigo.Estado.NO_EXISTE, "", BigDecimal.ZERO, meta);
        }
        Campana campana = vigente.get();
        PersonaCampana reconocida = null;
        if (contacto.tieneDatos()) {
            reconocida = personas.porContacto(contacto.correo(), contacto.telefono()).orElse(null);
        }
        if (reconocida == null) {
            reconocida = personas.porCliente(contacto.clienteId(), contacto.clienteSinRegistroId()).orElse(null);
        }
        if (reconocida != null) {
            return new VerificacionDeCodigo(VerificacionDeCodigo.Estado.OK, reconocida.nombre(), personas.acumulado(campana, reconocida), meta);
        }
        if (contacto.clienteId() != null || contacto.clienteSinRegistroId() != null) {
            BigDecimal a = personas.acumuladoDeCliente(campana, contacto.clienteId(), contacto.clienteSinRegistroId());
            return new VerificacionDeCodigo(VerificacionDeCodigo.Estado.OK, contacto.nombre(), a, meta);
        }
        return new VerificacionDeCodigo(VerificacionDeCodigo.Estado.NO_EXISTE, "", BigDecimal.ZERO, meta);
    }

    @Override
    public ClienteDeCodigo buscarPorCodigo(String quien, String codigo) {
        limite.registrar(quien);
        if (codigo == null || codigo.isBlank() || !personas.disponible()) {
            return ClienteDeCodigo.invalido();
        }
        Optional<PersonaCampana> p = personas.porUuid(codigo.trim().toLowerCase());
        if (p.isEmpty()) {
            return ClienteDeCodigo.invalido();
        }
        Optional<Campana> vigente = activa.vigente();
        BigDecimal acumulado = vigente.isPresent() ? personas.acumulado(vigente.get(), p.get()) : BigDecimal.ZERO;
        BigDecimal meta = vigente.map(Campana::metaMonto).orElse(BigDecimal.ZERO);
        return new ClienteDeCodigo(true, p.get(), acumulado, meta);
    }

    @Override
    public void eliminarPersona(int personaId) {
        personas.eliminar(personaId);
    }

    @Override
    public boolean pedidoTieneCodigo(int pedidoId) {
        return personas.disponible() && personas.dePedido(pedidoId).isPresent();
    }

    @Override
    public ResultadoReenvio reenviarCodigo(int pedidoId) {
        Optional<PersonaCampana> persona = personas.disponible() ? personas.dePedido(pedidoId) : Optional.empty();
        if (persona.isEmpty()) {
            return ResultadoReenvio.SIN_CODIGO;
        }
        if (persona.get().correo() == null) {
            return ResultadoReenvio.SIN_CORREO;
        }
        aviso.enviar(persona.get(), activa.vigente().map(Campana::nombre).orElse(null), persona.get().correo(), false);
        return ResultadoReenvio.ENVIADO;
    }

    @Override
    public void ligarClienteSinRegistroALaPersonaDelPedido(int pedidoId, int clienteSinRegistroId) {
        if (!personas.disponible()) {
            return;
        }
        personas.dePedido(pedidoId).ifPresent(p -> personas.completarCliente(p.id(), null, clienteSinRegistroId));
    }

    @Override
    public ResultadoEnvio enviarCodigoDePedido(int pedidoId, String correo, String nombre, String telefono) {
        Optional<Campana> vigente = personas.disponible() ? activa.vigente() : Optional.empty();
        if (vigente.isEmpty()) {
            return ResultadoEnvio.SIN_CAMPANA;
        }
        String escrito = correo == null || correo.isBlank() ? null : correo.trim().toLowerCase();
        if (escrito != null && !ContactoCliente.correoValido(escrito)) {
            return ResultadoEnvio.CORREO_INVALIDO;
        }
        Campana campana = vigente.get();
        Optional<PersonaCampana> deLaCompra = personas.dePedido(pedidoId);
        PersonaCampana persona;
        boolean primeraVez = false;
        if (deLaCompra.isPresent()) {
            persona = deLaCompra.get();
            if (persona.correo() == null && escrito != null) {
                persona = personas.guardar(persona.conCorreo(escrito));
            }
        } else {
            if (escrito == null) {
                return ResultadoEnvio.FALTA_CORREO;
            }
            String telefono10 = ContactoCliente.ultimos10(telefono);
            // Si el correo ya es de una persona con codigo, se usa la misma (nunca dos codigos a una persona). Solo por correo: si coincidiera
            // unicamente el telefono con alguien que tiene OTRO correo, no se le manda su codigo a un correo ajeno.
            Optional<PersonaCampana> existente = personas.porContacto(escrito, "");
            if (existente.isEmpty() && !telefono10.isEmpty()) {
                Optional<PersonaCampana> delTelefono = personas.porContacto(null, telefono10);
                if (delTelefono.isPresent()) {
                    if (delTelefono.get().correo() != null && !delTelefono.get().correo().equalsIgnoreCase(escrito)) {
                        return ResultadoEnvio.TELEFONO_DE_OTRA_PERSONA;
                    }
                    existente = delTelefono;
                    if (existente.get().correo() == null) {
                        existente = Optional.of(personas.guardar(existente.get().conCorreo(escrito)));
                    }
                }
            }
            boolean creada = false;
            if (existente.isPresent()) {
                persona = existente.get();
            } else {
                String nombreLimpio = nombre == null ? "" : nombre.trim();
                if (nombreLimpio.isEmpty()) {
                    return ResultadoEnvio.FALTA_NOMBRE;
                }
                if (nombreLimpio.length() > 150) {
                    nombreLimpio = nombreLimpio.substring(0, 150);
                }
                persona = personas.guardar(new PersonaCampana(null, nuevoCodigo.get(), nombreLimpio, escrito, telefono10, true, null, null));
                primeraVez = true;
                creada = true;
            }
            try {
                personas.ligarPedido(campana.id(), persona.id(), pedidoId, BigDecimal.ZERO);
            } catch (RuntimeException e) {
                // El pedido no existe (o no se pudo ligar): no se deja una persona nueva sin compra.
                if (creada) {
                    personas.eliminar(persona.id());
                }
                return ResultadoEnvio.PEDIDO_NO_ENCONTRADO;
            }
        }
        // Con su cliente, también cuentan para la meta los otros pedidos que ya pagó.
        personas.completarClienteDelPedido(persona.id(), pedidoId);
        String destino = escrito != null ? escrito : persona.correo();
        if (destino == null || destino.isBlank()) {
            return ResultadoEnvio.FALTA_CORREO;
        }
        return aviso.enviarAhora(persona, campana.nombre(), destino, primeraVez) ? ResultadoEnvio.ENVIADO : ResultadoEnvio.NO_SE_PUDO_ENVIAR;
    }
}
