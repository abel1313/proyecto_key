package com.ventas.key.mis.productos.entity;

// Quién ve una pantalla en el menú izquierdo (2026-12-22, el menú se arma desde la base).
// Antes esto vivía a mano en navbar.component.html (*ngIf="!isAnonymous", "!isAdminUser"...).
// Solo decide si sale en el menú: quién puede ENTRAR lo siguen cuidando los guards y SecurityConfig.
public enum QuienVeLaPantalla {
    // Cualquiera, con o sin sesión (ej. Inicio, QR de la tienda).
    TODOS,
    // Solo quien no ha entrado (ej. Entrar).
    SIN_SESION,
    // Cualquier cuenta con sesión, sin pedir permiso (ej. Mis pedidos, Favoritos).
    CON_SESION,
    // Cuentas con sesión que no son administrador (ej. Chat: el administrador usa Chat en vivo).
    SOLO_CLIENTES,
    // Quien tenga la pantalla por su rol o por excepción de usuario (lo de Gestión de roles).
    CON_PERMISO
}
