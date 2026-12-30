# Conectar OpenClaw con Novedades Jade

Formato tomado de la documentación que trae el paquete `openclaw` 2026.12.23 de npm (`docs/tools/skills.md` y
`skills-config.md`). 🕓 **No se ha probado con un OpenClaw real**: es la prueba 34.2.

1. Copia la carpeta `novedades-jade` (`SKILL.md` y `ENDPOINTS.md`) a `~/.openclaw/skills/` (la ven todos tus agentes).
2. Genera la clave (prueba 34.1) y ponla en `~/.openclaw/openclaw.json`, en tu computadora, nunca en el repositorio:

   ```json5
   {
     skills: {
       entries: {
         "novedades-jade": {
           enabled: true,
           apiKey: "PEGA_AQUI_TU_CLAVE",
           env: { NOVEDADES_JADE_URL: "https://qa.backend.novedades-jade.com.mx/mis-productos" },
         },
       },
     },
   }
   ```

   Para producción: `https://backend.novedades-jade.com.mx/mis-productos`, con **otra** clave.
   Si OpenClaw limita a qué hosts puede mandar la clave (Control UI, hosts permitidos de `NOVEDADES_JADE_API_KEY`),
   agrega `qa.backend.novedades-jade.com.mx`, sin `https://`. No autorices `qa.shop`: es la tienda.
3. Comprueba que la vea con `openclaw skills list` y empieza una conversación nueva.
4. Si tu agente corre en un entorno aislado (sandbox), las variables de `skills.entries` no llegan ahí: mira
   «sandboxed skills and env vars» en la documentación de OpenClaw.
