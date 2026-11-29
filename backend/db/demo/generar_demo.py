#!/usr/bin/env python3
"""
Genera db/demo/demo_final_mvp.sql a partir de datos REALES de Profeco que ya estan en backend/datos:

  - datos/qqp-api/*.json        capturas del buscador QQP (precios vigentes, nov-2026)
  - datos/QQP_Morelia_2026*.csv datos abiertos QQP (ene-mar y jul-2026): historial y coordenadas
  - src/etl/mapeo-canasta.json  alias -> producto canonico (mismo catalogo que usa el ETL)
  - datos/catalogo_profeco.json presentaciones del catalogo (marca, descripcion, cantidad, unidad)

No inventa precios. Las claves de origen (precios.clave_origen) son las MISMAS que calcula el ETL
(claveObservacion en src/etl/qqp-api/observacion.ts y generarClave en src/etl/cargar-profeco.ts),
asi que si el ETL ya cargo una observacion, el script no la duplica, y viceversa.

Uso (desde backend/):   python3 db/demo/generar_demo.py [--hash-demo '<bcrypt>']
"""
import argparse, csv, glob, hashlib, json, math, os, re, sys, unicodedata
from collections import defaultdict
from datetime import date, datetime, timedelta, timezone

AQUI = os.path.dirname(os.path.abspath(__file__))
BACKEND = os.path.normpath(os.path.join(AQUI, '..', '..'))
DATOS = os.path.join(BACKEND, 'datos')
SALIDA = os.path.join(AQUI, 'demo_final_mvp.sql')
CENTRO = (19.7027, -101.1925)  # centro de Morelia: el mismo punto que usa la app si se niega la ubicacion
RADIO_DEMO_KM = 5

# Cadenas que entran a la demo. Nombre para mostrar, canal y subtipo.
CADENAS = {
    'wal-mart': ('Wal-Mart', 'Formal', 'supermercado'),
    'hipermercado soriana': ('Hipermercado Soriana', 'Formal', 'supermercado'),
    'mega soriana': ('Mega Soriana', 'Formal', 'supermercado'),
    'chedraui': ('Chedraui', 'Formal', 'supermercado'),
    'la comer': ('La Comer', 'Formal', 'supermercado'),
    'bodega aurrera': ('Bodega Aurrera', 'Formal', 'bodega'),
    'mercado publico': ('Mercado Público', 'Informal', 'mercado_publico'),
    'tortillerias tradicionales': ('Tortillerías Tradicionales', 'Informal', 'tortilleria'),
}
NOMBRES_UNIDAD = {'g': 'Gramo', 'ml': 'Mililitro', 'pza': 'Pieza', 'rollo': 'Rollo', 'manojo': 'Manojo'}

# Canasta de ejemplo del usuario A: (producto canonico, marca, descripcion del catalogo, cantidad)
CANASTA_DEMO = [
    ('Tortilla de Maíz', 'S/M', None, 2),
    ('Leche Ultrapasteurizada', 'Alpura. Clásica', None, 3),
    ('Aceite', '1_2_3', None, 1),
    ('Jitomate', 'S/M', None, 1),
    ('Café Soluble', 'Nescafé. Clásico', None, 1),
]
ALERTA_DEMO = ('Tortilla de Maíz', 'S/M')  # alerta del usuario A (precio objetivo = minimo actual - 1)


# ---------------------------------------------------------------- utilidades (iguales al ETL)
def norm(s):
    """= normalizarTexto (src/etl/transformar.ts)."""
    s = unicodedata.normalize('NFD', s or '')
    s = re.sub('[̀-ͯ]', '', s)
    return re.sub(r'\s+', ' ', s.lower().strip())

def llave(s):
    return re.sub(r'[^a-z0-9]', '', norm(s))

def js_num(x):
    """Numero tal como lo serializa JSON.stringify en JS (22.0 -> 22)."""
    x = float(x)
    return int(x) if x.is_integer() else x

def sha(datos):
    return hashlib.sha256(json.dumps(datos, ensure_ascii=False, separators=(',', ':')).encode('utf-8')).hexdigest()

def clave_api(o):
    """= claveObservacion (src/etl/qqp-api/observacion.ts)."""
    return sha(['profeco-qqp-api', norm(o['tipo_producto']), norm(o['producto']), norm(o['cadena_comercial']),
                norm(o['establecimiento']), norm(o['direccion']), o.get('cp') or '', o['fecha_observacion'].strip(),
                js_num(o['precio'])])

def clave_csv(r):
    """= generarClave (src/etl/cargar-profeco.ts)."""
    return sha(['profeco', norm(r['producto']), norm(r['marca']), norm(r['presentacion']), norm(r['cadena_comercial']),
                norm(r['nombre_comercial']), norm(r['direccion']), norm(r['estado']), norm(r['municipio']),
                r['fecha_registro'].strip().replace('/', '-'), js_num(r['precio'])])

def direccion_completa(d, colonia, cp):
    """= direccionCompleta (src/etl/qqp-api/texto.ts)."""
    partes = [d.strip(), f'Col. {colonia.strip()}' if (colonia or '').strip() else '', f'Cp. {cp.strip()}' if (cp or '').strip() else '']
    return '. '.join(p for p in partes if p)

def km(a, b):
    la1, lo1, la2, lo2 = map(math.radians, (a[0], a[1], b[0], b[1]))
    h = math.sin((la2 - la1) / 2) ** 2 + math.cos(la1) * math.cos(la2) * math.sin((lo2 - lo1) / 2) ** 2
    return 6371 * 2 * math.asin(math.sqrt(h))

def q(v):
    if v is None:
        return 'NULL'
    if isinstance(v, (int, float)):
        return repr(v)
    return "'" + str(v).replace("'", "''") + "'"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--hash-demo', required=True, help='hash bcrypt de la contrasena de las cuentas demo')
    args = ap.parse_args()

    # Catalogo
    mapeo = json.load(open(os.path.join(BACKEND, 'src', 'etl', 'mapeo-canasta.json'), encoding='utf-8'))
    alias = {}
    for p in mapeo['productos']:
        for a in [p['canonico'], *p.get('alias', [])]:
            alias[norm(a)] = p['canonico']
    catalogo = defaultdict(list)
    for c in json.load(open(os.path.join(DATOS, 'catalogo_profeco.json'), encoding='utf-8'))['presentaciones']:
        if c['unidad'] in NOMBRES_UNIDAD:
            catalogo[norm(c['producto'])].append(c)

    def tokens(*textos):
        return {t for x in textos for t in re.findall(r'[a-z0-9]+', norm(x)) if t != 'granel'}

    def presentacion_de(tipo, marca, descripcion):
        """Empareja una observacion con una presentacion del catalogo por tokens (Profeco reordena el texto:
        'ALPURA. CLASICA, PARCIALMENTE DESCREMADA. CAJA 1 LT. AZUL' = 'Alpura. Clasica' + 'Caja 1 Lt. ... Azul').
        Exige la marca completa y las mismas cantidades; gana la de mayor parecido si es unica y >= 0.75."""
        canon = alias.get(norm(tipo))
        if not canon:
            return None
        obs_t = tokens(marca, descripcion)
        puntajes = []
        for c in catalogo.get(norm(canon), []):
            cat_t = tokens(c['marca'], c['descripcion'])
            if not tokens(c['marca']) <= obs_t:
                continue
            if {t for t in cat_t if t.isdigit()} != {t for t in obs_t if t.isdigit()}:
                continue
            puntajes.append((len(obs_t & cat_t) / len(obs_t | cat_t), c))
        puntajes.sort(key=lambda x: -x[0])
        if not puntajes or puntajes[0][0] < 0.75 or (len(puntajes) > 1 and puntajes[1][0] == puntajes[0][0]):
            return None
        c = puntajes[0][1]
        return (c['categoria'], c['producto'], c['marca'], c['descripcion'], float(c['cantidad']), c['unidad'])

    # Coordenadas reales de cada sucursal, tomadas de los datos abiertos QQP
    filas_csv = []
    coords = defaultdict(list)
    for f in sorted(glob.glob(os.path.join(DATOS, 'QQP_Morelia_2026*.csv'))):
        for r in csv.DictReader(open(f, encoding='utf-8', errors='ignore')):
            filas_csv.append(r)
            try:
                coords[norm(r['nombre_comercial'])].append((float(r['latitud']), float(r['longitud']), llave(r['direccion'])))
            except ValueError:
                pass

    # Observaciones vigentes del buscador QQP (todas las capturas, sin repetir)
    manana = (date.today() + timedelta(days=1)).isoformat()
    obs = {}
    capturas = sorted(glob.glob(os.path.join(DATOS, 'qqp-api', '*.json')))
    for f in capturas:
        for o in json.load(open(f, encoding='utf-8'))['observaciones']:
            if norm(o.get('municipio') or '') not in ('', 'morelia') or not o.get('precio') or o['precio'] <= 0:
                continue
            if o['fecha_observacion'].strip() > manana:
                continue
            obs[clave_api(o)] = o

    tiendas = {}   # clave_tienda -> datos
    precios = []   # (clave_origen, pres, clave_tienda, precio, fecha)
    sin_coord = set()
    for clave, o in obs.items():
        cad = norm(o['cadena_comercial'])
        if cad not in CADENAS:
            continue
        partes = o['producto'].split(', ', 2)
        if len(partes) < 3:
            continue
        pres = presentacion_de(o['tipo_producto'], partes[1], partes[2])
        if not pres:
            continue
        ct = (cad, norm(o['establecimiento']), llave(o['direccion']))
        if ct not in tiendas:
            cands = coords.get(norm(o['establecimiento']), [])
            punto = next(((la, lo) for la, lo, d in cands if d.startswith(llave(o['direccion'])[:30])), None)
            if punto is None:
                sin_coord.add(o['establecimiento'])
                continue
            nombre, tipo, subtipo = CADENAS[cad]
            tiendas[ct] = dict(cadena=o['cadena_comercial'].strip(), nombre=nombre, tipo=tipo, subtipo=subtipo,
                               establecimiento=o['establecimiento'].strip(), direccion=o['direccion'].strip(),
                               completa=direccion_completa(o['direccion'], o.get('colonia'), o.get('cp')),
                               lat=punto[0], lng=punto[1])
        precios.append((clave, pres, ct, float(o['precio']), o['fecha_observacion'].strip()))

    # Solo presentaciones con precio en los DOS canales: es lo que hace visible la comparacion
    canales = defaultdict(set)
    for _, pres, ct, _, _ in precios:
        canales[pres].add(tiendas[ct]['tipo'])
    elegidas = {p for p, c in canales.items() if c == {'Formal', 'Informal'}}
    precios = [x for x in precios if x[1] in elegidas]
    usadas = {x[2] for x in precios}
    tiendas = {k: v for k, v in tiendas.items() if k in usadas}

    # Historial: ultimo precio de cada mes en los datos abiertos, misma sucursal y presentacion
    # Solo pares (presentacion, sucursal) que tienen precio actual: asi el precio vigente siempre es el de noviembre
    # y el historial no aparece como precio "desactualizado" en la comparacion.
    actuales = {(x[1], x[2]) for x in precios}
    hist = {}
    for r in filas_csv:
        cad = norm(r['cadena_comercial'])
        if cad not in CADENAS:
            continue
        pres = presentacion_de(r['producto'], r['marca'], r['presentacion'])
        if pres not in elegidas:
            continue
        ct = next((k for k in tiendas if k[0] == cad and k[1] == norm(r['nombre_comercial']) and llave(r['direccion']).startswith(k[2][:30])), None)
        if not ct or (pres, ct) not in actuales:
            continue
        try:
            precio = float(r['precio'])
        except ValueError:
            continue
        fecha = r['fecha_registro'].strip().replace('/', '-')
        k = (pres, ct, fecha[:7])
        if k not in hist or fecha > hist[k][4]:
            hist[k] = (clave_csv(r), pres, ct, precio, fecha)
    historial = list(hist.values())

    # ------------------------------------------------------------ reporte en consola
    def vigentes():
        ult = {}
        for c, p, t, pr, f in precios:
            if (p, t) not in ult or f > ult[(p, t)][1]:
                ult[(p, t)] = (pr, f)
        return ult
    ult = vigentes()
    en_radio = {t for t, v in tiendas.items() if km(CENTRO, (v['lat'], v['lng'])) <= RADIO_DEMO_KM}
    print(f'capturas QQP: {len(capturas)} | observaciones: {len(obs)}', file=sys.stderr)
    print(f'presentaciones con ambos canales: {len(elegidas)} | sucursales: {len(tiendas)} '
          f'({sum(1 for v in tiendas.values() if v["tipo"] == "Informal")} informales) | '
          f'precios vigentes: {len(precios)} | historial: {len(historial)}', file=sys.stderr)
    if sin_coord:
        print(f'sucursales omitidas por no tener coordenadas en los datos abiertos: {sorted(sin_coord)}', file=sys.stderr)
    for t, v in sorted(tiendas.items(), key=lambda kv: km(CENTRO, (kv[1]['lat'], kv[1]['lng']))):
        print(f'  {km(CENTRO, (v["lat"], v["lng"])):4.1f} km  {v["tipo"]:8} {v["establecimiento"]}', file=sys.stderr)

    def buscar(producto, marca):
        return next((p for p in sorted(elegidas) if norm(p[1]) == norm(producto) and llave(p[2]) == llave(marca)), None)

    canasta = []
    for producto, marca, _, cant in CANASTA_DEMO:
        p = buscar(producto, marca)
        if not p:
            sys.exit(f'La canasta demo pide {producto} / {marca}, que no tiene precio en ambos canales')
        canasta.append((p, cant))
    # Evaluacion igual al optimizador (una tienda y combinacion de 2) para comprobar que la demo muestra ambos casos
    por_tienda = defaultdict(dict)
    for (p, t), (pr, _) in ult.items():
        if t in en_radio:
            por_tienda[t][p] = pr
    def costo(sub):
        tot, falt = 0, 0
        for p, c in canasta:
            vals = [por_tienda[t][p] for t in sub if p in por_tienda[t]]
            if vals:
                tot += min(vals) * c
            else:
                falt += 1
        return falt, round(tot, 2)
    unas = sorted((costo([t]), t) for t in por_tienda)
    import itertools
    dos = sorted((costo(list(s)), s) for s in itertools.combinations(por_tienda, 2))
    print('\ncanasta demo (radio %d km):' % RADIO_DEMO_KM, file=sys.stderr)
    for (f, tot), t in unas[:4]:
        print(f'  1 tienda   faltan {f}  ${tot:8.2f}  {tiendas[t]["establecimiento"]}', file=sys.stderr)
    for (f, tot), s in dos[:3]:
        print(f'  2 tiendas  faltan {f}  ${tot:8.2f}  {" + ".join(tiendas[t]["establecimiento"] for t in s)}', file=sys.stderr)

    p_alerta = buscar(*ALERTA_DEMO)
    min_alerta = min(pr for (p, t), (pr, _) in ult.items() if p == p_alerta and t in en_radio)
    objetivo = round(min_alerta - 1, 2)
    print(f'\nalerta demo: {p_alerta[1]} {p_alerta[2]} | minimo actual ${min_alerta:.2f} | objetivo ${objetivo:.2f}', file=sys.stderr)

    # ------------------------------------------------------------ SQL
    ahora = datetime.now(timezone.utc).strftime('%Y-%m-%d %H:%M UTC')
    def clave_pres(p):
        return sha(list(p))[:16]
    L = []
    w = L.append
    w(f"""-- =====================================================================================================
-- Kesta - datos para la demostracion final del MVP (Morelia)
-- Generado por db/demo/generar_demo.py el {ahora}. NO editar a mano: regenerar con el script.
--
-- Origen: SOLO datos reales de Profeco (buscador QQP, capturas {', '.join(os.path.basename(c)[9:19] for c in capturas)};
-- datos abiertos QQP 2026 para historial y coordenadas). Canal informal = mercados publicos y tortillerias
-- tradicionales que Profeco monitorea. No hay precios inventados.
--
-- Que hace (todo en una transaccion, idempotente: se puede correr varias veces):
--   1. Ciudad Morelia y fuentes 'profeco' y 'comunidad' (sin la de comunidad, reportar precio da error 500).
--   2. Catalogo: categorias, marcas, unidades, productos y presentaciones. Reutiliza lo que ya cargo el ETL.
--   3. Comercios: reclasifica Mercado Publico y Tortillerias Tradicionales como Informal (el ETL los crea Formal).
--   4. Sucursales con direccion y coordenadas reales, en estado 'Verificada' (CAT-05 solo lista verificadas).
--   5. {len(precios)} precios vigentes y {len(historial)} precios de historial (ON CONFLICT por clave_origen = la del ETL).
--   6. Cuentas demo A, B y C (rol usuario, radio {RADIO_DEMO_KM} km), una canasta de ejemplo de A y una alerta de A.
--
-- Ejecutar (desde backend/, contra la base del piloto):
--   psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f db/demo/demo_final_mvp.sql
-- NO correrlo sobre una base cargada con db/seed.sql: esos precios son ficticios y se mezclarian en la demo.
--
-- Revertir los precios, presentaciones y sucursales que este script creo:
--   npx tsx src/etl/qqp-api/revertir-ejecucion.ts <id de ejecuciones_ingesta con origen 'demo-final-mvp'>
-- (la reclasificacion de comercios y las cuentas demo se quitan a mano).
-- =====================================================================================================
BEGIN;

CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE OR REPLACE FUNCTION pg_temp.kn(t text) RETURNS text LANGUAGE sql STABLE AS
$$ SELECT lower(regexp_replace(trim(unaccent(coalesce(t, ''))), '\\s+', ' ', 'g')) $$;

-- ---------------------------------------------------------------- datos de entrada
CREATE TEMP TABLE _pres (clave text PRIMARY KEY, categoria text, producto text, marca text, descripcion text,
                         cantidad numeric, unidad text, unidad_nombre text) ON COMMIT DROP;
CREATE TEMP TABLE _tienda (clave text PRIMARY KEY, cadena text, nombre text, tipo text, subtipo text,
                           establecimiento text, direccion text, direccion_completa text,
                           lat float8, lng float8) ON COMMIT DROP;
CREATE TEMP TABLE _precio (clave_origen text PRIMARY KEY, pres text, tienda text, precio numeric(10,2), fecha date) ON COMMIT DROP;
""")
    w('INSERT INTO _pres VALUES')
    w(',\n'.join(f'  ({q(clave_pres(p))}, {q(p[0])}, {q(p[1])}, {q(p[2])}, {q(p[3])}, {js_num(p[4])}, {q(p[5])}, {q(NOMBRES_UNIDAD[p[5]])})'
                 for p in sorted(elegidas)) + ';\n')
    w('INSERT INTO _tienda VALUES')
    w(',\n'.join(f'  ({q(sha(list(k))[:16])}, {q(v["cadena"])}, {q(v["nombre"])}, {q(v["tipo"])}, {q(v["subtipo"])}, '
                 f'{q(v["establecimiento"])}, {q(v["direccion"])}, {q(v["completa"])}, {v["lat"]}, {v["lng"]})'
                 for k, v in sorted(tiendas.items())) + ';\n')
    w('INSERT INTO _precio VALUES')
    filas = sorted(precios + historial, key=lambda x: (x[4], x[0]))
    w(',\n'.join(f'  ({q(c)}, {q(clave_pres(p))}, {q(sha(list(t))[:16])}, {js_num(pr)}, {q(f)})' for c, p, t, pr, f in filas)
      + '\nON CONFLICT (clave_origen) DO NOTHING;\n')

    w(f"""-- ---------------------------------------------------------------- 1. ciudad, fuentes y ejecucion
INSERT INTO ciudades (nombre, estado, centro)
SELECT 'Morelia', 'Michoacán', ST_SetSRID(ST_MakePoint({CENTRO[1]}, {CENTRO[0]}), 4326)::geography
WHERE NOT EXISTS (SELECT 1 FROM ciudades WHERE pg_temp.kn(nombre) = 'morelia');

-- Misma regla que el ETL (repositorio.ts) para encontrar la fuente de Profeco
INSERT INTO fuentes (nombre, tipo)
SELECT 'Profeco', 'profeco'
WHERE NOT EXISTS (SELECT 1 FROM fuentes WHERE lower(trim(nombre)) IN ('profeco', 'profeco qqp') AND lower(trim(tipo)) = 'profeco');

INSERT INTO fuentes (nombre, tipo)
SELECT 'Reporte comunitario', 'comunidad'
WHERE NOT EXISTS (SELECT 1 FROM fuentes WHERE tipo = 'comunidad');

INSERT INTO ejecuciones_ingesta (tipo, origen, estado, fin, detalle)
SELECT 'manual', 'demo-final-mvp', 'completada', now(),
       jsonb_build_object('generado', {q(ahora)}, 'precios', {len(precios)}, 'historial', {len(historial)})
WHERE NOT EXISTS (SELECT 1 FROM ejecuciones_ingesta WHERE origen = 'demo-final-mvp');

CREATE TEMP TABLE _ref ON COMMIT DROP AS
SELECT (SELECT id FROM ejecuciones_ingesta WHERE origen = 'demo-final-mvp' ORDER BY id LIMIT 1) AS ejecucion_id,
       (SELECT id FROM fuentes WHERE lower(trim(nombre)) IN ('profeco', 'profeco qqp') AND lower(trim(tipo)) = 'profeco' ORDER BY id LIMIT 1) AS fuente_id,
       (SELECT id FROM ciudades WHERE pg_temp.kn(nombre) = 'morelia' ORDER BY id LIMIT 1) AS ciudad_id;

-- ---------------------------------------------------------------- 2. catalogo
INSERT INTO categorias (nombre)
SELECT DISTINCT p.categoria FROM _pres p
WHERE NOT EXISTS (SELECT 1 FROM categorias c WHERE pg_temp.kn(c.nombre) = pg_temp.kn(p.categoria));

INSERT INTO marcas (nombre)
SELECT DISTINCT p.marca FROM _pres p
WHERE NOT EXISTS (SELECT 1 FROM marcas m WHERE pg_temp.kn(m.nombre) = pg_temp.kn(p.marca));

INSERT INTO unidades (nombre, abreviatura)
SELECT DISTINCT p.unidad_nombre, p.unidad FROM _pres p
WHERE NOT EXISTS (SELECT 1 FROM unidades u WHERE lower(trim(u.abreviatura)) = p.unidad);

INSERT INTO productos (nombre, categoria_id)
SELECT DISTINCT ON (pg_temp.kn(p.producto)) p.producto,
       (SELECT min(c.id) FROM categorias c WHERE pg_temp.kn(c.nombre) = pg_temp.kn(p.categoria))
FROM _pres p
WHERE NOT EXISTS (SELECT 1 FROM productos x WHERE pg_temp.kn(x.nombre) = pg_temp.kn(p.producto));

-- Presentacion existente = mismo producto, marca y contenido (kg/L se comparan como g/ml); se prefiere la que
-- tiene la misma descripcion y, si no hay, una sin descripcion.
CREATE TEMP TABLE _pres_id ON COMMIT DROP AS
SELECT DISTINCT ON (p.clave) p.clave, pr.id AS presentacion_id
FROM _pres p
JOIN productos prod ON pg_temp.kn(prod.nombre) = pg_temp.kn(p.producto)
JOIN presentaciones pr ON pr.producto_id = prod.id
JOIN marcas m ON m.id = pr.marca_id AND pg_temp.kn(m.nombre) = pg_temp.kn(p.marca)
JOIN unidades u ON u.id = pr.unidad_id
WHERE pr.cantidad * CASE lower(trim(u.abreviatura)) WHEN 'kg' THEN 1000 WHEN 'l' THEN 1000 ELSE 1 END = p.cantidad
  AND CASE lower(trim(u.abreviatura)) WHEN 'kg' THEN 'g' WHEN 'l' THEN 'ml' ELSE lower(trim(u.abreviatura)) END = p.unidad
  AND (pg_temp.kn(pr.descripcion) = pg_temp.kn(p.descripcion) OR coalesce(trim(pr.descripcion), '') = '')
ORDER BY p.clave, (pg_temp.kn(pr.descripcion) = pg_temp.kn(p.descripcion)) DESC, pr.id;

WITH nuevas AS (
  INSERT INTO presentaciones (producto_id, marca_id, cantidad, unidad_id, descripcion, creada_por_ejecucion)
  SELECT (SELECT min(id) FROM productos x WHERE pg_temp.kn(x.nombre) = pg_temp.kn(p.producto)),
         (SELECT min(id) FROM marcas m WHERE pg_temp.kn(m.nombre) = pg_temp.kn(p.marca)),
         p.cantidad,
         (SELECT min(id) FROM unidades u WHERE lower(trim(u.abreviatura)) = p.unidad),
         p.descripcion, (SELECT ejecucion_id FROM _ref)
  FROM _pres p WHERE p.clave NOT IN (SELECT clave FROM _pres_id)
  RETURNING id, producto_id, marca_id, cantidad, descripcion
)
INSERT INTO _pres_id
SELECT p.clave, n.id FROM nuevas n
JOIN _pres p ON p.cantidad = n.cantidad AND p.descripcion = n.descripcion
 AND n.producto_id = (SELECT min(id) FROM productos x WHERE pg_temp.kn(x.nombre) = pg_temp.kn(p.producto))
 AND n.marca_id = (SELECT min(id) FROM marcas m WHERE pg_temp.kn(m.nombre) = pg_temp.kn(p.marca));

-- ---------------------------------------------------------------- 3. comercios
INSERT INTO comercios (nombre, tipo, subtipo)
SELECT DISTINCT ON (pg_temp.kn(t.cadena)) t.nombre, t.tipo, t.subtipo FROM _tienda t
WHERE NOT EXISTS (SELECT 1 FROM comercios c WHERE pg_temp.kn(c.nombre) = pg_temp.kn(t.cadena));

-- El ETL busca el comercio por nombre normalizado, asi que cambiar mayusculas/acentos no lo rompe.
UPDATE comercios c SET nombre = t.nombre, tipo = t.tipo, subtipo = t.subtipo
FROM (SELECT DISTINCT cadena, nombre, tipo, subtipo FROM _tienda) t
WHERE pg_temp.kn(c.nombre) = pg_temp.kn(t.cadena);

CREATE TEMP TABLE _com ON COMMIT DROP AS
SELECT t.clave, (SELECT min(c.id) FROM comercios c WHERE pg_temp.kn(c.nombre) = pg_temp.kn(t.cadena)) AS comercio_id
FROM _tienda t;

-- ---------------------------------------------------------------- 4. sucursales
-- Existente = mismo comercio y su direccion empieza con la direccion de Profeco (el ETL guarda direccion + colonia + cp).
CREATE TEMP TABLE _ubi ON COMMIT DROP AS
SELECT DISTINCT ON (t.clave) t.clave, u.id AS ubicacion_id
FROM _tienda t JOIN _com k ON k.clave = t.clave
JOIN ubicaciones_comercio u ON u.comercio_id = k.comercio_id AND u.estado_verificacion <> 'Rechazada'
 AND left(pg_temp.kn(u.direccion), length(pg_temp.kn(t.direccion))) = pg_temp.kn(t.direccion)
ORDER BY t.clave, (u.ubicacion IS NOT NULL) DESC, u.id;

UPDATE ubicaciones_comercio u
SET ubicacion = coalesce(u.ubicacion, ST_SetSRID(ST_MakePoint(t.lng, t.lat), 4326)::geography),
    estado_verificacion = 'Verificada',
    fecha_verificacion = coalesce(u.fecha_verificacion, now()),
    referencia = coalesce(u.referencia, t.establecimiento)
FROM _ubi x JOIN _tienda t ON t.clave = x.clave
WHERE u.id = x.ubicacion_id;

INSERT INTO ubicaciones_comercio (comercio_id, direccion, ubicacion, estado_verificacion, fecha_verificacion, referencia, creada_por_ejecucion)
SELECT k.comercio_id, t.direccion_completa, ST_SetSRID(ST_MakePoint(t.lng, t.lat), 4326)::geography,
       'Verificada', now(), t.establecimiento, (SELECT ejecucion_id FROM _ref)
FROM _tienda t JOIN _com k ON k.clave = t.clave
WHERE t.clave NOT IN (SELECT clave FROM _ubi);

INSERT INTO _ubi
SELECT t.clave, u.id FROM _tienda t JOIN _com k ON k.clave = t.clave
JOIN ubicaciones_comercio u ON u.comercio_id = k.comercio_id AND u.direccion = t.direccion_completa
 AND u.creada_por_ejecucion = (SELECT ejecucion_id FROM _ref)
WHERE t.clave NOT IN (SELECT clave FROM _ubi);

-- ---------------------------------------------------------------- 5. precios (vigentes + historial)
INSERT INTO precios (presentacion_id, comercio_id, ubicacion_id, fuente_id, usuario_id, precio, fecha_obtencion,
                     estado_verificacion, clave_origen, ejecucion_id)
SELECT pi.presentacion_id, k.comercio_id, ub.ubicacion_id, r.fuente_id, NULL, x.precio, x.fecha, 'Activo', x.clave_origen, r.ejecucion_id
FROM _precio x
JOIN _pres_id pi ON pi.clave = x.pres
JOIN _com k ON k.clave = x.tienda
JOIN _ubi ub ON ub.clave = x.tienda
CROSS JOIN _ref r
ON CONFLICT (clave_origen) DO NOTHING;

-- ---------------------------------------------------------------- 6. cuentas demo, canasta y alerta
-- Contrasena de las tres cuentas: la que se paso a generar_demo.py (hash bcrypt, el backend usa bcryptjs).
INSERT INTO usuarios (nombre, email, password_hash, rol, ciudad_id, radio_busqueda_km)
SELECT v.nombre, v.email, {q(args.hash_demo)}, 'usuario', (SELECT ciudad_id FROM _ref), {RADIO_DEMO_KM}
FROM (VALUES ('Demo A', 'demo.a@kesta.test'), ('Demo B', 'demo.b@kesta.test'), ('Demo C', 'demo.c@kesta.test')) v(nombre, email)
ON CONFLICT (email) DO NOTHING;

INSERT INTO canastas (usuario_id, nombre)
SELECT u.id, 'Despensa de la semana' FROM usuarios u
WHERE u.email = 'demo.a@kesta.test'
  AND NOT EXISTS (SELECT 1 FROM canastas c WHERE c.usuario_id = u.id AND c.nombre = 'Despensa de la semana');

INSERT INTO canasta_productos (canasta_id, presentacion_id, cantidad)
SELECT c.id, pi.presentacion_id, v.cantidad
FROM (VALUES {', '.join(f'({q(clave_pres(p))}, {c})' for p, c in canasta)}) v(pres, cantidad)
JOIN _pres_id pi ON pi.clave = v.pres
JOIN usuarios u ON u.email = 'demo.a@kesta.test'
JOIN canastas c ON c.usuario_id = u.id AND c.nombre = 'Despensa de la semana'
ON CONFLICT (canasta_id, presentacion_id) DO NOTHING;

-- Alerta de A: {p_alerta[1]} {p_alerta[2]} por debajo de ${objetivo:.2f} (minimo real hoy en {RADIO_DEMO_KM} km: ${min_alerta:.2f}).
-- No dispara al cargar; dispara cuando la comunidad publique un precio menor (tarea 5).
INSERT INTO alertas_precio (usuario_id, presentacion_id, precio_objetivo, centro, radio_km)
SELECT u.id, pi.presentacion_id, {objetivo}, ST_SetSRID(ST_MakePoint({CENTRO[1]}, {CENTRO[0]}), 4326)::geography, {RADIO_DEMO_KM}
FROM usuarios u JOIN _pres_id pi ON pi.clave = {q(clave_pres(p_alerta))}
WHERE u.email = 'demo.a@kesta.test'
  AND NOT EXISTS (SELECT 1 FROM alertas_precio a WHERE a.usuario_id = u.id AND a.presentacion_id = pi.presentacion_id);

-- ---------------------------------------------------------------- comprobacion (ver la salida antes del COMMIT)
SELECT c.tipo AS canal, count(DISTINCT u.id) AS sucursales_visibles, count(DISTINCT p.presentacion_id) AS presentaciones,
       count(*) AS precios
FROM precios p
JOIN comercios c ON c.id = p.comercio_id
JOIN ubicaciones_comercio u ON u.id = p.ubicacion_id
WHERE p.estado_verificacion = 'Activo'
  AND ST_DWithin(u.ubicacion, ST_SetSRID(ST_MakePoint({CENTRO[1]}, {CENTRO[0]}), 4326)::geography, {RADIO_DEMO_KM * 1000})
  AND ((c.tipo = 'Informal' AND u.estado_verificacion = 'Verificada') OR (c.tipo = 'Formal' AND u.estado_verificacion <> 'Rechazada'))
GROUP BY c.tipo ORDER BY c.tipo;

COMMIT;
""")
    with open(SALIDA, 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(L))
    print(f'\nescrito {os.path.relpath(SALIDA, BACKEND)}', file=sys.stderr)


if __name__ == '__main__':
    main()
