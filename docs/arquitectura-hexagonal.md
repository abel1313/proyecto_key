# Arquitectura hexagonal + clean, un método una responsabilidad y reglas de dominio nuevo

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

> La skill `arquitectura-hexagonal-limpia` es la guía de uso diario.

## Arquitectura — Hexagonal + Clean para todo lo nuevo (2026-09-18)

**Regla:** todo lo que arranque **de cero** (un dominio nuevo, un controller nuevo, un
modelo nuevo) se escribe con arquitectura hexagonal y clean architecture, en
`src/main/java/com/ventas/key/hexagonal/`.

**Lo viejo no se toca por tocar.** `mis/productos/{controller,service,entity,repository}`
se queda como está. Se migra una pieza **solo cuando haya que modificarla por otra razón**
— nunca un refactor masivo de golpe.

### Dónde está documentado
- `hexagonal/README.md` — la arquitectura, la regla de dependencia, el mapeo entre los
  conceptos de Hexagonal y los de Clean
- `hexagonal/_plantilla/` — el molde a copiar para cada dominio nuevo, con un README por
  carpeta que dice qué va, qué no va, y a qué corresponde en cada arquitectura

### Estructura: primero el dominio, después la capa
```
hexagonal/
├── _plantilla/          ← molde: cp -r _plantilla/ <dominio>/
├── imagen/
│   ├── dominio/ aplicacion/ infraestructura/
└── presentacion/
    ├── dominio/ aplicacion/ infraestructura/
```
Cada dominio queda autocontenido: si mañana se muda a otro micro, se mueve la carpeta
entera.

### La regla de dependencia
```
infraestructura ──▶ aplicacion ──▶ dominio        (nunca al revés)
```
`dominio/` no importa Spring, ni JPA, ni Jackson. Si un archivo de `dominio/` tiene un
`import org.springframework.*` o `jakarta.persistence.*`, está mal ubicado.

### Cómo leer las marcas en los README
Cada carpeta dice a qué corresponde en ambas arquitecturas:
```
[Hexagonal: Driven Port]   [Clean: Interface Adapter]
```
Sirve para no perderse: son dos vocabularios para casi lo mismo. Hexagonal aporta
*puerto/adaptador*; Clean aporta *capas y regla de dependencia*.

---

## Regla — un método, una responsabilidad

Un método que escribe en disco **escribe en disco**. No guarda en BD, no publica a Rabbit,
no invalida caché. El que orquesta es otro, y llama a los tres.

Lo mismo para los puertos: un puerto llamado "cliente disco" no puede tener la mitad de
sus métodos consultando la base de datos.

**Por qué existe esta regla — dos casos reales de este proyecto:**

1. `ProductosServiceImpl.mappImagenes()` escribía la imagen en disco **y** después otro
   método la subía al micro. Cada imagen quedaba guardada **dos veces**
   (ver `DUPLICADO_IMAGENES_AGREGAR_MODELO.md`, corregido 2026-09-18).
2. `ClienteDiscoPort` en `micro_imagenes` se llama "cliente disco" pero
   `resolverArchivo()`, `readAll()`, `verificarExistentes()` e `isHuerfana()` consultan la
   BD, y `eliminarRelacionesDuplicadasVariante()` es SQL puro que ni toca disco. Resultado:
   no se puede reusar la escritura en disco sin arrastrar la base detrás.


## Regla — antes de crear un dominio: primero las reglas, después el código

No se modela hasta tener las reglas del dominio escritas y acordadas.

El pedido nunca llega completo. Llega como *"quiero vender carros, que el producto sea un
carro y que corra"* — y faltan las reglas que nadie dijo pero el dominio necesita: ¿un
carro apagado puede correr?, ¿se puede encender uno ya encendido?, ¿se puede apagar en
movimiento?

**Parte del trabajo es proponer esas reglas que no se dijeron**, no solo implementar lo
literal. El checklist completo (identidad, estados y transiciones, invariantes,
validaciones, efectos de borde, permisos) está en `hexagonal/_plantilla/README.md`.

Orden de construcción, siempre de adentro hacia afuera:
```
modelo → excepciones → puerto salida → puerto entrada → servicio → adaptadores → controller → DTOs
```
Arrancar por el controller hace que el diseño gire alrededor del JSON en vez del negocio.


