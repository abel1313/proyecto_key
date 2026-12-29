package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.ApiKeyBitacoraFila;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IApiKeyBitacoraRepository extends JpaRepository<ApiKeyBitacoraFila, Long> {

    Page<ApiKeyBitacoraFila> findByApiKeyIdOrderByIdDesc(Integer apiKeyId, Pageable pageable);
}
