import fs from 'node:fs';
import jwt from 'jsonwebtoken';
import { config } from '../config';

/**
 * Envio por FCM HTTP v1. Si FCM_SERVICE_ACCOUNT no esta configurado, solo se registra en consola
 * (la notificacion igual queda guardada en la tabla notificaciones).
 *
 * Se envian mensajes SOLO de datos (sin bloque "notification") con prioridad alta:
 * - La app construye la notificacion en KestaMessagingService, tambien con la app cerrada o en segundo plano.
 * - Asi la app puede descartar el aviso si en el telefono ya no hay sesion o la sesion es de otro usuario
 *   (si el servidor no alcanzo a borrar el dispositivo al cerrar sesion, el aviso no se muestra igual).
 * - iOS (APNs) no esta en el alcance del MVP: cuando entre, hay que agregar el bloque "apns" con alerta visible.
 */
interface CuentaServicio {
  project_id: string;
  client_email: string;
  private_key: string;
}

let cuenta: CuentaServicio | null | undefined;
let tokenCache: { valor: string; expira: number } | null = null;

function cargarCuenta(): CuentaServicio | null {
  if (cuenta !== undefined) return cuenta;
  const raw = config.fcmServiceAccount.trim();
  if (!raw) return (cuenta = null);
  try {
    cuenta = JSON.parse(raw.startsWith('{') ? raw : fs.readFileSync(raw, 'utf8'));
  } catch (e) {
    console.error('FCM_SERVICE_ACCOUNT invalido; las notificaciones push quedan deshabilitadas', e);
    cuenta = null;
  }
  return cuenta ?? null;
}

/** Solo pruebas: vuelve a leer FCM_SERVICE_ACCOUNT en el siguiente envio. */
export function reiniciarPushParaPruebas() {
  cuenta = undefined;
  tokenCache = null;
}

/** Para el log de arranque: indica si el servidor puede enviar push. */
export function estadoPush(): string {
  const c = cargarCuenta();
  return c ? `habilitado (proyecto Firebase ${c.project_id})` : 'deshabilitado (falta FCM_SERVICE_ACCOUNT)';
}

async function tokenOAuth(c: CuentaServicio): Promise<string> {
  if (tokenCache && tokenCache.expira > Date.now() + 60_000) return tokenCache.valor;
  const ahora = Math.floor(Date.now() / 1000);
  const assertion = jwt.sign(
    { iss: c.client_email, scope: 'https://www.googleapis.com/auth/firebase.messaging', aud: 'https://oauth2.googleapis.com/token', iat: ahora, exp: ahora + 3600 },
    c.private_key,
    { algorithm: 'RS256' },
  );
  const r = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion }),
  });
  if (!r.ok) throw new Error(`OAuth FCM fallo: ${r.status}`);
  const j: any = await r.json();
  tokenCache = { valor: j.access_token, expira: Date.now() + j.expires_in * 1000 };
  return tokenCache.valor;
}

/**
 * Decide si FCM rechazo el TOKEN (hay que borrar el dispositivo) o el MENSAJE (error nuestro: no se borra nada).
 * - 404 UNREGISTERED: la app se desinstalo o borro su token (por ejemplo, al cerrar sesion).
 * - 403 SENDER_ID_MISMATCH: el token es de otro proyecto de Firebase.
 * - 400 INVALID_ARGUMENT solo cuenta si el mensaje habla del token; si no, es un error de formato del payload.
 */
export function tokenRechazado(status: number, cuerpo: any): boolean {
  if (status === 404) return true;
  const detalles: any[] = cuerpo?.error?.details ?? [];
  const codigo = detalles.find((d) => d?.errorCode)?.errorCode as string | undefined;
  if (codigo === 'UNREGISTERED' || codigo === 'SENDER_ID_MISMATCH') return true;
  if (status === 400) return /registration token/i.test(String(cuerpo?.error?.message ?? ''));
  return false;
}

export interface ResultadoPush {
  enviados: number;
  tokensInvalidos: string[];
}

/** data: todos los valores deben ser texto (regla de FCM). La app lee "titulo" y "cuerpo" de aqui. */
export async function enviarPush(tokens: string[], titulo: string, cuerpo: string, data: Record<string, string> = {}): Promise<ResultadoPush> {
  const c = cargarCuenta();
  if (!c) {
    if (!config.esProduccion) console.log(`[push deshabilitado] ${tokens.length} dispositivo(s): ${titulo} - ${cuerpo}`);
    return { enviados: 0, tokensInvalidos: [] };
  }
  const bearer = await tokenOAuth(c);
  const out: ResultadoPush = { enviados: 0, tokensInvalidos: [] };
  for (const token of tokens) {
    const r = await fetch(`https://fcm.googleapis.com/v1/projects/${c.project_id}/messages:send`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${bearer}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        message: {
          token,
          data: { ...data, titulo, cuerpo },
          // HIGH: entrega inmediata aunque el telefono este en reposo (Doze). Caduca en 1 h: un precio viejo ya no sirve.
          android: { priority: 'HIGH', ttl: '3600s' },
        },
      }),
    });
    if (r.ok) {
      out.enviados++;
      continue;
    }
    const cuerpoError = await r.json().catch(() => null);
    if (tokenRechazado(r.status, cuerpoError)) out.tokensInvalidos.push(token);
    else console.error(`FCM respondio ${r.status}: ${JSON.stringify(cuerpoError)}`);
  }
  return out;
}
