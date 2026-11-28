# Despliegue del backend de Kesta en Azure for Students

| Pieza | Servicio | Costo esperado |
|---|---|---|
| Base de datos | Azure Database for PostgreSQL Flexible Server, Burstable **B1MS**, 32 GB, PostgreSQL 16 | Dentro de las 750 h/mes gratis de los primeros 12 meses |
| API (Express) | Azure Container Apps, plan de consumo, 0 a 1 réplicas | Dentro de la cuota gratuita mensual de Container Apps |
| Sincronización diaria con Profeco | Container Apps **Job** programado (misma imagen) | Solo cobra mientras corre (~5 min/día) |
| Imagen del contenedor | GitHub Container Registry (`ghcr.io`) | Gratis |

La imagen la construye `.github/workflows/backend-imagen.yml` en cada push a `main` que toque `backend/`.
Antes de publicar corre `typecheck` y las pruebas unitarias.

Los comandos son para **Git Bash** con Azure CLI (`winget install Microsoft.AzureCLI`).
Sustituye todo lo que está entre `<...>`.

---

## 0. Antes de empezar

```bash
az login
export MSYS_NO_PATHCONV=1   # evita que Git Bash convierta argumentos que empiezan con "/" en rutas de Windows
```

**Regiones permitidas.** Azure for Students solo deja crear recursos en unas cuantas regiones, distintas para
cada cuenta. Consulta las tuyas y elige la más cercana a México:

```bash
az policy assignment list --query "[].parameters.listOfAllowedLocations.value" -o json
```

**Alerta de presupuesto.** En el portal: *Cost Management → Budgets → Add*, con 5 USD y aviso por correo al 50 %.
Si algo se configura mal (por ejemplo, réplicas mínimas en 1), te enteras antes de gastar el crédito.

```bash
RG=kesta-rg
REGION=<region-permitida>          # p. ej. southcentralus
PG=kesta-pg-<sufijo>               # nombre global único: kesta-pg-edc09
PG_ADMIN=kestaadmin
PG_PASS='<contraseña-fuerte>'      # 16+ caracteres; evita @ : / ? # para no tener que codificarla en la URL
```

---

## 1. Base de datos

```bash
az group create -n $RG -l $REGION

# --public-access 0.0.0.0 permite conexiones desde servicios de Azure (Container Apps).
az postgres flexible-server create -g $RG -n $PG -l $REGION \
  --tier Burstable --sku-name Standard_B1ms --storage-size 32 --version 16 \
  --admin-user $PG_ADMIN --admin-password "$PG_PASS" \
  --public-access 0.0.0.0 --high-availability Disabled --backup-retention 7 --yes

# Tu IP, solo para restaurar datos y correr migraciones desde tu computadora.
MI_IP=$(curl -s https://ifconfig.me)
az postgres flexible-server firewall-rule create -g $RG -n $PG \
  --rule-name mi-computadora --start-ip-address $MI_IP --end-ip-address $MI_IP

# PostGIS y unaccent deben estar en la lista permitida ANTES de crear las extensiones.
az postgres flexible-server parameter set -g $RG --server-name $PG \
  --name azure.extensions --value POSTGIS,UNACCENT

az postgres flexible-server db create -g $RG -s $PG -d kesta_bd
```

`0.0.0.0` habilita a **cualquier** servicio de Azure, no solo los tuyos: la contraseña fuerte es la protección real.
Cuando ya no la necesites, borra la regla de tu IP:
`az postgres flexible-server firewall-rule delete -g $RG -n $PG --rule-name mi-computadora --yes`.

---

## 2. Migrar los datos de tu Docker local

**Primero, verifica que tu base local no tenga los datos de prueba del seed.** `db/seed.sql` crea usuarios con la
contraseña `Kesta1234!` (está en el repositorio), un admin incluido, además de comercios y precios inventados:

```bash
docker exec kesta-db psql -U postgres -d kesta_bd -c "SELECT count(*) FROM usuarios WHERE email LIKE '%@kesta.test';"
```

Si sale **0**, sigue. Si sale más de 0, **detente**: la base tiene datos de prueba mezclados con los reales y hay que
limpiarla antes de subirla.

```bash
# Respaldo comprimido dentro del contenedor (usa el pg_dump 16 del contenedor, igual a la versión de Azure)
docker exec kesta-db pg_dump -U postgres -d kesta_bd -Fc -f /tmp/kesta.dump

# Restaurar en Azure desde el mismo contenedor
docker exec -e PGPASSWORD="$PG_PASS" -e PGSSLMODE=require kesta-db \
  pg_restore --no-owner --no-acl -h $PG.postgres.database.azure.com -U $PG_ADMIN -d kesta_bd /tmp/kesta.dump
```

`pg_restore` puede mostrar avisos sobre `COMMENT ON EXTENSION` o el esquema `public`; no afectan los datos.
Cualquier otro error, revísalo antes de seguir.

**Comprueba que llegó todo** (corre la misma consulta en local y en Azure; los números deben coincidir):

```bash
Q="SELECT (SELECT count(*) FROM precios) precios, (SELECT count(*) FROM presentaciones) presentaciones,
          (SELECT count(*) FROM ubicaciones_comercio) sucursales, (SELECT count(*) FROM schema_migrations) migraciones;"
docker exec kesta-db psql -U postgres -d kesta_bd -c "$Q"
docker exec -e PGPASSWORD="$PG_PASS" -e PGSSLMODE=require kesta-db \
  psql -h $PG.postgres.database.azure.com -U $PG_ADMIN -d kesta_bd -c "$Q"
```

Cadena de conexión para los servicios (guárdala, se usa abajo):

```bash
DATABASE_URL="postgres://$PG_ADMIN:$PG_PASS@$PG.postgres.database.azure.com:5432/kesta_bd?sslmode=require"
```

---

## 3. Imagen del contenedor

1. Haz merge a `main` de la rama que trae este archivo. El workflow **Imagen del backend** publica
   `ghcr.io/emilianodc09/kesta-backend:<sha>` (revisa la pestaña *Actions*).
2. Crea un token para que Azure descargue la imagen: GitHub → *Settings → Developer settings → Personal access tokens
   (classic)* → solo el permiso `read:packages`, con vencimiento posterior a la demo.

```bash
IMAGEN=ghcr.io/emilianodc09/kesta-backend:<sha-del-commit>   # usa el sha, no :latest, para saber qué versión corre
GHCR_USER=EmilianoDC09
GHCR_TOKEN='<token-read-packages>'
JWT_SECRET=$(openssl rand -hex 32)
```

---

## 4. API

```bash
az extension add --name containerapp --upgrade
az provider register --namespace Microsoft.App --wait
az provider register --namespace Microsoft.OperationalInsights --wait

az containerapp env create -g $RG -n kesta-env -l $REGION

az containerapp create -g $RG -n kesta-api --environment kesta-env \
  --image $IMAGEN --registry-server ghcr.io --registry-username $GHCR_USER --registry-password "$GHCR_TOKEN" \
  --target-port 3000 --ingress external --min-replicas 0 --max-replicas 1 --cpu 0.25 --memory 0.5Gi \
  --secrets database-url="$DATABASE_URL" jwt-secret="$JWT_SECRET" google-maps-key="<clave-google>" \
  --env-vars NODE_ENV=production DATABASE_URL=secretref:database-url \
             JWT_SECRET=secretref:jwt-secret GOOGLE_MAPS_API_KEY=secretref:google-maps-key

API=$(az containerapp show -g $RG -n kesta-api --query properties.configuration.ingress.fqdn -o tsv)
curl https://$API/health          # {"estado":"ok"}
```

Con `--min-replicas 0` la API se apaga sin tráfico y la primera petición tarda unos segundos en despertar.
Para la demo, abre la app un minuto antes. No subas las réplicas mínimas a 1 sin revisar el costo.

En la app móvil, la URL base del backend pasa a ser `https://<API>/api/v1`.

---

## 5. Sincronización diaria

```bash
az containerapp job create -g $RG -n kesta-qqp-diario --environment kesta-env \
  --trigger-type Schedule --cron-expression "17 13 * * *" \
  --replica-timeout 1800 --replica-retry-limit 0 --parallelism 1 --replica-completion-count 1 \
  --image $IMAGEN --registry-server ghcr.io --registry-username $GHCR_USER --registry-password "$GHCR_TOKEN" \
  --cpu 0.25 --memory 0.5Gi \
  --command "node" --args "dist/etl/qqp-api/sincronizar.js" "--aplicar" \
  --secrets database-url="$DATABASE_URL" google-maps-key="<clave-google>" \
  --env-vars NODE_ENV=production DATABASE_URL=secretref:database-url \
             GOOGLE_MAPS_API_KEY=secretref:google-maps-key QQP_CONTACTO=<correo-del-equipo>
```

- El cron está en **UTC**: `17 13 * * *` = 07:17 en Morelia.
- `--replica-retry-limit 0`: si falla, no reintenta en ese momento. La carga es idempotente, pero reintentar
  de inmediato solo vuelve a consultar a Profeco sin cambiar el resultado.
- Una carga parcial (alguna búsqueda falló) sale con código 1 y la ejecución aparece como **Failed** aunque se hayan
  guardado precios. Revisa el detalle en `ejecuciones_ingesta`.

**Primera ejecución, a mano. Es la prueba más importante: confirma que Profeco responde desde Azure.**

```bash
az containerapp job start -g $RG -n kesta-qqp-diario
```

Logs: portal → *kesta-qqp-diario → Execution history → (ejecución) → Console logs*.
Si todas las búsquedas fallan con `HTTP 403` o sin respuesta, Profeco está bloqueando IPs de Azure. En ese caso, la
alternativa es correr `npm run etl:qqp` desde una computadora en México contra la base de Azure (regla de firewall con
su IP) y dejar el Job deshabilitado.

---

## 6. Actualizar a una versión nueva

Cada push a `main` publica una imagen nueva, pero Azure **no** la toma sola:

```bash
IMAGEN=ghcr.io/emilianodc09/kesta-backend:<sha-nuevo>
az containerapp update     -g $RG -n kesta-api        --image $IMAGEN
az containerapp job update -g $RG -n kesta-qqp-diario --image $IMAGEN
```

**Migraciones nuevas:** córrelas desde tu computadora antes de actualizar la imagen (necesitas la regla de firewall con
tu IP): `DATABASE_URL="$DATABASE_URL" npm run db:migrate`.

---

## Qué nunca hacer en la base de Azure

- `npm run db:seed`: crea usuarios con contraseña pública y datos inventados.
- Pruebas (`npm test`): `tests/api.test.ts` siembra y modifica la base a la que apunte.
- `revertir-ejecucion.ts --aplicar` o una migración que no probaste antes en local.
