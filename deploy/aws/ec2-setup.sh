#!/usr/bin/env bash
set -euo pipefail

# Idempotent EC2 bootstrap script for Ubuntu 24.04/22.04 LTS or Amazon Linux 2023.
# Installs Docker + Buildx + Compose v2, adds 2 GB swap, and initializes deploy/aws/.env.aws.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ENV_FILE="$SCRIPT_DIR/.env.aws"
EXAMPLE_FILE="$SCRIPT_DIR/.env.aws.example"

echo "==> [1/4] Configuring 2 GB swap (if not already present)..."
if ! swapon --show | grep -q '/swapfile'; then
  sudo fallocate -l 2G /swapfile || sudo dd if=/dev/zero of=/swapfile bs=1M count=2048
  sudo chmod 600 /swapfile
  sudo mkswap /swapfile
  sudo swapon /swapfile
  if ! grep -q '/swapfile' /etc/fstab; then
    echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
  fi
fi

echo "==> [2/4] Installing Docker, Buildx, Compose plugin, and Git..."
if command -v apt-get >/dev/null 2>&1; then
  sudo apt-get update -y
  sudo apt-get install -y ca-certificates curl gnupg git openssl
  if ! command -v docker >/dev/null 2>&1; then
    curl -fsSL https://get.docker.com | sudo sh
  fi
  sudo apt-get install -y docker-buildx-plugin docker-compose-plugin || true
elif command -v dnf >/dev/null 2>&1; then
  sudo dnf update -y
  sudo dnf install -y docker git openssl
  sudo systemctl enable --now docker
  DOCKER_CONFIG=/usr/local/lib/docker/cli-plugins
  sudo mkdir -p "$DOCKER_CONFIG"
  if [ ! -f "$DOCKER_CONFIG/docker-compose" ]; then
    ARCH=$(uname -m)
    sudo curl -SL "https://github.com/docker/compose/releases/latest/download/docker-compose-linux-${ARCH}" \
      -o "$DOCKER_CONFIG/docker-compose"
    sudo chmod +x "$DOCKER_CONFIG/docker-compose"
  fi
fi

sudo systemctl enable --now docker
sudo usermod -aG docker "$USER" || true

echo "==> [3/4] Generating deploy/aws/.env.aws if missing..."
if [ ! -f "$ENV_FILE" ]; then
  cp "$EXAMPLE_FILE" "$ENV_FILE"
  DB_PASS="$(openssl rand -hex 16)"
  JWT_KEY="$(openssl rand -hex 32)"
  INT_TOK="$(openssl rand -hex 24)"
  RMQ_PASS="$(openssl rand -hex 16)"
  PUBLIC_IP="$(curl -fsSL http://169.254.169.254/latest/meta-data/public-ipv4 2>/dev/null || echo 'localhost')"

  sed -i "s|REPLACE_WITH_STRONG_MYSQL_PASSWORD|${DB_PASS}|g" "$ENV_FILE"
  sed -i "s|REPLACE_WITH_AT_LEAST_32_CHAR_RANDOM_JWT_SECRET|${JWT_KEY}|g" "$ENV_FILE"
  sed -i "s|REPLACE_WITH_RANDOM_INTERNAL_SERVICE_TOKEN|${INT_TOK}|g" "$ENV_FILE"
  sed -i "s|REPLACE_WITH_STRONG_RABBITMQ_PASSWORD|${RMQ_PASS}|g" "$ENV_FILE"
  sed -i "s|CORS_ALLOWED_ORIGINS=http://localhost|CORS_ALLOWED_ORIGINS=http://${PUBLIC_IP}|g" "$ENV_FILE"

  chmod 600 "$ENV_FILE"
  echo "Created $ENV_FILE with fresh random secrets for http://${PUBLIC_IP}"
else
  echo "$ENV_FILE already exists; keeping existing configuration."
fi

echo "==> [4/4] Bootstrap complete!"
echo "Next steps:"
echo "  1. Review/edit $ENV_FILE (optional SMTP settings, DEMO_USER_PASSWORD, etc.)."
echo "  2. Run (use 'newgrp docker' or re-login once if permission denied):"
echo "     DOCKER_BUILDKIT=1 docker compose -f $SCRIPT_DIR/docker-compose.aws.yml --env-file $ENV_FILE up --build -d"
