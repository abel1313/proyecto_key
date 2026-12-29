package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.CarritoGuardadoFila;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ICarritoGuardadoRepository extends JpaRepository<CarritoGuardadoFila, Integer> {

    List<CarritoGuardadoFila> findByEstadoOrderByCreadoDesc(String estado);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CarritoGuardadoFila c WHERE c.id = :id")
    Optional<CarritoGuardadoFila> findByIdWithLock(@Param("id") Integer id);
}
