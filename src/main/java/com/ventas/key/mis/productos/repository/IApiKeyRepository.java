package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.ApiKeyFila;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface IApiKeyRepository extends JpaRepository<ApiKeyFila, Integer> {

    List<ApiKeyFila> findAllByOrderByIdDesc();

    Optional<ApiKeyFila> findByClaveSha256(String claveSha256);

    List<ApiKeyFila> findByNombreIgnoreCaseAndRevocadaIsNull(String nombre);

    Optional<ApiKeyFila> findFirstByRolIdAndRevocadaIsNull(Integer rolId);

    @Transactional
    @Modifying
    @Query("UPDATE ApiKeyFila f SET f.ultimoUso = :momento WHERE f.id = :id")
    void anotarUso(@Param("id") Integer id, @Param("momento") LocalDateTime momento);
}
