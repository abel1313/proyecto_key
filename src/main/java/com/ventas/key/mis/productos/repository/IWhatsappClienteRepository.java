package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.WhatsappClienteEntidad;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface IWhatsappClienteRepository extends JpaRepository<WhatsappClienteEntidad, Long> {

    Optional<WhatsappClienteEntidad> findByTelefono(String telefono);

    /** Conversaciones marcadas «requiere atención» (icono de la aplicación, R26). */
    long countByRequiereAtencionTrue();

    /** R23: pausa del bot vencida (la nula nunca entra) y no tomada a mano. */
    List<WhatsappClienteEntidad> findTop20ByBotFijoHumanoFalseAndPausaBotDesdeLessThanEqualOrderByPausaBotDesdeAsc(LocalDateTime limite);

    /** R23: apaga la pausa de forma atómica solo si sigue vencida; devuelve cuántas filas cambió (0 o 1). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update WhatsappClienteEntidad c set c.pausaBotDesde = null "
            + "where c.id = :id and c.botFijoHumano = false and c.pausaBotDesde is not null and c.pausaBotDesde <= :limite")
    int limpiarPausaVencida(@Param("id") Long id, @Param("limite") LocalDateTime limite);

    // Lista de la pantalla de WhatsApp: la conversación con el mensaje más reciente va primero, aunque la atienda una persona o
    // pida atención (decisión del dueño 2026-12-24: «si alguien acaba de mandar mensaje tiene que estar primero»). La marca
    // «Requiere atención» sigue saliendo como etiqueta en cada conversación.
    // Ordena por id como desempate: la columna es DATETIME (segundos) y varias conversaciones pueden empatar.
    Page<WhatsappClienteEntidad> findAllByOrderByUltimaActividadAtDescIdDesc(Pageable pageable);
}
