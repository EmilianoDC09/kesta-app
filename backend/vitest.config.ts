import 'dotenv/config';
import { defineConfig } from 'vitest/config';
import { urlDePruebas } from './tests/base-de-pruebas';

export default defineConfig({
  test: {
    // Crea kesta_test si no existe, con las credenciales del .env.
    globalSetup: ['./tests/base-de-pruebas.ts'],
    env: {
      // Mismas credenciales que DATABASE_URL del .env pero en la base kesta_test (ver tests/base-de-pruebas.ts).
      DATABASE_URL: urlDePruebas(),
      JWT_SECRET: 'secreto-de-pruebas',
      VERIFICACION_CONFIRMACIONES: '2',
      VERIFICACION_REFUTACIONES: '2',
      GOOGLE_MAPS_API_KEY: 'clave-de-pruebas',
    },
    fileParallelism: false,
    testTimeout: 20000,
    hookTimeout: 60000,
  },
});
