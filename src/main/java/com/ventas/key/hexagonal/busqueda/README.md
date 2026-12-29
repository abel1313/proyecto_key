# busqueda

Reglas de lo que alguien escribe en un buscador, antes de que llegue a una consulta.
Pedido del dueño (2026-12-15): «valida en el back todo lo de código malicioso» en los buscadores.

## Reglas del dominio

1. Vacío o solo espacios = no se escribió nada: el filtro no se aplica.
2. Se quitan los espacios (y el Enter o Tab que manda un lector de código de barras) de los extremos.
3. Máximo 100 caracteres. Ningún nombre ni código de barras pasa de eso.
4. Sin caracteres de control en medio (saltos de línea, tabuladores, nulos).
5. Sin código: nada que parezca una etiqueta HTML (`<script`, `<img`, `</`, `<!`) ni `javascript:`.
   Quien busca un producto no escribe eso; si llega, es un intento de meter código.
6. Las comillas y el apóstrofo se dejan (hay nombres como D'ANGELO): las consultas van con
   parámetros, así que no pueden romper el SQL.
7. `%` y `_` se buscan como texto, no como comodines del LIKE (`paraLike()`).

Las reglas 3 a 5 contestan 400 con un mensaje para el usuario (`BusquedaNoValidaException`).
