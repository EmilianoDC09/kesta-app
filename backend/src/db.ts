import { Pool, PoolClient, QueryResultRow } from 'pg';
import { config } from './config';

// La zona horaria va en el arranque de cada conexion (parametro "options"), no en un SET posterior: un
// pool.on('connect') no se puede esperar, y su query chocaba con la primera consulta de la ruta
// (DeprecationWarning "client is already executing a query").
export const pool = new Pool({ connectionString: config.databaseUrl, options: '-c TimeZone=UTC' });

// pg devuelve DECIMAL como string; los precios y cantidades de la API son numeros.
import { types } from 'pg';
types.setTypeParser(1700, (v) => parseFloat(v));
// TIMESTAMP sin zona: la base guarda UTC (CURRENT_TIMESTAMP en una sesion UTC); se serializa como ISO UTC.
types.setTypeParser(1114, (v) => new Date(v.replace(' ', 'T') + 'Z'));

export async function query<T extends QueryResultRow = any>(text: string, params: unknown[] = []): Promise<T[]> {
  const r = await pool.query<T>(text, params);
  return r.rows;
}

export async function queryOne<T extends QueryResultRow = any>(text: string, params: unknown[] = []): Promise<T | null> {
  const rows = await query<T>(text, params);
  return rows[0] ?? null;
}

export async function transaccion<T>(fn: (c: PoolClient) => Promise<T>): Promise<T> {
  const client = await pool.connect();
  try {
    await client.query('BEGIN');
    const out = await fn(client);
    await client.query('COMMIT');
    return out;
  } catch (e) {
    await client.query('ROLLBACK');
    throw e;
  } finally {
    client.release();
  }
}

