# Instalar, actualizar y volver atrás

[English](INSTALL.md)

## Qué necesitas

| | Se acepta | Probado con |
| --- | --- | --- |
| Minecraft | 1.21.1 | 1.21.1 |
| Java | 21 | 21.0.10 |
| NeoForge | 21.1.228 o posterior, línea 21.1 | 21.1.252 |
| Create | 6.0.10 o posterior, línea 6.0 | 6.0.10 |
| Sable | 2.0.6 o posterior, anterior a la 3 | 2.0.6 |

Sable lleva su biblioteca Companion dentro de su propio JAR. Si falta algo o es demasiado antiguo, el juego se detiene y lo dice. Los demás mods compatibles son opcionales; están en el [LEEME](../LEEME.md).

## En un perfil de un jugador

1. Crea un perfil nuevo con Minecraft 1.21.1 y NeoForge 21.1.252.
2. Pon los JAR de Create, Sable y Bulwark en su carpeta `mods`.
3. Abre el juego y crea un mundo nuevo.

## En un servidor

El JAR de Bulwark tiene que ser el mismo archivo en el servidor y en todos los clientes. Compáralo con el SHA-256 que acompaña a la versión.

1. Para el servidor. Copia la carpeta entera: mundos, `config`, `mods` y datos de los jugadores. Esa copia es tu camino de vuelta; no la toques.
2. Prueba primero el conjunto nuevo en una segunda copia, en otro puerto y con uno o dos jugadores.
3. Pon los JAR en la carpeta `mods` del servidor y en la de cada jugador. Quita los JAR antiguos de Bulwark: con dos versiones juntas el juego no arranca.
4. Arranca el servidor una vez y vuelve a pararlo. Así escribe `config/create_bulwark-server.toml`. Revisa los ajustes de abajo antes de abrirlo.
5. Arráncalo, entra con una cuenta que no sea de operador y construye un Generador de escudo pequeño. Después reinicia el servidor y comprueba que el escudo vuelve.

Ajustes que conviene decidir en un servidor compartido ([todos, en inglés](CONFIG.md)):

- `maxFieldsPerOwner`: cuántos escudos puede tener un jugador.
- `accessOperatorBypass` y `accessCreativeBypass`: si los operadores y los jugadores en creativo pueden cambiar cualquier escudo.
- `mapAccess`: quién ve los escudos grandes en los mapas de Xaero.
- `upkeepScale`: hace que mantener los escudos cueste menos o más.

## Actualizar

Repite los pasos del servidor con el JAR nuevo; la copia, lo primero. Una versión nueva añade los ajustes que falten y conserva los valores que cambiaste.

- **De 0.11 a 0.12:** se conservan los mundos, los escudos, las tarjetas y los ajustes. El dueño debe autorizar una vez cada ordenador que controle su escudo, en la Mesa del arquitecto de campo. Con `accessComputerApproval = false` no hace falta.
- **De 0.10 o anterior:** esas versiones ponían módulos en los generadores del mod Shield Generators. Esos bloques no se convierten. Termina ese mundo con sus mods antiguos o empieza uno nuevo.
- **De una versión con cañones rotatorios y misiles:** lee [Moving from an arsenal playtest](ARSENAL_MIGRATION.md), en inglés.

## Volver atrás

Vuelve con la copia completa: mundos, `config` y `mods` del mismo momento.

No abras un mundo nuevo con un Bulwark más antiguo. La versión antigua no conoce los bloques y objetos nuevos, y Minecraft borra lo que no conoce cuando guarda la zona.

Si quieres quitar Bulwark para siempre, recoge antes sus bloques y objetos o acepta que desaparezcan.

## Si algo va mal

1. Busca `create_bulwark` en `logs/latest.log`.
2. Mira el escudo con las Gafas de ingeniero o pon un Analizador de campo en su Bus de campo. Los dos dicen cuál es el problema más urgente.
3. Los operadores pueden usar `/bulwark inspect` para ver el estado del escudo más cercano y `/bulwark selftest` para los mods opcionales.
4. Para informar de un fallo, apunta las versiones, los pasos, qué esperabas y qué pasó, y añade el registro. Quita las direcciones y los nombres de jugadores que no quieras compartir.
