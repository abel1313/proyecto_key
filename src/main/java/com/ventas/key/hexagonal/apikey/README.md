# API keys

Para que un asistente externo (OpenClaw) use la app sin usuario ni contraseña. Plan: `docs/PLAN_API_KEYS_2026-12-29.md`;
guía del asistente: `docs/openclaw/`.

## Reglas

- **R1** La clave completa se muestra una sola vez; en la base queda su SHA-256 y sus últimos 4.
- **R2** `nj_` + 32 bytes al azar; solo en el header `X-API-Key`.
- **R3** Solo lectura = `GET`/`HEAD` más los extras marcados (chat de la tienda, contestar WhatsApp).
- **R4** Los `GET` que modifican se niegan en solo lectura. **Si agregas uno, apúntalo en `AlcanceDeApiKey`.**
- **R5** Ninguna clave entra a `/v1/api-keys` ni `/v1/auth`, ni cambia usuarios, roles, menú o submenú.
- **R6** Solo `ROLE_ADMIN` con su sesión administra claves.
- **R7** Una revocada no se toca; una vencida se puede renovar. Deja de servir si su creador ya no es administrador activo.
- **R8** Inventada, vencida o revocada: el mismo 401.
- **R9** 60 peticiones por minuto por clave, contadas en la memoria de cada servidor.
- **R10** Bitácora de lo que hizo el administrador y de lo que la clave modificó o intentó sin permiso.

## Dónde está

| Qué | Archivo |
|---|---|
| Reglas | `dominio/modelo` (`ApiKey`, `VigenciaPedida`, `AlcanceDeApiKey`, `LimiteDePeticiones`) |
| Administrar y validar | `aplicacion/servicio` |
| Endpoints | `infraestructura/entrada/rest/ApiKeyController` |
| Entrada con clave | `infraestructura/entrada/seguridad` (`ApiKeyFilter`, `IdentidadDeApiKey`), armado en `SecurityConfig` |
| Tablas | `mis/productos/entity/ApiKeyFila`, `ApiKeyBitacoraFila` |
