import { Router } from 'express';
import { z } from 'zod';
import { query, queryOne } from '../db';
import { AppError, conflicto, idParam, noEncontrado, parse } from '../errors';
import { requiereAuth, requiereRol } from '../middleware/auth';
import { envoltura, paginacionSchema, paginar } from '../pagination';
import { evaluarAlertaRecienConfigurada, evaluarAlertas } from '../services/alertas';

const MAX_ALERTAS = 30;

// ---- Dispositivos (ALE-01, ALE-02): se montan en /dispositivos
export const dispositivos = Router();
dispositivos.use(requiereAuth);

dispositivos.post('/', async (req, res) => {
  const b = parse(z.object({ plataforma: z.enum(['android', 'ios']), fcmToken: z.string().min(20).max(4096) }), req.body);
  // Si el token ya existia (otro usuario uso este telefono antes), pasa al usuario actual.
  const d = await queryOne(
    `INSERT INTO dispositivos (usuario_id, plataforma, fcm_token) VALUES ($1, $2, $3)
     ON CONFLICT (fcm_token) DO UPDATE SET usuario_id = EXCLUDED.usuario_id, plataforma = EXCLUDED.plataforma
     RETURNING id AS "dispositivoId", plataforma`,
    [req.usuario!.id, b.plataforma, b.fcmToken],
  );
  res.status(201).json(d);
});

dispositivos.delete('/:dispositivoId', async (req, res) => {
  const r = await query('DELETE FROM dispositivos WHERE id = $1 AND usuario_id = $2 RETURNING id', [idParam(req.params.dispositivoId, 'dispositivoId'), req.usuario!.id]);
  if (r.length === 0) throw noEncontrado('Dispositivo');
  res.status(204).end();
});

// ---- Alertas (ALE-03..06): se montan en /alertas
export const alertas = Router();
alertas.use(requiereAuth);

// LEFT JOIN: una presentacion sin marca o sin unidad (frecuente en la carga de Profeco) no debe desaparecer de la lista.
const SELECT_ALERTA = `
  SELECT a.id, a.presentacion_id AS "presentacionId",
         concat_ws(' ', pr.nombre, m.nombre, rtrim(to_char(pres.cantidad, 'FM999999990.##'), '.') || ' ' || u.abreviatura) AS producto,
         a.precio_objetivo AS "precioObjetivo",
         json_build_object('lat', ST_Y(a.centro::geometry), 'lng', ST_X(a.centro::geometry)) AS centro,
         a.radio_km AS "radioKm", a.activa, a.ultimo_precio_notificado AS "ultimoPrecioNotificado", a.fecha_creacion AS "fechaCreacion"
  FROM alertas_precio a JOIN presentaciones pres ON pres.id = a.presentacion_id
  JOIN productos pr ON pr.id = pres.producto_id
  LEFT JOIN marcas m ON m.id = pres.marca_id LEFT JOIN unidades u ON u.id = pres.unidad_id`;

const crearSchema = z.object({
  presentacionId: z.number().int().positive(),
  precioObjetivo: z.number().positive().max(100_000),
  centro: z.object({ lat: z.number().min(-90).max(90), lng: z.number().min(-180).max(180) }),
  radioKm: z.number().positive().max(50).default(5),
});

/**
 * Crea la alerta, o reemplaza la que el usuario ya tenia para esa presentacion (una por producto: tocar
 * "Avisarme" dos veces no debe generar dos avisos iguales). 201 si es nueva, 200 si se reemplazo.
 * Si un precio vigente ya cumple el objetivo, el aviso sale en este momento ("notificada": true).
 */
alertas.post('/', async (req, res) => {
  const b = parse(crearSchema, req.body);
  const uid = req.usuario!.id;
  if (!(await queryOne('SELECT 1 FROM presentaciones WHERE id = $1', [b.presentacionId]))) throw new AppError(422, 'validacion', 'presentacionId no existe');

  const previa = await queryOne<{ id: number }>(
    'SELECT id FROM alertas_precio WHERE usuario_id = $1 AND presentacion_id = $2 ORDER BY id LIMIT 1',
    [uid, b.presentacionId],
  );
  let id: number;
  if (previa) {
    await query(
      `UPDATE alertas_precio SET precio_objetivo = $2, centro = ST_SetSRID(ST_MakePoint($4, $3), 4326)::geography, radio_km = $5,
         activa = TRUE,
         -- Mismo objetivo y ya activa: no se rearma, para no repetir un aviso que el usuario ya recibio.
         ultimo_precio_notificado = CASE WHEN precio_objetivo <> $2 OR NOT activa THEN NULL ELSE ultimo_precio_notificado END
       WHERE id = $1`,
      [previa.id, b.precioObjetivo, b.centro.lat, b.centro.lng, b.radioKm],
    );
    id = previa.id;
  } else {
    const n = (await queryOne<{ n: number }>('SELECT count(*)::int AS n FROM alertas_precio WHERE usuario_id = $1', [uid]))!.n;
    if (n >= MAX_ALERTAS) throw conflicto(`Maximo ${MAX_ALERTAS} alertas por usuario`);
    const r = await queryOne<{ id: number }>(
      `INSERT INTO alertas_precio (usuario_id, presentacion_id, precio_objetivo, centro, radio_km)
       VALUES ($1, $2, $3, ST_SetSRID(ST_MakePoint($5, $4), 4326)::geography, $6) RETURNING id`,
      [uid, b.presentacionId, b.precioObjetivo, b.centro.lat, b.centro.lng, b.radioKm],
    );
    id = r!.id;
  }
  const notificada = await evaluarAlertaRecienConfigurada(id);
  res.status(previa ? 200 : 201).json({ ...(await queryOne(`${SELECT_ALERTA} WHERE a.id = $1`, [id])), notificada });
});

alertas.get('/', async (req, res) => {
  const f = parse(z.object({ activa: z.enum(['true', 'false']).transform((v) => v === 'true').optional() }), req.query);
  const params: unknown[] = [req.usuario!.id];
  let filtro = '';
  if (f.activa !== undefined) {
    params.push(f.activa);
    filtro = `AND a.activa = $2`;
  }
  res.json({ datos: await query(`${SELECT_ALERTA} WHERE a.usuario_id = $1 ${filtro} ORDER BY a.id DESC`, params) });
});

const modificarSchema = z.object({
  precioObjetivo: z.number().positive().max(100_000).optional(),
  radioKm: z.number().positive().max(50).optional(),
  activa: z.boolean().optional(),
});

alertas.put('/:alertaId', async (req, res) => {
  const id = idParam(req.params.alertaId, 'alertaId');
  const b = parse(modificarSchema, req.body);
  // Al cambiar el objetivo o reactivar, se rearma la alerta para que pueda volver a notificar.
  const r = await queryOne(
    `UPDATE alertas_precio SET precio_objetivo = COALESCE($3, precio_objetivo), radio_km = COALESCE($4, radio_km), activa = COALESCE($5, activa),
       ultimo_precio_notificado = CASE WHEN $3::numeric IS NOT NULL OR $5::boolean IS TRUE THEN NULL ELSE ultimo_precio_notificado END
     WHERE id = $1 AND usuario_id = $2 RETURNING id`,
    [id, req.usuario!.id, b.precioObjetivo ?? null, b.radioKm ?? null, b.activa ?? null],
  );
  if (!r) throw noEncontrado('Alerta');
  // Nuevo objetivo, otro radio o reactivada: puede cumplirse ya con un precio vigente.
  const cambioAlgo = b.precioObjetivo !== undefined || b.radioKm !== undefined || b.activa === true;
  const notificada = cambioAlgo ? await evaluarAlertaRecienConfigurada(id) : false;
  res.json({ ...(await queryOne(`${SELECT_ALERTA} WHERE a.id = $1`, [id])), notificada });
});

alertas.delete('/:alertaId', async (req, res) => {
  const r = await query('DELETE FROM alertas_precio WHERE id = $1 AND usuario_id = $2 RETURNING id', [idParam(req.params.alertaId, 'alertaId'), req.usuario!.id]);
  if (r.length === 0) throw noEncontrado('Alerta');
  res.status(204).end();
});

// ---- Notificaciones (ALE-07): se montan en /notificaciones
export const notificaciones = Router();
notificaciones.use(requiereAuth);

async function contarNoLeidas(usuarioId: number): Promise<number> {
  return (await queryOne<{ n: number }>('SELECT count(*)::int AS n FROM notificaciones WHERE usuario_id = $1 AND leida_en IS NULL', [usuarioId]))!.n;
}

notificaciones.get('/', async (req, res) => {
  const f = parse(paginacionSchema, req.query);
  const { limit, offset } = paginar(f);
  const rows = await query(
    `SELECT id, alerta_id AS "alertaId", presentacion_id AS "presentacionId", titulo, cuerpo, fecha_envio AS "fechaEnvio",
            leida_en IS NOT NULL AS leida, count(*) OVER() AS total
     FROM notificaciones WHERE usuario_id = $1 ORDER BY fecha_envio DESC, id DESC LIMIT $2 OFFSET $3`,
    [req.usuario!.id, limit, offset],
  );
  const total = rows[0] ? Number(rows[0].total) : 0;
  res.json({ ...envoltura(rows.map(({ total: _t, ...r }) => r), f, total), noLeidas: await contarNoLeidas(req.usuario!.id) });
});

// Contador de la campana del Inicio. Ligero: la app lo pide al volver al Inicio y al llegar un aviso.
notificaciones.get('/no-leidas', async (req, res) => {
  res.json({ noLeidas: await contarNoLeidas(req.usuario!.id) });
});

// Marca como leidos los avisos indicados, o todos si no se manda "ids" (al abrir la campana).
notificaciones.post('/leidas', async (req, res) => {
  const b = parse(z.object({ ids: z.array(z.number().int().positive()).max(200).optional() }), req.body ?? {});
  const params: unknown[] = [req.usuario!.id];
  let filtro = '';
  if (b.ids?.length) {
    params.push(b.ids);
    filtro = 'AND id = ANY($2::int[])';
  }
  await query(`UPDATE notificaciones SET leida_en = CURRENT_TIMESTAMP WHERE usuario_id = $1 AND leida_en IS NULL ${filtro}`, params);
  res.json({ noLeidas: await contarNoLeidas(req.usuario!.id) });
});

// ---- ALE-08: se monta en /admin/alertas
export const adminAlertas = Router();
adminAlertas.use(requiereAuth, requiereRol('admin'));
adminAlertas.post('/evaluar', async (req, res) => {
  const b = parse(z.object({ presentacionIds: z.array(z.number().int().positive()).max(200).optional() }), req.body ?? {});
  res.json(await evaluarAlertas(b.presentacionIds));
});
