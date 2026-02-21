#!/bin/bash
set -e

# Répertoire pour stocker les certificats
mkdir -p ssl
cd ssl

echo "🔹 1️⃣ Génération de l'autorité de certification (CA)..."
openssl genrsa -out myCA.key 4096
openssl req -x509 -new -nodes -key myCA.key -sha256 -days 3650 -out myCA.crt \
  -subj "/C=FR/ST=Local/L=Dev/O=Ecommerce/OU=Dev/CN=MyLocalCA"

echo "🔹 2️⃣ Génération de la clé privée du serveur (API Gateway)..."
openssl genrsa -out api-gateway.key 2048

echo "🔹 3️⃣ Génération de la CSR du serveur..."
openssl req -new -key api-gateway.key -out api-gateway.csr \
  -subj "/C=FR/ST=Local/L=Dev/O=Ecommerce/OU=Dev/CN=localhost"

echo "🔹 4️⃣ Signature du certificat serveur par la CA..."
openssl x509 -req -in api-gateway.csr -CA myCA.crt -CAkey myCA.key -CAcreateserial \
  -out api-gateway.crt -days 825 -sha256

echo "🔹 5️⃣ Création du keystore PKCS12 pour Spring Boot..."
openssl pkcs12 -export -in api-gateway.crt -inkey api-gateway.key -out api-gateway.p12 \
  -name api-gateway -CAfile myCA.crt -caname root -password pass:breukh

echo "✅ Tous les fichiers générés dans ssl/:"
ls -l

echo "💡 Pour faire confiance à HTTPS dans le navigateur, importe ssl/myCA.crt comme autorité racine."
