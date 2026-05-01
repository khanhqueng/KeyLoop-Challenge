#!/usr/bin/env bash
set -e

echo "============================================"
echo "  Keyloop Service Scheduler - Demo"
echo "============================================"
echo ""
echo "Pulling latest images..."
docker pull quangkhanh288/keyloop-scheduler:latest
docker pull mysql:8.0

echo ""
echo "Starting services..."
docker compose -f docker-compose.demo.yml up -d

echo ""
echo "Waiting for application to start..."
until curl -s http://localhost:8080/api-docs > /dev/null 2>&1; do
    sleep 2
    printf "."
done

echo ""
echo ""
echo "============================================"
echo "  Application is ready!"
echo "============================================"
echo ""
echo "  App:        http://localhost:8080"
echo "  Swagger UI: http://localhost:8080/swagger-ui.html"
echo ""
echo "  To stop:    docker compose -f docker-compose.demo.yml down"
echo "  To reset:   docker compose -f docker-compose.demo.yml down -v"
echo "============================================"
