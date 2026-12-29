# Correos enviados

Para poder contestar «¿se le mandó el correo?». `GET /v1/correos-enviados`, solo administrador.

- **R1** Se guarda fecha, destinatario, asunto, resultado y error corto. Nunca el contenido ni códigos.
- **R2** «ENVIADO» es que el servidor de correo lo aceptó, no que se haya leído.
- **R3** Que falle el registro nunca impide el correo (se guarda en su propia transacción).
- **R4** Hay historial desde el día en que se sube.

Se registra en `EmailService.enviarConImagenes` y en `ChatNotificacionServiceImpl.enviarEmail`. **Un envío nuevo por
otro lado tiene que registrarse también.**
