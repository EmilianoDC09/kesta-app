

El Blueprint `render.yaml` crea la API Docker y PostgreSQL 16 con PostGIS en Ohio. Render compila el Dockerfile, crea la base, aplica las migraciones al arrancar la API y publica una URL HTTPS. Ambos servicios deben estar en la misma región para que la API resuelva el hostname interno de la base.

## Pasos

1. Sube el repositorio a GitHub y confirma que `backend/render.yaml` esté en la rama que vas a desplegar.
2. En Render, crea un **Blueprint** y conecta el repositorio. Como archivo Blueprint, selecciona `backend/render.yaml` (está dentro de `backend` porque el repositorio también contiene la app móvil).
3. Revisa los recursos y crea el Blueprint. Render pedirá los valores de `GOOGLE_MAPS_API_KEY`, `FCM_SERVICE_ACCOUNT` y `QQP_CONTACTO`. Puedes dejarlos vacíos si no usas esos servicios; las claves push y de mapas son opcionales.
4. Espera a que termine el despliegue y consulta **Settings → URL** del servicio `kesta-api`.
5. Comprueba `https://<URL>/health`. Debe responder `{"estado":"ok"}`. La app móvil debe usar `https://<URL>/api/v1` como URL base.

El servicio usa el Dockerfile del backend y la URL privada de PostgreSQL que Render inyecta como `DATABASE_URL`. `JWT_SECRET` se genera automáticamente. En cada arranque se aplican solo las migraciones pendientes; no se ejecuta el seed de datos ficticios.

## Persistencia y costos

Este Blueprint usa los planes gratuitos para que una demo sea rápida de publicar. El servicio web gratuito puede suspenderse cuando no recibe tráfico, por lo que la primera petición puede tardar en responder. La base gratuita tiene 1 GB y Render la elimina a los 30 días, salvo que se actualice a un plan pagado antes de vencer. **No uses este plan para conservar datos importantes.** Antes de cargar datos reales o seguir usando el proyecto después de la demo, actualiza `kesta-db` a un plan PostgreSQL pagado desde el Dashboard y confirma que la copia de seguridad esté habilitada.

Las credenciales de Google Maps, Firebase y cualquier otra clave se configuran en Render; no las agregues al YAML ni al repositorio. La sincronización automática de Profeco no se incluye en este despliegue sencillo: el backend ya ofrece el script `npm run etl:qqp` para ejecutarlo manualmente con las variables y el acceso a la base correspondientes.
