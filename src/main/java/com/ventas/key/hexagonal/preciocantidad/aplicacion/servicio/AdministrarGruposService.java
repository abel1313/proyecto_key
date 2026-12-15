package com.ventas.key.hexagonal.preciocantidad.aplicacion.servicio;

import com.ventas.key.hexagonal.preciocantidad.dominio.excepcion.GrupoDePrecioInvalidoException;
import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.GrupoPrecioCantidad;
import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.MiembroDeGrupo;
import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.ProductoDelCatalogo;
import com.ventas.key.hexagonal.preciocantidad.dominio.puerto.entrada.AdministrarGruposCasoUso;
import com.ventas.key.hexagonal.preciocantidad.dominio.puerto.salida.GruposDePrecioPort;

import java.util.List;
import java.util.Optional;

/** [Clean: Use Case] Crear, cambiar, apagar y borrar grupos. Cuida G2: un producto está en un solo grupo. Java puro. */
public class AdministrarGruposService implements AdministrarGruposCasoUso {

    private final GruposDePrecioPort grupos;

    public AdministrarGruposService(GruposDePrecioPort grupos) {
        this.grupos = grupos;
    }

    @Override
    public List<GrupoPrecioCantidad> listar() {
        return grupos.listar();
    }

    @Override
    public GrupoPrecioCantidad obtener(int id) {
        return grupos.buscar(id).orElseThrow(() -> new GrupoDePrecioInvalidoException("El grupo ya no existe."));
    }

    @Override
    public GrupoPrecioCantidad crear(GrupoPrecioCantidad grupo) {
        grupo.exigirNombreValido();
        exigirProductosLibres(grupo, null);
        exigirProductosDelCatalogoConPromocionValida(grupo);
        return grupos.guardar(conId(grupo, null));
    }

    @Override
    public GrupoPrecioCantidad actualizar(int id, GrupoPrecioCantidad grupo) {
        obtener(id);
        grupo.exigirNombreValido();
        exigirProductosLibres(grupo, id);
        exigirProductosDelCatalogoConPromocionValida(grupo);
        return grupos.guardar(conId(grupo, id));
    }

    @Override
    public void eliminar(int id) {
        obtener(id);
        grupos.eliminar(id);
    }

    @Override
    public void cambiarActivo(int id, boolean activo) {
        obtener(id);
        grupos.cambiarActivo(id, activo);
    }

    @Override
    public Optional<GrupoPrecioCantidad> grupoDelProducto(int productoId) {
        return grupos.grupoDelProducto(productoId);
    }

    private void exigirProductosLibres(GrupoPrecioCantidad grupo, Integer idPropio) {
        if (grupo.miembros().isEmpty()) {
            throw new GrupoDePrecioInvalidoException("El grupo necesita al menos un producto.");
        }
        for (MiembroDeGrupo m : grupo.miembros()) {
            grupos.grupoDelProducto(m.productoId())
                    .filter(otro -> idPropio == null || !idPropio.equals(otro.id()))
                    .ifPresent(otro -> {
                        throw new GrupoDePrecioInvalidoException("«" + (m.nombre() == null ? "El producto " + m.productoId() : m.nombre())
                                + "» ya está en el grupo «" + otro.nombre() + "». Un producto solo puede estar en un grupo.");
                    });
        }
    }

    /**
     * Cada producto tiene que existir en el catálogo (si no, la base lo rechazaba con un mensaje que hablaba de "otro grupo"), y su
     * promoción no puede ser más cara que su precio normal: el cliente nunca la vería y el grupo parecería que rebaja.
     */
    private void exigirProductosDelCatalogoConPromocionValida(GrupoPrecioCantidad grupo) {
        for (MiembroDeGrupo miembroQueLlega : grupo.miembros()) {
            MiembroDeGrupo miembroConPrecioNormal = grupos.productoDelCatalogo(miembroQueLlega.productoId())
                    .map(catalogo -> conDatosDelCatalogo(miembroQueLlega, catalogo))
                    .orElseThrow(() -> new GrupoDePrecioInvalidoException("El producto " + miembroQueLlega.productoId()
                            + " no existe en el catálogo. Quítalo del grupo y vuelve a agregarlo desde la lista."));
            if (miembroConPrecioNormal.promocionMayorQueSuPrecioNormal()) {
                throw new GrupoDePrecioInvalidoException("El precio de promoción de «" + nombreParaMensaje(miembroConPrecioNormal)
                        + "» ($" + miembroConPrecioNormal.precioPromocion() + ") no puede ser mayor que su precio normal ($"
                        + miembroConPrecioNormal.precioNormal() + ").");
            }
        }
    }

    private static MiembroDeGrupo conDatosDelCatalogo(MiembroDeGrupo miembro, ProductoDelCatalogo catalogo) {
        String nombre = miembro.nombre() != null ? miembro.nombre() : catalogo.nombre();
        return new MiembroDeGrupo(miembro.productoId(), nombre, miembro.precioPromocion(), catalogo.precioNormal());
    }

    private static String nombreParaMensaje(MiembroDeGrupo miembro) {
        return miembro.nombre() == null ? "el producto " + miembro.productoId() : miembro.nombre();
    }

    private static GrupoPrecioCantidad conId(GrupoPrecioCantidad g, Integer id) {
        return new GrupoPrecioCantidad(id, g.nombre(), g.minimoPiezas(), g.fechaInicio(), g.fechaFin(), g.activo(), g.miembros());
    }
}
