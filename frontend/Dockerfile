FROM node:24-alpine
WORKDIR /app

RUN npm install -g serve

COPY dist/frontend/browser ./public

USER node
EXPOSE 4200

# -s = SPA fallback (renvoie index.html pour les routes Angular)
CMD ["serve", "-s", "public", "-l", "4200"]