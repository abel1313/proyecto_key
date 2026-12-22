package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.MesesIntereses;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IMesesInteresesRepository extends JpaRepository<MesesIntereses, Integer> {
}
