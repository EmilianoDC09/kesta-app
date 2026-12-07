import fs from 'node:fs';
import jwt from 'jsonwebtoken';
import { config } from '../config';

/**
 * Verifica la configuracion de FCM del backend SIN enviar ninguna notificacion (validate_only).
 *   npm run fcm:probar
 * Con un token de dispositivo falso, la respuesta esperada de FCM es 400 "registration token":
 * eso confirma que la cuenta de servicio es valida y que la API de FCM v1 esta habilitada.
 */
async function main() {
  const raw = config.fcmServiceAccount.trim();
  if (!raw) throw new Error('FCM_SERVICE_ACCOUNT esta vacio en .env');
  const c = JSON.parse(raw.startsWith('{') ? raw : fs.readFileSync(raw, 'utf8'));
  console.log(`1/3 Cuenta de servicio leida: ${c.client_email} (proyecto ${c.project_id})`);

  const ahora = Math.floor(Date.now() / 1000);
  const assertion = jwt.sign(
    { iss: c.client_email, scope: 'https://www.googleapis.com/auth/firebase.messaging', aud: 'https://oauth2.googleapis.com/token', iat: ahora, exp: ahora + 3600 },
    c.private_key,
    { algorithm: 'RS256' },
  );
  const t = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion }),
  });
  if (!t.ok) throw new Error(`2/3 Google rechazo la cuenta de servicio (${t.status}): ${await t.text()}`);
  const { access_token } = (await t.json()) as { access_token: string };
  console.log('2/3 Google acepto la cuenta de servicio');

  const r = await fetch(`https://fcm.googleapis.com/v1/projects/${c.project_id}/messages:send`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${access_token}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({ validate_only: true, message: { token: 'token-falso-de-prueba', data: { prueba: '1' } } }),
  });
  const cuerpo = await r.text();
  if (r.status === 400 && /registration token/i.test(cuerpo)) {
    console.log('3/3 FCM respondio como se esperaba: la configuracion del backend esta lista');
  } else if (r.status === 403) {
    throw new Error(`3/3 FCM nego el acceso (403). Revisa que "Firebase Cloud Messaging API (V1)" este habilitada en el proyecto: ${cuerpo}`);
  } else {
    throw new Error(`3/3 Respuesta inesperada de FCM (${r.status}): ${cuerpo}`);
  }
}

main().catch((e) => {
  console.error(e instanceof Error ? e.message : e);
  process.exitCode = 1;
});
