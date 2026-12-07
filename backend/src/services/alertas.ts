import { query } from '../db';
import { enviarPush } from './push';
import { estaDesactualizado, preciosVigentesCercanos } from './precios';

export interface ResumenEvaluacion {
  alertasEvaluadas: number;
  notificacionesEnviadas: number;
}

/** Que alertas revisar. Sin filtro: todas las activas (carga diaria de Profeco o evaluacion manual del admin). */
export interface FiltroAlertas {
  /** Las alertas de estas presentaciones (se publico un precio de ellas). */
  presentacionIds?: number[];
  /** Solo estas alertas (el usuario la acaba de crear o rearmar). */
  alertaIds?: number[];
}

const pesos = (n: number) => `$${n.toFixed(2)}`;
const km = (n: number) => (Math.round(n * 10) / 10).toFixed(1);

/**
 * Compara los precios vigentes con las alertas activas y notifica las que se cumplen.
 * - Se notifica una sola vez por precio: ultimo_precio_notificado evita repetir hasta que el precio
 *   baje mas o la alerta se "rearme" (el precio vuelve a quedar por encima del objetivo).
 * - Se ignoran precios desactualizados y reportes aun pendientes de verificar.
 *
 * Acepta el formato anterior (lista de presentaciones) para no romper a quien ya lo llama.
 */
export async function evaluarAlertas(filtro?: number[] | FiltroAlertas): Promise<ResumenEvaluacion> {
  const f: FiltroAlertas = Array.isArray(filtro) ? { presentacionIds: filtro } : (filtro ?? {});
  const condiciones = ['a.activa'];
  const params: unknown[] = [];
  if (f.presentacionIds?.length) {
    params.push(f.presentacionIds);
    condiciones.push(`a.presentacion_id = ANY($${params.length}::int[])`);
  }
  if (f.alertaIds?.length) {
    params.push(f.alertaIds);
    condiciones.push(`a.id = ANY($${params.length}::int[])`);
  }

  const alertas = await query<{
    id: number; usuario_id: number; presentacion_id: number; precio_objetivo: number; radio_km: number;
    lat: number; lng: number; ultimo_precio_notificado: number | null; producto: string;
  }>(
    `SELECT a.id, a.usuario_id, a.presentacion_id, a.precio_objetivo, a.radio_km, a.ultimo_precio_notificado,
            ST_Y(a.centro::geometry) AS lat, ST_X(a.centro::geometry) AS lng,
            -- "Huevo Bachoco 1 kg": con la marca y el tamano el usuario sabe de que presentacion se trata
            concat_ws(' ', pr.nombre, m.nombre, rtrim(to_char(pres.cantidad, 'FM999999990.##'), '.') || ' ' || u.abreviatura) AS producto
     FROM alertas_precio a
     JOIN presentaciones pres ON pres.id = a.presentacion_id
     JOIN productos pr ON pr.id = pres.producto_id
     LEFT JOIN marcas m ON m.id = pres.marca_id
     LEFT JOIN unidades u ON u.id = pres.unidad_id
     WHERE ${condiciones.join(' AND ')}`,
    params,
  );

  let enviadas = 0;
  for (const a of alertas) {
    const precios = (await preciosVigentesCercanos({ presentacionIds: [a.presentacion_id], lat: a.lat, lng: a.lng, radioKm: a.radio_km }))
      .filter((p) => !estaDesactualizado(p.fuente, p.fecha_obtencion));
    const mejor = precios[0]; // ya vienen ordenados por precio
    if (!mejor || mejor.precio > a.precio_objetivo) {
      if (a.ultimo_precio_notificado !== null) await query('UPDATE alertas_precio SET ultimo_precio_notificado = NULL WHERE id = $1', [a.id]);
      continue;
    }
    if (a.ultimo_precio_notificado !== null && mejor.precio >= a.ultimo_precio_notificado) continue;

    // UPDATE condicional: si dos evaluaciones corren a la vez (dos precios aprobados seguidos), solo una notifica.
    const ganada = await query(
      `UPDATE alertas_precio SET ultimo_precio_notificado = $2
       WHERE id = $1 AND (ultimo_precio_notificado IS NULL OR ultimo_precio_notificado > $2) RETURNING id`,
      [a.id, mejor.precio],
    );
    if (ganada.length === 0) continue;

    const titulo = `Bajó el precio: ${a.producto}`;
    const cuerpo = `Ahora a ${pesos(mejor.precio)} en ${mejor.comercio} (a ${km(mejor.distancia_km)} km). Tu precio objetivo: ${pesos(a.precio_objetivo)}.`;
    const [notificacion] = await query<{ id: number }>(
      'INSERT INTO notificaciones (usuario_id, alerta_id, presentacion_id, titulo, cuerpo) VALUES ($1, $2, $3, $4, $5) RETURNING id',
      [a.usuario_id, a.id, a.presentacion_id, titulo, cuerpo],
    );

    const disp = await query<{ fcm_token: string }>('SELECT fcm_token FROM dispositivos WHERE usuario_id = $1', [a.usuario_id]);
    if (disp.length) {
      try {
        const r = await enviarPush(disp.map((d) => d.fcm_token), titulo, cuerpo, {
          tipo: 'alerta_precio',
          // La app compara usuarioId con la sesion guardada: si no coincide (o no hay sesion), no muestra el aviso.
          usuarioId: String(a.usuario_id),
          alertaId: String(a.id),
          // Al tocar el aviso, la app abre la campana y lo marca como leido.
          notificacionId: String(notificacion.id),
          presentacionId: String(a.presentacion_id),
          precio: mejor.precio.toFixed(2),
        });
        if (r.tokensInvalidos.length) await query('DELETE FROM dispositivos WHERE fcm_token = ANY($1::text[])', [r.tokensInvalidos]);
      } catch (e) {
        console.error('Fallo el envio push (la notificacion quedo registrada)', e);
      }
    }
    enviadas++;
  }
  return { alertasEvaluadas: alertas.length, notificacionesEnviadas: enviadas };
}

/** Se llama despues de publicar precios nuevos. Nunca debe romper la peticion que lo origino. */
export function evaluarAlertasEnSegundoPlano(presentacionIds: number[]) {
  evaluarAlertas({ presentacionIds }).catch((e) => console.error('Error evaluando alertas', e));
}

/**
 * El usuario acaba de crear o rearmar una alerta: si un precio vigente ya la cumple, se le avisa en ese
 * momento en lugar de esperar al siguiente precio publicado. Devuelve true si se genero un aviso.
 * Un fallo aqui no invalida la alerta: queda guardada y se evaluara con el siguiente precio.
 */
export async function evaluarAlertaRecienConfigurada(alertaId: number): Promise<boolean> {
  try {
    return (await evaluarAlertas({ alertaIds: [alertaId] })).notificacionesEnviadas > 0;
  } catch (e) {
    console.error(`Error evaluando la alerta ${alertaId} recien configurada`, e);
    return false;
  }
}
