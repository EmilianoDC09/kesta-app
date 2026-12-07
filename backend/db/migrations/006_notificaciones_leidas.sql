-- Tarea 5 (avisos de precio en la app): la campana del Inicio muestra cuantos avisos no ha visto el usuario
-- y, al tocar un aviso, abre la comparacion del producto aunque la alerta ya se haya borrado.

ALTER TABLE notificaciones
    ADD COLUMN leida_en TIMESTAMP,
    ADD COLUMN presentacion_id INT REFERENCES presentaciones(id) ON DELETE SET NULL;

-- Los avisos que ya existian se dan por vistos: no deben aparecer de golpe como nuevos en la campana.
UPDATE notificaciones SET leida_en = fecha_envio WHERE leida_en IS NULL;

-- Los avisos anteriores toman la presentacion de su alerta, si sigue existiendo.
UPDATE notificaciones n SET presentacion_id = a.presentacion_id
FROM alertas_precio a WHERE a.id = n.alerta_id AND n.presentacion_id IS NULL;

-- Contador de la campana: solo recorre los no leidos de un usuario.
CREATE INDEX idx_notificaciones_no_leidas ON notificaciones (usuario_id) WHERE leida_en IS NULL;
