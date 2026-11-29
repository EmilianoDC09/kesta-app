import { Client } from 'pg';

/**
 * Conexion de las pruebas de integracion. Las pruebas BORRAN y vuelven a sembrar la base, asi que
 * nunca deben apuntar a la base de desarrollo:
 * - Si existe TEST_DATABASE_URL, se usa tal cual.
 * - Si no, se toma DATABASE_URL (usuario, contrasena, host y puerto del .env) y solo se cambia el
 *   nombre de la base por kesta_test. Asi `npm test` funciona sin definir otra variable.
 * - Si el nombre de la base no contiene "test", se detiene antes de tocar nada.
 */
export function urlDePruebas(env: NodeJS.ProcessEnv = process.env): string {
  let url: string;
  if (env.TEST_DATABASE_URL) {
    url = env.TEST_DATABASE_URL;
  } else if (env.DATABASE_URL) {
    const u = new URL(env.DATABASE_URL);
    u.pathname = '/kesta_test';
    url = u.toString();
  } else {
    url = 'postgres://postgres:postgres@localhost:5432/kesta_test';
  }
  const nombre = nombreDeBase(url);
  if (!/test/i.test(nombre)) {
    throw new Error(
      `Las pruebas borran todos los datos y la base "${nombre}" no parece de pruebas. ` +
        'Usa una base cuyo nombre contenga "test" en TEST_DATABASE_URL.',
    );
  }
  return url;
}

export function nombreDeBase(url: string): string {
  return decodeURIComponent(new URL(url).pathname.replace(/^\//, ''));
}

/** Para mensajes de error: la URL sin la contrasena. */
export function sinContrasena(url: string): string {
  const u = new URL(url);
  if (u.password) u.password = '***';
  return u.toString();
}

/**
 * globalSetup de Vitest: crea la base de pruebas si no existe (conectandose a la base "postgres"
 * del mismo servidor). Las extensiones postgis y unaccent las crea despues la migracion 001.
 *
 * Si no hay PostgreSQL (por ejemplo en CI, que solo corre `npm run test:unit`), solo avisa: las
 * pruebas unitarias no necesitan base y las de integracion fallaran con este mensaje a la vista.
 */
export default async function crearBaseDePruebas(): Promise<void> {
  const url = urlDePruebas();
  const nombre = nombreDeBase(url);
  const servidor = new URL(url);
  servidor.pathname = '/postgres';
  const cliente = new Client({ connectionString: servidor.toString() });
  try {
    await cliente.connect();
  } catch (e) {
    console.warn(
      `\n[pruebas] No se pudo conectar a PostgreSQL con ${sinContrasena(servidor.toString())}: ${(e as Error).message}\n` +
        '[pruebas] Las pruebas de integracion (tests/api.test.ts) van a fallar. Revisa usuario, contrasena y puerto\n' +
        '[pruebas] en DATABASE_URL del .env, o define TEST_DATABASE_URL.\n',
    );
    return;
  }
  try {
    const existe = await cliente.query('SELECT 1 FROM pg_database WHERE datname = $1', [nombre]);
    if (existe.rowCount === 0) {
      await cliente.query(`CREATE DATABASE "${nombre.replace(/"/g, '""')}"`);
      console.log(`Base de pruebas "${nombre}" creada.`);
    }
  } finally {
    await cliente.end();
  }
}
