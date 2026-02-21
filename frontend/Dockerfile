FROM node:18-alpine
WORKDIR /frontend
COPY package*.json ./
RUN npm install -g @angular/cli@17.3.17
RUN npm install --legacy-peer-deps
COPY . .
EXPOSE 4200
CMD ["ng", "serve", "--host", "0.0.0.0", "--port", "4200"]