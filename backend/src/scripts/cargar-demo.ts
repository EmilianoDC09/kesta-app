import fs from 'node:fs';
import path from 'node:path';
import { pool } from '../db';

/**
 * Carga db/demo/demo_final_mvp.sql (datos reales de Profeco para la demo final) en la base de DATABASE_URL.
 * No necesita psql: usa la misma conexion que el backend. El SQL es una sola transaccion e idempotente.
 *
 *   npm run db:demo             carga, salvo que la base tenga los datos ficticios de db/seed.sql
 *   npm run db:demo -- --forzar carga aunque los tenga (se mezclarian con los reales en la demo)
 */
async function cargarDemo() {
  const forzar = process.argv.includes('--forzar');
  const url = new URL(process.env.DATABASE_URL ?? 'postgres://localhost:5432/kesta_bd');
  console.log(`Base: ${url.hostname}:${url.port || 5432}${url.pathname}`);

  const client = await pool.connect();
  try {
    const tablas = await client.query(`SELECT to_regclass('public.precios') AS precios, to_regclass('public.ejecuciones_ingesta') AS ejecuciones`);
    if (!tablas.rows[0].precios || !tablas.rows[0].ejecuciones) {
      throw new Error('Faltan tablas. Corre primero las migraciones: npm run db:migrate');
    }
    const seed = await client.query(
      `SELECT (SELECT count(*) FROM fuentes WHERE nombre ILIKE 'Scraper %')::int AS fuentes,
              (SELECT count(*) FROM usuarios WHERE email IN ('maria@kesta.test', 'carlos@kesta.test', 'ana@kesta.test'))::int AS usuarios`,
    );
    const s = seed.rows[0];
    if ((s.fuentes > 0 || s.usuarios > 0) && !forzar) {
      throw new Error(
        'Esta base tiene datos de db/seed.sql (fuentes "Scraper ..." o usuarios de prueba). Esos precios son ficticios y se ' +
          'mezclarian con los reales en la demo. Usa una base sin seed o, si es solo para probar, npm run db:demo -- --forzar',
      );
    }

    const sql = fs.readFileSync(path.resolve(__dirname, '../../db/demo/demo_final_mvp.sql'), 'utf8');
    const resultados = await client.query(sql);
    const lista = Array.isArray(resultados) ? resultados : [resultados];
    const resumen = [...lista].reverse().find((r) => r.command === 'SELECT' && r.rows.length);
    console.log('Datos de la demo cargados. Precios activos a 5 km del centro de Morelia:');
    if (resumen) console.table(resumen.rows);
  } finally {
    client.release();
  }
}

cargarDemo()
  .then(() => pool.end())
  .catch(async (e) => {
    console.error(`No se cargo nada: ${(e as Error).message}`);
    await pool.end();
    process.exit(1);
  });
