package com.ventas.key.mis.productos.controller;

import com.ventas.key.mis.productos.models.PantallaDelMenuDto;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import com.ventas.key.mis.productos.service.MenuLateralService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Menú izquierdo de quien no ha entrado (2026-12-22, el menú se arma desde la base). El de quien ya
// entró es GET /v1/usuarios/mi-menu. Público: solo da lo marcado TODOS o SIN_SESION.
@RestController
@RequestMapping("/v1/menu-lateral")
public class MenuLateralController {

    private final MenuLateralService menuLateralService;

    public MenuLateralController(MenuLateralService menuLateralService) {
        this.menuLateralService = menuLateralService;
    }

    @GetMapping("/sin-sesion")
    public ResponseEntity<ResponseGeneric<List<PantallaDelMenuDto>>> menuSinSesion() {
        return ResponseEntity.ok(new ResponseGeneric<List<PantallaDelMenuDto>>(menuLateralService.menuSinSesion()));
    }
}
