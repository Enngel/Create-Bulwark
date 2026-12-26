# Create: Bulwark

Escudos de energía que funcionan como máquinas. Construye un Generador de escudo, dale combustible o energía FE, conecta módulos con un Bus de campo y protegerá un taller, un pueblo o una nave de Sable en marcha. Un escudo es algo que se maneja: gasta energía, se calienta, recibe el daño donde lo golpean y cae si lo descuidas.

[English](README.md) · [Historial de cambios](CHANGELOG.md) · [Instalar](docs/INSTALAR.md) · [Configuración (en inglés)](docs/CONFIG.md) · [Formatos de datos](DATA_FORMATS.md) · [Créditos de sonido](SOUND_CREDITS.md)

**Se usó [IA como ayuda](#uso-de-ia) para crear este mod.** El mod es joven: guarda una copia de tu mundo. La [lista de comprobación (en inglés)](docs/maintainer/manual-tests-0.12.md) dice qué probar antes de usarlo en un servidor compartido.

## Requisitos

Minecraft 1.21.1, Java 21, NeoForge 21.1.252, Create 6.0.10 y Sable 2.0.6 (con Companion 1.6.0 incluido). El servidor y todos los clientes usan el mismo archivo JAR de Bulwark.

No hace falta nada más. Si están instalados, estos mods añaden funciones: Create: Numismatics (protección de pago), CC: Tweaked (ordenadores), Create Radar (avisos de amenazas), Jade, JEI, Patchouli (el Manual de campo), Vista (cámaras) y los mapas de Xaero.

Los bloques del mod Shield Generators no se convierten. Guarda una copia intacta de cualquier mundo que te importe, junto con sus mods y su configuración.

## Primer escudo

1. Fabrica un Generador de escudo pequeño y colócalo. Ponle carbón o conéctale un cable de FE, y dale una señal de redstone.
2. Ponte las Gafas de ingeniero y míralo. Muestran la resistencia del escudo, el FE que necesita y lo que falta.
3. Coloca un Bus de campo a su lado. Cada módulo de Bulwark que toque el bus se une al campo.
4. Añade una Lente de forma y una Mesa del arquitecto de campo. Una Tarjeta de forma en la lente elige el escudo, y la mesa ajusta tamaño, potencia, aspecto y acceso.

Si el campo cae, mira en las gafas el suministro, el calor y el tiempo de reinicio. Mantén el generador alimentado mientras se reinicia. Ponder explica casi todos los bloques, y un libro con una Bobina de campo da el Manual de campo.

La [tabla de clases](README.md#first-field) recoge tamaños, radios y límites.

## Formas y ventajas

- La **Cúpula** cubre un lugar en el suelo y queda abierta por debajo. La **Burbuja** cierra todos los lados. La **Piel de casco** sigue el exterior de una nave. Sin tarjeta, el generador hace una Cúpula en tierra y una Piel de casco en una nave.
- Una Tarjeta de ventaja en la lente da al escudo uno de los cinco comportamientos de su forma. Cambian cómo recibe el daño, y los paga el Pulso. El Manual de campo explica los quince.
- Un protocolo de operación fija las prioridades del campo: Equilibrado, Ahorro, Fortificar, Recuperación o Automático.

## Las máquinas

| Para | Usa |
| --- | --- |
| aguantar más y recuperarse antes | Matriz de integridad, Bobina regeneradora, Aletas de radiador, Bobina de sobrecarga |
| producir y guardar Pulso | Dinamo de campo, Condensador de volante, Colector de pararrayos |
| recibir más FE | Puerto de energía del campo |
| alimentar los campos más grandes | Reactor de campo, con combustible hecho en máquinas de Create |
| superar un mal momento | Bastidor de emergencia con Células de emergencia, Placa de guarda |
| proteger un lugar lejos del generador | Ancla de campo |
| cargar una nave atracada | Acople de amarre |
| decidir qué hace cada lado | Distribuidor de sectores |
| cambiar el aspecto | Proyector de patrones con una Tarjeta de estilo |
| dejar salir tus disparos | Modulador de frecuencia |
| ver qué pasa | Analizador de campo, Sensor de impactos, Enlaces de visualización, gafas |
| automatizar | Interfaz de señales, Enlace de campo, Relé de amenazas, [ordenadores](examples/computercraft/README.md) |
| vender protección | Contador de servicio |

## Compartir un campo

El campo es de quien colocó el generador. En la mesa, **Resumen → Acceso al campo** permite al dueño invitar a jugadores y quitarles el acceso después, aunque estén desconectados. Los invitados pueden editar el campo, pero no invitar a otros. Un ordenador necesita el permiso del dueño una vez antes de poder cambiar nada. Quién puede entrar o disparar a través del campo se ajusta aparte. En un barco que vuela, eso detiene a quien se mueve hacia el escudo, pero un escudo que pasa por encima de alguien quieto no lo aparta.

Si dos personas editan la misma sección a la vez, queda el último cambio aceptado.

Para compilar el mod, sigue el [README en inglés](README.md#build-and-verification).

## Uso de IA

Se usó IA como ayuda para crear este mod. La idea y las decisiones son mías. En cada compilación, pruebas automáticas comprueban las reglas del juego, y yo pruebo el mod en mi propio servidor. Aun así puede haber errores: si encuentras uno, avísame.

Enngel_0

## Licencia

[MIT](LICENSE): puedes usarlo, cambiarlo, compartirlo e incluirlo en modpacks, siempre junto con el texto de la licencia.

Hay una excepción: 40 archivos de sonido contienen una capa sacada de grabaciones de Pixabay. La licencia MIT no cubre esos archivos. Puedes compartirlos como parte de este mod, pero no como colección de sonidos; [SOUND_CREDITS.md](SOUND_CREDITS.md) dice cuáles son y cómo compilar el mod sin ellos.

Bulwark es un complemento independiente. No lo han hecho ni aprobado los autores de Create, Sable o Minecraft. Los mods con los que funciona no están incluidos y conservan sus licencias.
