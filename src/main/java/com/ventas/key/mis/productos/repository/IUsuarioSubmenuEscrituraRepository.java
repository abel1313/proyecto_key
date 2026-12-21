package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.UsuarioSubmenuEscritura;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IUsuarioSubmenuEscrituraRepository extends BaseRepository<UsuarioSubmenuEscritura, Integer> {

    List<UsuarioSubmenuEscritura> findByUsuarioId(Integer usuarioId);

    Optional<UsuarioSubmenuEscritura> findByUsuarioIdAndSubmenuId(Integer usuarioId, Integer submenuId);
}
