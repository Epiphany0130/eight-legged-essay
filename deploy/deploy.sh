#!/usr/bin/env bash
set -euo pipefail

# Build backend & frontend, push git, and deploy to https://richardgu.xyz/eightleggedessay/
# Requires SSH_HOST, SSH_USER, SSH_PASS (or SSH key) in environment.

SSH_HOST="${SSH_HOST:-62.234.18.82}"
SSH_USER="${SSH_USER:-dev}"

echo "==> Running backend tests and packaging JAR"
(cd backend && mvn test && mvn package -DskipTests)

echo "==> Running frontend tests and building dist"
(cd frontend && npm test && npm run build)

echo "==> Packaging frontend dist"
tar -czf /tmp/bagu-frontend-dist.tar.gz -C frontend/dist .

echo "==> Uploading artifacts to ${SSH_USER}@${SSH_HOST}"
scp -o StrictHostKeyChecking=no \
  backend/target/bagu-backend-0.1.0.jar \
  /tmp/bagu-frontend-dist.tar.gz \
  deploy/eightleggedessay.nginx.conf \
  deploy/eightleggedessay.service \
  "${SSH_USER}@${SSH_HOST}:/opt/eightleggedessay/"

rm -f /tmp/bagu-frontend-dist.tar.gz

echo "==> Restarting remote service & reloading Nginx"
ssh -o StrictHostKeyChecking=no "${SSH_USER}@${SSH_HOST}" "
set -e
mv /opt/eightleggedessay/bagu-backend-0.1.0.jar /opt/eightleggedessay/bagu-backend.jar
rm -rf /opt/eightleggedessay/www/eightleggedessay/*
tar -xzf /opt/eightleggedessay/bagu-frontend-dist.tar.gz -C /opt/eightleggedessay/www/eightleggedessay/
rm -f /opt/eightleggedessay/bagu-frontend-dist.tar.gz
sudo cp /opt/eightleggedessay/eightleggedessay.nginx.conf /etc/nginx/snippets/eightleggedessay.conf
sudo cp /opt/eightleggedessay/eightleggedessay.service /etc/systemd/system/eightleggedessay.service
sudo systemctl daemon-reload
sudo systemctl enable --now eightleggedessay
sudo systemctl restart eightleggedessay
sudo nginx -t && sudo systemctl reload nginx
"

echo "==> Done! Check https://richardgu.xyz/eightleggedessay/"
