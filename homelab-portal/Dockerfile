FROM node:22-alpine

WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci --omit=dev

COPY src ./src
COPY public ./public

RUN mkdir -p /data/media

ENV PORT=8090
ENV DATA_DIR=/data

EXPOSE 8090

CMD ["npm", "start"]
