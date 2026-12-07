# Tarea 5 — Aviso de bajada de precio en Android

## Cómo funciona

1. Al iniciar sesión (y en cada apertura con sesión) la app obtiene su token de FCM y lo registra en `POST /dispositivos`. El `dispositivoId` se guarda junto con la sesión.
2. El usuario crea la alerta desde la app: en la comparación de un producto toca **Avisarme si baja**, escribe su precio objetivo y la app manda `POST /alertas` con su ubicación y su radio de búsqueda. Hay una alerta por producto: repetirla la reemplaza (`200`) en vez de duplicarla. Si un precio vigente ya cumple el objetivo, el aviso sale en ese momento (`notificada: true`).
3. Cuando se publica un precio (reporte comunitario verificado, aprobación en moderación o carga diaria de Profeco), el backend evalúa las alertas activas de esa presentación (`services/alertas.ts`).
4. Si el precio vigente más bajo dentro del radio es ≤ al objetivo, el backend guarda la notificación y manda un mensaje FCM **solo de datos**, con prioridad alta y estos campos: `titulo`, `cuerpo`, `usuarioId`, `alertaId`, `notificacionId`, `presentacionId` y `precio`.
5. `KestaMessagingService` recibe el mensaje aunque la app esté cerrada. Muestra la notificación solo si en el teléfono hay una sesión abierta del mismo `usuarioId`. Al tocarla se abre la pantalla de avisos.
6. La **campana** del Inicio y de Mayor ahorro muestra cuántos avisos no se han visto (`GET /notificaciones/no-leidas`). Al abrirla se listan los avisos y se marcan como vistos (`POST /notificaciones/leidas`). La pestaña *Mis alertas* permite pausar, reactivar o borrar cada alerta; tocar un aviso o una alerta abre la comparación del producto.
7. Al cerrar sesión, la app manda el `dispositivoId` en `/auth/logout` (el servidor borra el registro) e invalida su token de FCM (`deleteToken`). Si el servidor no respondió, FCM rechaza el token viejo y el backend lo borra en el siguiente envío. Aun así, la app descarta cualquier aviso que llegue sin sesión.

## Configuración (una vez)

### Firebase
1. En la consola de Firebase, crea el proyecto y agrega una app Android con el paquete `com.kesta.app`.
2. Descarga `google-services.json`, pero **no lo copies al proyecto**: no usamos el plugin de Google Services. Copia estos 4 valores a `mobile/local.properties` (ese archivo no se sube a git):
   ```
   FIREBASE_APP_ID=      client[0].client_info.mobilesdk_app_id
   FIREBASE_API_KEY=     client[0].api_key[0].current_key
   FIREBASE_PROJECT_ID=  project_info.project_id
   FIREBASE_SENDER_ID=   project_info.project_number
   ```
3. Para la cuenta de servicio del backend, ve a Configuración del proyecto > Cuentas de servicio > Generar nueva clave privada. Guarda el archivo como `backend/secretos/firebase-servicio.json` (la carpeta está ignorada por git) y agrega esto a `backend/.env`:
   ```
   FCM_SERVICE_ACCOUNT=./secretos/firebase-servicio.json
   ```
4. Al arrancar el backend debe aparecer: `Notificaciones push: habilitado (proyecto Firebase ...)`.

Si faltan los valores, la app y el backend funcionan igual, solo que sin avisos.

## Guion de la demostración

```bash
# 1. En el teléfono: instalar, iniciar sesión con demo.a y aceptar el permiso de notificaciones (Android 13+).
npm run demo:alerta -- listar --correo demo.a@kesta.test        # debe aparecer 1 dispositivo android

# 2. Configurar la alerta desde la app: buscar "jitomate", abrir su comparación, tocar "Avisarme si baja"
#    y poner un objetivo por DEBAJO del precio actual (si es igual o mayor, el aviso llega en ese momento).
#    Alternativa sin la app:
npm run demo:alerta -- buscar --texto jitomate
npm run demo:alerta -- crear --correo demo.a@kesta.test --presentacion 24 --objetivo 18

# 3. Cerrar la app desde Recientes (NO usar "Forzar detención").
# 4. Publicar un precio menor por el flujo real: otra cuenta lo reporta y dos cuentas distintas al
#    reportero lo confirman (VERIFICACION_CONFIRMACIONES=2). Al aprobarse, el aviso llega en segundos.

# 5. Cerrar sesión en la app y comprobarlo:
npm run demo:alerta -- listar --correo demo.a@kesta.test        # ya no aparece el dispositivo
#    Publicar otro precio aún menor: el teléfono no recibe nada.
```

Para ensayar sin pasar por la verificación comunitaria, usa `npm run demo:alerta -- publicar --presentacion 24 --ubicacion 6 --precio 17.5`. Ese comando publica el precio ya verificado. No lo uses en la demo frente al cliente.

## Límites conocidos
- **Forzar detención** (Ajustes > Apps) bloquea los mensajes FCM hasta que la app se vuelva a abrir. Es una regla de Android. Cerrar la app desde Recientes sí permite recibirlos.
- Algunas capas de fabricante (Xiaomi/MIUI, Huawei, algunos Oppo/Vivo) tratan "cerrar desde Recientes" como forzar detención. En esos teléfonos hay que activar el **Inicio automático** de Kesta y quitarle la restricción de batería. Los Huawei sin Google Play Services no reciben FCM.
- En Android 13+, si el usuario niega el permiso, la app no vuelve a pedirlo; se activa desde Ajustes.
- iOS no está en el alcance: no se registra el teléfono.
- La alerta usa la ubicación y el radio que la app tiene en ese momento; para cambiarlos hay que volver a crearla desde la comparación.
- Los avisos que existían antes de la migración `006` se marcan como vistos, para que la campana no aparezca con un número viejo.
