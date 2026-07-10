# ==========================================
# Phase 1: Build the Angular Application
# ==========================================
FROM node:20-alpine AS build
WORKDIR /app

# Copy dependency configs and lockfiles
COPY package*.json ./
RUN npm ci

# Copy application source code
COPY . .

# Build the production bundle
RUN npm run build -- --configuration=production

# ==========================================
# Phase 2: Serve the Application with Nginx
# ==========================================
FROM nginxinc/nginx-unprivileged:alpine
WORKDIR /usr/share/nginx/html

# Copy the default Nginx configurations
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Copy the built browser files from the build phase
COPY --from=build /app/dist/aisa-web/browser .

# Expose port 4200 (configured in nginx.conf)
EXPOSE 4200

# Start Nginx
CMD ["nginx", "-g", "daemon off;"]
