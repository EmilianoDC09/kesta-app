import rateLimit from 'express-rate-limit';
import { Request } from 'express';

const mensaje = { error: { codigo: 'demasiadas_solicitudes', mensaje: 'Demasiadas solicitudes, intenta mas tarde' } };

// La pantalla de inicio pide GET /precios una vez por presentacion encontrada (20 productos x ~10 presentaciones del
// catalogo Profeco = ~200 peticiones por busqueda). Con 300/min la segunda busqueda ya devolvia 429 y la app mostraba
// "El servidor tuvo un problema". Arreglo de fondo pendiente: un endpoint de comparacion por lotes.
export const limiteGeneral = rateLimit({ windowMs: 60_000, limit: 3000, standardHeaders: true, legacyHeaders: false, message: mensaje });

export const limiteAuth = rateLimit({ windowMs: 15 * 60_000, limit: 30, standardHeaders: true, legacyHeaders: false, message: mensaje });

/** Limite por usuario (no por IP) para escrituras de la comunidad: reportes, verificaciones, altas de comercios. */
export const limiteEscrituraComunidad = rateLimit({
  windowMs: 60 * 60_000,
  limit: 60,
  standardHeaders: true,
  legacyHeaders: false,
  message: mensaje,
  keyGenerator: (req: Request) => `u${req.usuario?.id ?? 'anon'}`,
  validate: false,
});
