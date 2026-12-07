import { describe, expect, it } from 'vitest';
import { tokenRechazado } from '../../src/services/push';

const error = (status: string, message: string, errorCode?: string) => ({
  error: { status, message, details: errorCode ? [{ '@type': 'type.googleapis.com/google.firebase.fcm.v1.FcmError', errorCode }] : [] },
});

describe('tokenRechazado (respuestas de FCM HTTP v1)', () => {
  it('borra el dispositivo cuando el token ya no existe', () => {
    expect(tokenRechazado(404, error('NOT_FOUND', 'Requested entity was not found.', 'UNREGISTERED'))).toBe(true);
    expect(tokenRechazado(404, null)).toBe(true);
  });

  it('borra el dispositivo cuando el token es de otro proyecto o es invalido', () => {
    expect(tokenRechazado(403, error('PERMISSION_DENIED', 'SenderId mismatch', 'SENDER_ID_MISMATCH'))).toBe(true);
    expect(tokenRechazado(400, error('INVALID_ARGUMENT', 'The registration token is not a valid FCM registration token', 'INVALID_ARGUMENT'))).toBe(true);
  });

  it('NO borra dispositivos cuando el error es del mensaje o del servidor', () => {
    expect(tokenRechazado(400, error('INVALID_ARGUMENT', 'Invalid value at message.data', 'INVALID_ARGUMENT'))).toBe(false);
    expect(tokenRechazado(401, error('UNAUTHENTICATED', 'Request had invalid authentication credentials.'))).toBe(false);
    expect(tokenRechazado(429, error('RESOURCE_EXHAUSTED', 'Quota exceeded', 'QUOTA_EXCEEDED'))).toBe(false);
    expect(tokenRechazado(500, null)).toBe(false);
  });
});
