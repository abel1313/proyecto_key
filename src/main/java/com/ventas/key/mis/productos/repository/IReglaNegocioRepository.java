package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.ReglaNegocioFila;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IReglaNegocioRepository extends JpaRepository<ReglaNegocioFila, String> {
}
