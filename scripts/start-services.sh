#!/bin/bash

# =========================================
# Script de démarrage E-commerce Platform
# Version Ultra-Robuste - Améliorée avec Images Produits
# =========================================

set -e  # Arrêter en cas d'erreur

echo "🏪 Starting E-commerce Platform..."
echo "===================================="

# Fonction pour vérifier si un port est ouvert
check_port() {
    local port=$1
    local service=$2

    echo "🔍 Checking if $service is running on port $port..."

    if nc -z localhost $port 2>/dev/null; then
        echo "✅ $service is running on port $port"
        return 0
    else
        echo "❌ $service is not running on port $port"
        return 1
    fi
}

# Fonction pour attendre qu'un service soit prêt
wait_for_service() {
    local port=$1
    local service=$2
    local max_attempts=60
    local attempt=1

    echo "⏳ Waiting for $service to be ready..."

    while [ $attempt -le $max_attempts ]; do
        if check_port $port "$service"; then
            echo "✅ $service is ready!"
            return 0
        fi

        echo "   Attempt $attempt/$max_attempts - waiting 5 seconds..."
        sleep 5
        attempt=$((attempt + 1))
    done

    echo "❌ $service failed to start after $max_attempts attempts"
    return 1
}

# Fonction pour vérifier que Kafka est vraiment prêt
check_kafka_ready() {
    local max_attempts=30
    local attempt=1

    echo "🔍 Checking if Kafka broker is ready..."

    while [ $attempt -le $max_attempts ]; do
        if docker exec ecommerce-kafka kafka-broker-api-versions --bootstrap-server localhost:9092 >/dev/null 2>&1; then
            echo "✅ Kafka broker is ready!"
            return 0
        fi

        echo "   Attempt $attempt/$max_attempts - waiting 5 seconds..."
        sleep 5
        attempt=$((attempt + 1))
    done

    echo "❌ Kafka broker failed to become ready after $max_attempts attempts"
    return 1
}

# Fonction pour créer les topics Kafka
create_kafka_topics() {
    echo "📝 Creating Kafka topics..."

    # S'assurer que Kafka est vraiment prêt
    if ! check_kafka_ready; then
        echo "⚠️ Kafka not ready, skipping topic creation"
        return 1
    fi

    # Topics à créer - VERSION COMPLÈTE avec SUPPRESSION
    local topics=(
        # Topics pour avatars utilisateurs
        "user-avatar-process"
        "user-avatar-processed"
        "user-avatar-failed"

        # TOPICS - SUPPRESSION AVATARS
        "user-avatar-delete"
        "user-avatar-deleted"
        "user-avatar-delete-failed"

        # TOPICS - SUPPRESSION UTILISATEUR
        "user-deleted"
        "user-products-cleaned"
        "user-products-cleanup-failed"

        # Topics pour images produits - UPLOAD
        "product-images-process"
        "product-images-processed"
        "product-images-failed"

        # SUPPRESSION D'IMAGES PRODUITS
        "product-images-delete"
        "product-images-deleted"
        "product-images-delete-failed"
    )

    for topic in "${topics[@]}"; do
        echo "📋 Creating topic: $topic"

        # Supprimer le topic s’il existe déjà
        docker exec ecommerce-kafka kafka-topics \
            --delete --topic "$topic" \
            --bootstrap-server localhost:9092 2>/dev/null || true
        
        # Recréer le topic avec config max.message.bytes
        if docker exec ecommerce-kafka kafka-topics \
            --create \
            --topic "$topic" \
            --bootstrap-server localhost:9092 \
            --partitions 1 --replication-factor 1  \
            --config max.message.bytes=5242880 2>/dev/null; then
            echo "✅ Topic '$topic' created successfully with max.message.bytes=5MB"
        else
            echo "⚠️ Failed to create topic '$topic'"
        fi
    done

    echo ""
    echo "📊 Summary of created topics:"
    echo "👤 User Management Topics:"
    echo "   📤 Avatar:"
    echo "   • user-avatar-process/processed/failed"
    echo "   • user-avatar-delete/deleted/delete-failed"
    echo "   🗑️ User Deletion:"
    echo "   • user-deleted"
    echo "   • user-products-cleaned"
    echo "   • user-products-cleanup-failed"
    echo ""
    echo "🛍️ Product Management Topics:"
    echo "   📤 Upload: product-images-process/processed/failed"
    echo "   🗑️ Delete: product-images-delete/deleted/delete-failed"
}

# Fonction pour afficher les logs en cas d'erreur
show_kafka_logs() {
    echo "📜 Kafka logs (last 20 lines):"
    docker logs --tail 20 ecommerce-kafka 2>&1 || echo "Could not retrieve logs"
}

# Fonction pour créer les dossiers d'upload et de données
create_directories() {
    echo "📁 Creating directories..."

    # Créer les dossiers d'upload avec les bonnes permissions
    mkdir -p uploads/avatars
    mkdir -p uploads/produits

    # Créer le dossier temporaire /shared/temp-uploads
    mkdir -p shared/temp-uploads

    # Créer les dossiers de données pour la persistance
    mkdir -p data/mongodb
    mkdir -p data/mongodb-config
    mkdir -p data/kafka
    mkdir -p data/zookeeper
    mkdir -p data/zookeeper-logs

    # Définir les permissions
    chmod 755 uploads
    chmod 755 uploads/avatars
    chmod 755 uploads/produits
    chmod 755 data
    chmod 755 data/mongodb
    chmod 755 data/mongodb-config
    chmod 755 data/kafka
    chmod 755 data/zookeeper
    chmod 755 data/zookeeper-logs
    chmod 775 shared
    chmod 775 shared/temp-uploads

    echo "✅ Directories created:"
    echo "   📸 uploads/avatars/ (for user avatars)"
    echo "   🛍️ uploads/produits/ (for product images)"
    echo "   💾 data/mongodb/ (MongoDB data persistence)"
    echo "   💾 data/kafka/ (Kafka data persistence)"
    echo "   💾 data/zookeeper/ (Zookeeper data persistence)"
    echo "   📸 🛍️ shared/temp-uploads (pour stockage temporaire de fichier)"
}

# ===================
# SCRIPT PRINCIPAL
# ===================

echo "🧹 Cleaning up previous containers..."
docker compose down 2>/dev/null || true

echo "📁 Setting up directories..."
create_directories

echo "🚀 Starting infrastructure services..."
docker compose up -d --build

echo "⏳ Waiting for services to be ready..."

# Attendre Zookeeper
if wait_for_service 2181 "Zookeeper"; then
    echo "✅ Zookeeper is ready"
else
    echo "❌ Zookeeper failed to start"
    exit 1
fi

# Attendre MongoDB
if wait_for_service 27017 "MongoDB"; then
    echo "✅ MongoDB is ready"
else
    echo "❌ MongoDB failed to start"
    exit 1
fi

# Attendre Kafka (port d'abord)
if wait_for_service 9092 "Kafka"; then
    echo "✅ Kafka port is open"
else
    echo "❌ Kafka port failed to open"
    show_kafka_logs
    exit 1
fi

# Vérifier l'état des conteneurs
echo "📊 Checking container status..."
docker compose ps

# Attendre que Kafka soit vraiment prêt
echo "⏳ Waiting for Kafka broker to be fully ready..."
sleep 30

# Créer les topics
create_kafka_topics

# Lister les topics
echo "📋 Listing Kafka topics..."
if docker exec ecommerce-kafka kafka-topics --list --bootstrap-server localhost:9092 2>/dev/null; then
    echo "✅ Topics listed successfully"
else
    echo "⚠️ Could not list topics"
    show_kafka_logs
fi

echo ""
echo "🎉 Infrastructure is ready!"
echo "============================"
echo "✅ Zookeeper: localhost:2181"
echo "✅ Kafka: localhost:9092"
echo "✅ MongoDB: localhost:27017"
echo "✅ Mongo Express: http://localhost:8081 (admin/admin123)"
echo "📁 Directories:"
echo "   📸 uploads/avatars/"
echo "   🛍️ uploads/produits/"
echo "   💾 data/ (persistent data)"
echo ""
echo "📊 Final Container Status:"
docker compose ps
echo ""
echo "🚀 Ready to start Spring Boot services!"
echo ""