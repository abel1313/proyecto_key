package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.ClienteSinRegistro;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface IClienteSinRegistroRepository extends BaseRepository<ClienteSinRegistro,Integer>{

    /** El registro más reciente de ese teléfono (10 dígitos): el bot de WhatsApp lo usa para reutilizar los datos que ya dio. */
    Optional<ClienteSinRegistro> findFirstByNumeroTelefonicoOrderByIdDesc(String numeroTelefonico);

    /**
     * Venta directa: clientes sin registro que ya tienen algún pedido, cuyo nombre completo o teléfono contiene el texto, del que
     * compró más reciente al más viejo. {@code patron} ya trae los % y los comodines escapados.
     */
    @Query(value = """
        SELECT c.* FROM clientes_sin_registro c
        JOIN (SELECT cliente_sin_registro_id, MAX(id) AS ultimo_pedido FROM pedidos
              WHERE cliente_sin_registro_id IS NOT NULL GROUP BY cliente_sin_registro_id) compras
          ON compras.cliente_sin_registro_id = c.id
        WHERE CONCAT_WS(' ', c.nombre_persona, c.segundo_nombre, c.apeido_paterno, c.apeido_materno) LIKE :patron
           OR c.numero_telefonico LIKE :patron
        ORDER BY compras.ultimo_pedido DESC
        LIMIT :limite
        """, nativeQuery = true)
    List<ClienteSinRegistro> buscarConCompras(@Param("patron") String patron, @Param("limite") int limite);

    // Huerfanos: creados antes del cutoff (margen de seguridad, ver
    // ClienteSinRegistroLimpiezaScheduler) y sin ningun Pedido que los referencie -- el admin
    // agrego el cliente en el modal y luego lo reemplazo/cancelo antes de generar la venta.
    @Modifying
    @Query(value = """
        DELETE FROM clientes_sin_registro
        WHERE creado_en IS NOT NULL AND creado_en < :cutoff
          AND id NOT IN (
              SELECT DISTINCT cliente_sin_registro_id FROM pedidos
              WHERE cliente_sin_registro_id IS NOT NULL
          )
        """, nativeQuery = true)
    int eliminarHuerfanosAntesDe(@Param("cutoff") LocalDateTime cutoff);
}
