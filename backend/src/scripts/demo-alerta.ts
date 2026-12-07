import { pool, query, queryOne } from '../db';
import { evaluarAlertas } from '../services/alertas';
import { estadoPush } from '../services/push';
import { estaDesactualizado, preciosVigentesCercanos } from '../services/precios';

/**
 * Herramienta del equipo para la tarea 5 (notificacion de bajada de precio).
 * El usuario ya crea sus alertas desde la app (boton "Avisarme si baja" en la comparacion). Este script queda
 * para preparar y ensayar la demostracion sin pasar por la app.
 *
 *   npm run demo:alerta -- buscar --texto huevo [--radio 5] [--lat 19.69 --lng -101.21]
 *       Presentaciones que coinciden y su precio vigente mas bajo en esa zona (por defecto, el centro de Morelia).
 *   npm run demo:alerta -- comercios --presentacion 24 [--radio 5] [--lat 19.69 --lng -101.21]
 *       Todos los comercios de la zona con precio vigente de esa presentacion (ubicacion = id para reportar o publicar).
 *   npm run demo:alerta -- ubicaciones [--radio 5] [--lat 19.69 --lng -101.21]
 *       Todos los comercios de la zona donde un precio publicado puede cumplir una alerta, tengan o no precios.
 *   npm run demo:alerta -- crear --correo demo.a@kesta.test --presentacion 12 --objetivo 38.5 [--radio 5] [--lat 19.7027 --lng -101.1923]
 *       Crea (o reemplaza) la alerta del usuario para esa presentacion.
 *   npm run demo:alerta -- listar --correo demo.a@kesta.test
 *       Alertas del usuario, sus dispositivos registrados y sus ultimas notificaciones.
 *   npm run demo:alerta -- publicar --presentacion 12 --ubicacion 34 --precio 35.9
 *       SOLO PARA ENSAYAR: publica un precio de comunidad ya verificado (se salta la verificacion) y evalua las alertas.
 *       En la demo, el precio debe llegar por el flujo real: reporte en la app + confirmaciones o moderacion.
 *   npm run demo:alerta -- limpiar
 *       Retira (marca como Rechazado) los precios de ensayo que metio "publicar". No borra nada: el historial queda.
 */

const CENTRO_MORELIA = { lat: 19.7027, lng: -101.1923 };

function opcion(nombre: string): string | undefined {
  const i = process.argv.indexOf(`--${nombre}`);
  return i >= 0 ? process.argv[i + 1] : undefined;
}
function requerida(nombre: string): string {
  const v = opcion(nombre);
  if (v === undefined) throw new Error(`Falta --${nombre}`);
  return v;
}
function numero(nombre: string, def?: number): number {
  const v = opcion(nombre);
  if (v === undefined) {
    if (def === undefined) throw new Error(`Falta --${nombre}`);
    return def;
  }
  const n = Number(v);
  if (!Number.isFinite(n)) throw new Error(`--${nombre} debe ser un numero`);
  return n;
}

async function usuarioPorCorreo(correo: string) {
  const u = await queryOne<{ id: number; nombre: string }>('SELECT id, nombre FROM usuarios WHERE email = $1', [correo.trim().toLowerCase()]);
  if (!u) throw new Error(`No existe un usuario con el correo ${correo}`);
  return u;
}

async function buscar() {
  const texto = requerida('texto');
  const pres = await query<{ id: number; nombre: string }>(
    `SELECT pres.id, concat_ws(' ', pr.nombre, m.nombre, rtrim(to_char(pres.cantidad, 'FM999999990.##'), '.') || ' ' || u.abreviatura) AS nombre
     FROM presentaciones pres JOIN productos pr ON pr.id = pres.producto_id
     LEFT JOIN marcas m ON m.id = pres.marca_id LEFT JOIN unidades u ON u.id = pres.unidad_id
     WHERE pr.nombre ILIKE $1 OR m.nombre ILIKE $1 ORDER BY pr.nombre, pres.id LIMIT 30`,
    [`%${texto}%`],
  );
  if (pres.length === 0) return console.log('Sin coincidencias.');
  const zona = { lat: numero('lat', CENTRO_MORELIA.lat), lng: numero('lng', CENTRO_MORELIA.lng), radioKm: numero('radio', 5) };
  const precios = (await preciosVigentesCercanos({ presentacionIds: pres.map((p) => p.id), ...zona }))
    .filter((p) => !estaDesactualizado(p.fuente, p.fecha_obtencion));
  console.table(
    pres.map((p) => {
      const mejor = precios.find((x) => x.presentacion_id === p.id); // vienen ordenados por precio
      return {
        presentacion: p.id,
        nombre: p.nombre,
        precioMasBajo: mejor?.precio ?? '-',
        comercio: mejor?.comercio ?? '-',
        ubicacion: mejor?.ubicacion_id ?? '-',
        km: mejor ? Number(mejor.distancia_km.toFixed(1)) : '-',
      };
    }),
  );
}

async function comercios() {
  const presentacionId = numero('presentacion');
  const zona = { lat: numero('lat', CENTRO_MORELIA.lat), lng: numero('lng', CENTRO_MORELIA.lng), radioKm: numero('radio', 5) };
  const precios = (await preciosVigentesCercanos({ presentacionIds: [presentacionId], ...zona }))
    .filter((p) => !estaDesactualizado(p.fuente, p.fecha_obtencion));
  if (precios.length === 0) return console.log(`Ningun comercio con precio vigente de la presentacion ${presentacionId} a ${zona.radioKm} km de (${zona.lat}, ${zona.lng}).`);
  console.table(precios.map((p) => ({ ubicacion: p.ubicacion_id, comercio: p.comercio, canal: p.canal, precio: p.precio, fuente: p.fuente, km: Number(p.distancia_km.toFixed(2)), direccion: p.direccion ?? '-' })));
}

async function ubicaciones() {
  const lat = numero('lat', CENTRO_MORELIA.lat);
  const lng = numero('lng', CENTRO_MORELIA.lng);
  const radio = numero('radio', 5);
  // Mismas reglas de visibilidad que preciosVigentesCercanos: informales solo verificados, formales no rechazados.
  const filas = await query(
    `SELECT u.id AS ubicacion, c.nombre AS comercio, c.tipo AS canal,
            round((ST_Distance(u.ubicacion, ST_SetSRID(ST_MakePoint($2, $1), 4326)::geography) / 1000)::numeric, 2)::float8 AS km,
            coalesce(u.direccion, '-') AS direccion
     FROM ubicaciones_comercio u JOIN comercios c ON c.id = u.comercio_id
     WHERE ST_DWithin(u.ubicacion, ST_SetSRID(ST_MakePoint($2, $1), 4326)::geography, $3)
       AND ((c.tipo = 'Informal' AND u.estado_verificacion = 'Verificada') OR (c.tipo = 'Formal' AND u.estado_verificacion <> 'Rechazada'))
     ORDER BY km LIMIT 40`,
    [lat, lng, radio * 1000],
  );
  if (filas.length === 0) return console.log(`Ningun comercio a ${radio} km de (${lat}, ${lng}). Prueba con un --radio mayor.`);
  console.table(filas);
}

async function crear() {
  const u = await usuarioPorCorreo(requerida('correo'));
  const presentacionId = numero('presentacion');
  const objetivo = numero('objetivo');
  const radio = numero('radio', 5);
  const lat = numero('lat', CENTRO_MORELIA.lat);
  const lng = numero('lng', CENTRO_MORELIA.lng);
  if (!(objetivo > 0)) throw new Error('--objetivo debe ser mayor que 0');
  const pres = await queryOne<{ nombre: string }>(
    `SELECT concat_ws(' ', pr.nombre, m.nombre, rtrim(to_char(pres.cantidad, 'FM999999990.##'), '.') || ' ' || u.abreviatura) AS nombre
     FROM presentaciones pres JOIN productos pr ON pr.id = pres.producto_id
     LEFT JOIN marcas m ON m.id = pres.marca_id LEFT JOIN unidades u ON u.id = pres.unidad_id WHERE pres.id = $1`,
    [presentacionId],
  );
  if (!pres) throw new Error(`No existe la presentacion ${presentacionId}`);

  // Reemplaza la alerta anterior del mismo usuario y presentacion: asi se puede repetir el ensayo sin duplicar avisos.
  await query('DELETE FROM alertas_precio WHERE usuario_id = $1 AND presentacion_id = $2', [u.id, presentacionId]);
  const a = await queryOne<{ id: number }>(
    `INSERT INTO alertas_precio (usuario_id, presentacion_id, precio_objetivo, centro, radio_km)
     VALUES ($1, $2, $3, ST_SetSRID(ST_MakePoint($5, $4), 4326)::geography, $6) RETURNING id`,
    [u.id, presentacionId, objetivo, lat, lng, radio],
  );
  console.log(`Alerta ${a!.id} creada para ${u.nombre}: presentacion ${presentacionId} (${pres.nombre}), avisar a $${objetivo.toFixed(2)} o menos, ${radio} km alrededor de (${lat}, ${lng}).`);

  const actual = (await preciosVigentesCercanos({ presentacionIds: [presentacionId], lat, lng, radioKm: radio }))
    .filter((p) => !estaDesactualizado(p.fuente, p.fecha_obtencion))[0];
  if (actual && actual.precio <= objetivo) {
    console.warn(
      `AVISO: ya hay un precio de $${actual.precio.toFixed(2)} (${actual.comercio}) que cumple la alerta. ` +
        'La siguiente evaluacion notificara de inmediato; para la demo conviene un objetivo por debajo del precio actual.',
    );
  } else if (actual) {
    console.log(`Precio vigente mas bajo: $${actual.precio.toFixed(2)} en ${actual.comercio}. Publica uno menor o igual a $${objetivo.toFixed(2)} para disparar el aviso.`);
  } else {
    console.warn(
      `AVISO: no hay ningun precio vigente de esta presentacion a ${radio} km de ese punto. El aviso solo llegara si se publica ` +
        'un precio en un comercio dentro de ese radio. Revisa cuales hay con: npm run demo:alerta -- comercios --presentacion ' +
        `${presentacionId} --lat ${lat} --lng ${lng} --radio ${radio}`,
    );
  }
  console.log('Crear la alerta no envia nada: el aviso sale cuando se PUBLICA un precio que la cumple.');
}

async function listar() {
  const u = await usuarioPorCorreo(requerida('correo'));
  console.log(`Usuario ${u.id} (${u.nombre}). Push: ${estadoPush()}`);
  console.log('Alertas:');
  console.table(
    await query(
      `SELECT a.id, a.presentacion_id AS presentacion, a.precio_objetivo AS objetivo, a.radio_km AS radio, a.activa,
              a.ultimo_precio_notificado AS "ultimoNotificado"
       FROM alertas_precio a WHERE a.usuario_id = $1 ORDER BY a.id`,
      [u.id],
    ),
  );
  console.log('Dispositivos registrados (si cerraste sesion en la app, aqui no debe aparecer el telefono):');
  console.table(await query('SELECT id, plataforma, left(fcm_token, 16) || \'...\' AS token, creado_en FROM dispositivos WHERE usuario_id = $1', [u.id]));
  console.log('Ultimas notificaciones:');
  console.table(await query('SELECT id, titulo, cuerpo, fecha_envio FROM notificaciones WHERE usuario_id = $1 ORDER BY id DESC LIMIT 5', [u.id]));
}

async function publicar() {
  const presentacionId = numero('presentacion');
  const ubicacionId = numero('ubicacion');
  const precio = numero('precio');
  const ub = await queryOne<{ comercio_id: number }>('SELECT comercio_id FROM ubicaciones_comercio WHERE id = $1', [ubicacionId]);
  if (!ub) throw new Error(`No existe la ubicacion ${ubicacionId}`);
  const fuente = await queryOne<{ id: number }>(`SELECT id FROM fuentes WHERE tipo = 'comunidad' ORDER BY id LIMIT 1`);
  if (!fuente) throw new Error('Falta una fuente de tipo comunidad en la tabla fuentes');
  await query(
    `INSERT INTO precios (presentacion_id, comercio_id, ubicacion_id, fuente_id, precio, fecha_obtencion, estado_verificacion)
     VALUES ($1, $2, $3, $4, $5, now(), 'Activo')`,
    [presentacionId, ub.comercio_id, ubicacionId, fuente.id, precio],
  );
  const ultima = (await queryOne<{ id: number }>('SELECT coalesce(max(id), 0)::int AS id FROM notificaciones'))!.id;
  const inicio = Date.now();
  const r = await evaluarAlertas([presentacionId]);
  console.log(`Precio publicado. Alertas evaluadas: ${r.alertasEvaluadas}, notificaciones: ${r.notificacionesEnviadas} (${Date.now() - inicio} ms). Push: ${estadoPush()}`);

  // A quien le llego: dueno de cada alerta que se cumplio. "telefonos" = dispositivos que tiene registrados AHORA
  // (si FCM rechazo un token, el backend ya lo borro y no aparece aqui).
  const destinatarios = await query(
    `SELECT n.alerta_id AS alerta, u.email AS usuario, n.cuerpo,
            (SELECT count(*)::int FROM dispositivos d WHERE d.usuario_id = u.id) AS telefonos
     FROM notificaciones n JOIN usuarios u ON u.id = n.usuario_id
     WHERE n.id > $1 ORDER BY n.id`,
    [ultima],
  );
  if (destinatarios.length) {
    console.table(destinatarios);
    if (destinatarios.some((d) => d.telefonos === 0)) {
      console.warn('AVISO: un usuario con 0 telefonos no recibe push (sin sesion en la app, o FCM rechazo su token).');
    }
  }
}

async function limpiar() {
  // "publicar" inserta precios de comunidad SIN usuario; un reporte real desde la app siempre trae usuario_id.
  const r = await query<{ id: number; presentacion_id: number; ubicacion_id: number; precio: number }>(
    `UPDATE precios p SET estado_verificacion = 'Rechazado'
     FROM fuentes f
     WHERE f.id = p.fuente_id AND f.tipo = 'comunidad' AND p.usuario_id IS NULL AND p.estado_verificacion = 'Activo'
     RETURNING p.id, p.presentacion_id, p.ubicacion_id, p.precio`,
  );
  if (r.length === 0) return console.log('No hay precios de ensayo activos.');
  console.log(`Retirados ${r.length} precio(s) de ensayo:`);
  console.table(r);
}

const comandos: Record<string, () => Promise<void>> = { buscar, comercios, ubicaciones, crear, listar, publicar, limpiar };

async function main() {
  const cmd = process.argv[2];
  const fn = cmd ? comandos[cmd] : undefined;
  if (!fn) throw new Error(`Uso: npm run demo:alerta -- <${Object.keys(comandos).join('|')}> [opciones]  (ver src/scripts/demo-alerta.ts)`);
  await fn();
}

main()
  .catch((e) => {
    console.error(e instanceof Error ? e.message : e);
    process.exitCode = 1;
  })
  .finally(() => pool.end());
