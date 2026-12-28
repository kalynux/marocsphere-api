# marocsphere-ai-engine: Node runs the TypeScript as it is, so nothing is built here.
FROM node:24-slim
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --omit=dev --ignore-scripts && npm cache clean --force
COPY src src
# The settings come from the environment, never from a file inside the image.
ENV NODE_ENV=production HOST=0.0.0.0 PORT=8090
USER node
EXPOSE 8090
HEALTHCHECK --interval=30s --timeout=3s --start-period=10s \
  CMD ["node", "-e", "fetch('http://127.0.0.1:8090/healthz').then((r) => process.exit(r.ok ? 0 : 1), () => process.exit(1))"]
CMD ["node", "src/main.ts"]
