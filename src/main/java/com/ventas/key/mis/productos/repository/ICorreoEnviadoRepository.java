package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.CorreoEnviadoFila;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface ICorreoEnviadoRepository extends JpaRepository<CorreoEnviadoFila, Long> {

    @Query("""
            SELECT c FROM CorreoEnviadoFila c
             WHERE (:buscar IS NULL OR c.destinatario LIKE CONCAT('%', :buscar, '%')
                                    OR c.asunto LIKE CONCAT('%', :buscar, '%'))
               AND (:resultado IS NULL OR c.resultado = :resultado)
               AND c.fecha >= :desde AND c.fecha < :hasta
             ORDER BY c.id DESC
            """)
    Page<CorreoEnviadoFila> buscar(@Param("buscar") String buscar, @Param("resultado") String resultado,
                                   @Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                                   Pageable pageable);
}
