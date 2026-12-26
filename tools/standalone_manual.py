import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / 'tools'))
import energy_model as em

BOOK = ROOT / 'src/main/resources/assets/create_bulwark/patchouli_books/field_manual'
DOMES = ['Small', 'Medium', 'Big', 'Large', 'Gigantic']
FILE = {c: c.lower() + '_shield_generator' for c in DOMES + ['Hull']}
LOCK = {'Small': (3, 2), 'Medium': (5, 3), 'Big': (8, 4), 'Large': (12, 5), 'Gigantic': (20, 6), 'Hull': (3, 2)}


def num(v, lang):
    s = f'{round(v):,}'
    return s.replace(',', '.') if lang == 'es_es' else s


def power(cls, lang):
    rmin, rmax, rdef, smax, integ, regen, eff, slots, body = em.CLASSES[cls]
    bare = em.upkeep(em.dome(rmax), em.factor(cls))
    full = em.upkeep(em.dome(rmax), em.factor(cls, smax, slots))
    down, cold = LOCK[cls]
    if lang == 'en_us':
        return (f'$(thing)Power$(): a bare generator at x1 on its largest radius draws about $(thing){num(bare, lang)} FE/t$(); '
                f'at full strength with every slot on matrices about $(thing){num(full, lang)} FE/t$(). Its body takes up to '
                f'{num(body, lang)} FE per tick; every $(item)Field Energy Port$() on its bus adds its own rate. After a collapse: '
                f'{down} s down, then {cold} s of cold start in which the field is already up and rebuilds its integrity.')
    return (f'$(thing)Energía$(): sin módulos a x1 y radio máximo consume unos $(thing){num(bare, lang)} FE/t$(); a fuerza '
            f'máxima con todas las ranuras en matrices, unos $(thing){num(full, lang)} FE/t$(). Su cuerpo acepta hasta '
            f'{num(body, lang)} FE por tick; cada $(item)Puerto de energía del campo$() de su bus suma su propio caudal. Tras '
            f'un colapso: {down} s caído y luego {cold} s de arranque en frío, en los que el campo ya está en pie y recupera '
            f'su integridad.')


def cost(cls, lang):
    eff = em.CLASSES[cls][6]
    if cls == 'Hull':
        return (f'Cost factor $(thing){eff:.2f}$(), and a Hull Skin needs half the upkeep of a dome of the same surface.'
                if lang == 'en_us' else
                f'Factor de coste $(thing){eff:.2f}$(), y una Piel de casco consume la mitad que una cúpula de la misma superficie.')
    tail_en = 'the highest; each class above pays less for the same shield.' if cls == 'Small' else \
        'each class above pays less for the same shield, each class below more.' if cls != 'Gigantic' else \
        'the lowest; no class pays less for the same shield.'
    tail_es = 'el más alto; cada clase superior paga menos por el mismo escudo.' if cls == 'Small' else \
        'cada clase superior paga menos por el mismo escudo, cada inferior más.' if cls != 'Gigantic' else \
        'el más bajo; ninguna clase paga menos por el mismo escudo.'
    return (f'Cost factor $(thing){eff:.2f}$(): {tail_en}' if lang == 'en_us'
            else f'Factor de coste $(thing){eff:.2f}$(): {tail_es}'.replace(f'{eff:.2f}', f'{eff:.2f}'.replace('.', ',')))


OLD_COST = {'en_us': re.compile(r'\d+ % of the normal generator\'s burn for the same (shield|surface)\.'),
            'es_es': re.compile(r'Gasta el \d+ % que el generador normal para (el mismo escudo|la misma superficie)\.')}
OLD_POWER = {'en_us': re.compile(r'\$\(thing\)Power\$\(\): a bare generator .*the normal shield holding meanwhile\.'),
             'es_es': re.compile(r'\$\(thing\)Energía\$\(\): sin módulos .*con el escudo normal aguantando\.')}

FIXED = {
    'en_us': {
        ('small_shield_generator', 0, 'The first upgrade.'): 'The first tier, and the one to start with.',
        ('small_shield_generator', 0, 'paid by its own fuel'): 'paid from its own FE store',
        ('small_shield_generator', 1, None):
            'Craft: $(item)Brass Casing$() in the middle, $(item)Resonant Brass$() in the corners, $(item)Polished Rose '
            'Quartz$() on the sides and $(item)Electron Tubes$() above and below. A redstone signal switches it on. It runs '
            'on FE or on furnace fuel: one coal holds the default 8-block dome for about a minute. After a collapse it is '
            'back in 5 seconds (3 s down, then 2 s of cold start in which it is already up).',
        ('generator_classes', 0, None):
            'The $(item)Small Shield Generator$() is the first tier, crafted from Create parts. Each class above is crafted '
            'from the one below it, and each runs a full Bulwark field by itself, $(thing)no modules needed$(). Bigger '
            'classes cover more ground and take more modules, but need far more power.',
        ('generator_classes', 1, None):
            '$(thing)Cost$(): a field pays its upkeep in FE every tick from the generator\'s store, which FE cables, '
            '$(item)Field Energy Ports$() or furnace fuel fill. The upkeep grows with the shell\'s surface to the power 1.5 '
            '(twice the radius, eight times the FE) and with the strength, and each class above pays less for the same '
            'shield. A city-sized field at full strength needs a power plant of hundreds of millions of FE per tick.',
        ('generator_classes', 2, None):
            '$(thing)Collapse$(): only lost integrity brings a field down. When it runs out the field drops for its class\'s '
            'lockout time, then comes back through a short cold start in which it is already up and rebuilds its '
            'integrity. A field also starts that way. Without power or without a redstone signal it is simply off.',
        ('hull_shield_generator', 0, 'crafted from a normal generator'): 'crafted from Create parts',
        ('hull_shield_generator', 2, None):
            'Craft: top: $(item)Resonant Brass$() between $(item)Sturdy Sheets$(); middle: $(item)Brass Casing$() between '
            '$(item)Electron Tubes$(); bottom: a $(item)Precision Mechanism$() between $(item)Sturdy Sheets$(). A redstone '
            'signal switches it on. Its body takes up to 2,000 FE per tick of FE or furnace fuel; every $(item)Field Energy '
            'Port$() on its bus adds its own rate. After a collapse it is back in 5 seconds (3 s down, then 2 s of cold '
            'start in which it is already up).',
        ('first_shield', 0, 'A $(item)Shield Generator$() is the $(thing)core$().'):
            'A Bulwark shield generator is the $(thing)core$(): any class, starting with the $(item)Small Shield '
            'Generator$().',
    },
    'es_es': {
        ('small_shield_generator', 0, 'La primera mejora.'): 'El primer nivel, con el que se empieza.',
        ('small_shield_generator', 0, 'pagada con su propio combustible'): 'pagada con su propia reserva de FE',
        ('small_shield_generator', 1, None):
            'Receta: $(item)Revestimiento de latón$() en el centro, $(item)Latón resonante$() en las esquinas, $(item)Cuarzo '
            'rosa pulido$() a los lados y $(item)Tubos de electrones$() arriba y abajo. Una señal de redstone lo enciende. '
            'Funciona con FE o con combustible de horno: un carbón mantiene la cúpula de 8 bloques por defecto durante '
            'cerca de un minuto. Tras un colapso vuelve en 5 segundos (3 s caído y luego 2 s de arranque en frío en los '
            'que ya está en pie).',
        ('generator_classes', 0, None):
            'El $(item)Generador de escudo pequeño$() es el primer nivel y se fabrica con piezas de Create. Cada clase '
            'superior se fabrica a partir de la anterior, y cada una mantiene un campo Bulwark completo por sí sola, '
            '$(thing)sin módulos$(). Las clases mayores cubren más terreno y admiten más módulos, pero necesitan mucha más '
            'energía.',
        ('generator_classes', 1, None):
            '$(thing)Coste$(): un campo paga su mantenimiento en FE cada tick desde la reserva del generador, que llenan '
            'los cables de FE, los $(item)Puertos de energía del campo$() o el combustible de horno. El mantenimiento crece '
            'con la superficie del escudo elevada a 1,5 (el doble de radio, ocho veces el FE) y con la fuerza, y cada '
            'clase superior paga menos por el mismo escudo. Un campo del tamaño de una ciudad a plena fuerza necesita una '
            'central de cientos de millones de FE por tick.',
        ('generator_classes', 2, None):
            '$(thing)Colapso$(): solo la integridad perdida derriba un campo. Cuando se agota, el campo cae durante el '
            'bloqueo de su clase y luego vuelve con un breve arranque en frío en el que ya está en pie y recupera su '
            'integridad. Un campo también arranca así. Sin energía o sin señal de redstone, simplemente está apagado.',
        ('hull_shield_generator', 0, 'hecha con un generador normal'): 'hecha con piezas de Create',
        ('hull_shield_generator', 2, None):
            'Receta: arriba, $(item)Latón resonante$() entre $(item)Láminas resistentes$(); en medio, $(item)Revestimiento '
            'de latón$() entre $(item)Tubos de electrones$(); abajo, un $(item)Mecanismo de precisión$() entre '
            '$(item)Láminas resistentes$(). Una señal de redstone lo enciende. Su cuerpo acepta hasta 2.000 FE por tick de '
            'FE o combustible de horno; cada $(item)Puerto de energía del campo$() de su bus suma su propio caudal. Tras un '
            'colapso vuelve en 5 segundos (3 s caído y luego 2 s de arranque en frío en los que ya está en pie).',
        ('first_shield', 0, 'Un $(item)Generador de escudo$() es el $(thing)núcleo$().'):
            'Un generador de escudo de Bulwark es el $(thing)núcleo$(): cualquier clase, empezando por el $(item)Generador '
            'de escudo pequeño$().',
    },
}


def main():
    write = '--write' in sys.argv
    changed, missing = 0, []
    for lang in ('en_us', 'es_es'):
        pages = {}
        for stem in {k[0] for k in FIXED[lang]} | set(FILE.values()):
            path = BOOK / lang / 'entries' / f'{stem}.json'
            pages[stem] = (path, json.loads(path.read_text('utf-8')))
        for cls, stem in FILE.items():
            for page in pages[stem][1]['pages']:
                t = page.get('text', '')
                t2 = OLD_COST[lang].sub(lambda m: cost(cls, lang), t)
                if cls != 'Small' and cls != 'Hull':
                    t2 = OLD_POWER[lang].sub(lambda m: power(cls, lang), t2)
                if t2 != t:
                    page['text'] = t2
                    changed += 1
        for (stem, i, old), new in FIXED[lang].items():
            page = pages[stem][1]['pages'][i]
            if old is None:
                if page['text'] != new:
                    page['text'] = new
                    changed += 1
            elif old in page['text']:
                page['text'] = page['text'].replace(old, new)
                changed += 1
            elif new not in page['text']:
                missing.append(f'{lang} {stem} p{i}: "{old}"')
        for stem, (path, doc) in pages.items():
            text = json.dumps(doc, ensure_ascii=False, indent=2) + '\n'
            if write and text != path.read_text('utf-8'):
                path.write_text(text, 'utf-8', newline='\n')
    left = []
    for lang in ('en_us', 'es_es'):
        for path in sorted((BOOK / lang / 'entries').glob('*.json')):
            t = path.read_text('utf-8')
            for word in ('normal generator', 'normal shield', 'generador normal', 'escudo normal',
                         '$(item)Shield Generator$()', '$(item)Generador de escudo$()'):
                if word in t:
                    left.append(f'{lang}/{path.name}: {word}')
    print(f'{changed} page texts {"written" if write else "would change"}')
    for m in missing:
        print('  old text not found:', m)
    for m in left:
        print('  still mentions Shield Generators:', m)
    return 1 if left and write else 0


if __name__ == '__main__':
    sys.exit(main())
