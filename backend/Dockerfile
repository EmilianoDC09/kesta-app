# Imagen unica del backend de Kesta: la usan la API (Container App) y la sincronizacion diaria (Container Apps Job).
# Compila TypeScript en la primera etapa; la final solo lleva JavaScript y dependencias de produccion.

FROM node:20-bookworm-slim AS compilacion
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY tsconfig.json ./
COPY src ./src
RUN npm run build

FROM node:20-bookworm-slim
ENV NODE_ENV=production
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --omit=dev --no-audit --no-fund && npm cache clean --force
COPY --from=compilacion /app/dist ./dist
# Archivos que el codigo lee en tiempo de ejecucion
COPY db ./db
COPY src/etl/mapeo-canasta.json ./src/etl/mapeo-canasta.json
# Respaldos crudos de la sincronizacion (efimeros dentro del contenedor)
RUN mkdir -p datos/qqp-api && chown -R node:node datos
USER node
EXPOSE 3000
# API por defecto. La tarea diaria sobrescribe el comando: node dist/etl/qqp-api/sincronizar.js --aplicar
CMD ["node", "dist/server.js"]
