# Deploying MediDesk on AWS (EC2 + Docker Compose)

This guide deploys the full MediDesk stack (React SPA, Nginx reverse proxy, API Gateway, 4 Spring Boot microservices, MySQL 8, RabbitMQ, and Mailpit) on a single **AWS EC2** instance using production Docker Compose settings.

---

## 1. Architecture on EC2

```text
Internet (:80 / :443)
   │
   ▼
[Nginx + React SPA container]  ─── serves static React build (/)
   │
   └─── /api/* ──▶ [api-gateway:8080]
                       ├──▶ auth-service:8081      ──┐
                       ├──▶ scheduling-service:8082 ├──▶ mysql:3306 (private volume)
                       ├──▶ billing-service:8083   ├──▶ rabbitmq:5672 (private)
                       └──▶ notification-service:8084 ─▶ mailpit:1025 (or Amazon SES / SMTP)
```

Why this design works well on AWS:
- **Zero CORS & dynamic IP issues**: The frontend builds with `VITE_API_BASE_URL=""`, so browser requests go to same-origin `/api/...` on Nginx, which proxies internally to `api-gateway:8080`.
- **Minimal attack surface**: Only port `80` (HTTP, or `443` with TLS) is open to the internet. MySQL (`3306`), RabbitMQ (`5672`), internal service ports (`8081–8084`), and `/internal/**` endpoints are never exposed publicly. Loopback-only ports (`127.0.0.1:8025` for Mailpit, `127.0.0.1:15672` for RabbitMQ UI) are accessible securely over an SSH tunnel.

---

## 2. Recommended EC2 Sizing & Cost Estimate

Because MediDesk runs **5 Java 21 Spring Boot services + MySQL 8 + RabbitMQ + Nginx**, memory matters:

| EC2 Instance | vCPU / RAM | Swap (`ec2-setup.sh`) | Recommendation | Approx. On-Demand Cost (`ap-south-1` / `us-east-1`) |
|---|---|---:|---|---|
| `t2.micro` / `t3.micro` | 1–2 vCPU / 1 GB | — | **Not recommended** (will OOM under 5 JVMs + MySQL) | Free tier |
| `t3.small` | 2 vCPU / 2 GB | **+ 2 GB swap** | **Minimum for demos** (works with tuned heap `-Xmx224m` & swap) | ~$15–17/month |
| `t3.medium` | 2 vCPU / 4 GB | + 2 GB swap | **Recommended** (fast builds, comfortable RAM headroom) | ~$30–34/month |

> **Cost tip**: Stop the EC2 instance from the AWS Console when you are not demoing it — stopped instances only pay ~$2.40/month for a 30 GB `gp3` EBS disk.

---

## 3. Option A — Deploy via AWS Console (No Local CLI Needed)

### Step 1: Launch an EC2 Instance
1. Open **AWS Console → EC2 → Launch Instance**.
2. **Name**: `medidesk-server`.
3. **AMI**: **Ubuntu Server 24.04 LTS** (64-bit x86).
4. **Instance type**: `t3.small` (minimum) or `t3.medium` (recommended).
5. **Key pair**: Create or select a `.pem` key pair and download it safely.
6. **Network / Firewall (Security Group)**:
   - Allow **SSH (22)** from **My IP**.
   - Allow **HTTP (80)** from **Anywhere (`0.0.0.0/0`)**.
   - Allow **HTTPS (443)** from **Anywhere (`0.0.0.0/0`)** (optional, for TLS).
   - Keep `3306`, `3307`, `5672`, `8025`, `8080–8084` **closed** to the public.
7. **Storage**: Set root EBS volume to **30 GB `gp3`** (holds Docker layers, Maven dependencies, and MySQL volume).
8. Click **Launch Instance** and copy its **Public IPv4 address**.

### Step 2: SSH into EC2 & Clone Repo
From PowerShell on Windows:
```powershell
ssh -i "C:\path\to\your-key.pem" ubuntu@<EC2_PUBLIC_IP>
```

On the EC2 terminal:
```bash
# If using your mono-repo hcl-7756:
git clone https://github.com/shubham-kumar367/hcl-7756.git
cd hcl-7756/medidesk

# (Or if pushed to a dedicated medidesk repo, clone that and cd medidesk)
```

### Step 3: Bootstrap Docker, Swap & `.env.aws`
Run the setup script (installs Docker + Compose plugin + 2 GB swap and generates strong random secrets in `deploy/aws/.env.aws`):
```bash
chmod +x deploy/aws/ec2-setup.sh
./deploy/aws/ec2-setup.sh
newgrp docker
```

Optionally inspect/edit `deploy/aws/.env.aws` (for example, to switch from Mailpit to Amazon SES/Gmail SMTP, or set `SEED_DEMO_DATA=false`):
```bash
nano deploy/aws/.env.aws
```

### Step 4: Build & Start the Production Stack
```bash
DOCKER_BUILDKIT=1 docker compose -f deploy/aws/docker-compose.aws.yml --env-file deploy/aws/.env.aws up --build -d
```

First-time Maven + Vite compilation inside Docker takes ~4–8 minutes depending on instance size. Track health until all services are `healthy`:
```bash
docker compose -f deploy/aws/docker-compose.aws.yml ps
```

### Step 5: Verify Live App & Inspect Emails
- Open **`http://<EC2_PUBLIC_IP>`** in your browser.
- Sign in with a seeded account (if `SEED_DEMO_DATA=true`):
  - Admin: `admin@medidesk.local` / `MediDesk@123`
  - Doctor: `dr.sharma@medidesk.local` / `MediDesk@123`
  - Receptionist: `reception@medidesk.local` / `MediDesk@123`
  - Patient: `patient@medidesk.local` / `MediDesk@123`
- To view **Mailpit inbox** or **RabbitMQ UI** safely without exposing them publicly, open an SSH tunnel from your Windows PowerShell:
  ```powershell
  ssh -N -L 8025:127.0.0.1:8025 -L 15672:127.0.0.1:15672 -i "C:\path\to\your-key.pem" ubuntu@<EC2_PUBLIC_IP>
  ```
  Then open `http://localhost:8025` (Mailpit) and `http://localhost:15672` (RabbitMQ).

---

## 4. Option B — Provision EC2 with Terraform

If you have AWS CLI credentials configured and Terraform installed (`>= 1.5`), you can provision the EC2 instance + Security Group automatically from [`deploy/aws/terraform/`](../deploy/aws/terraform/main.tf):

```powershell
cd deploy/aws/terraform
Copy-Item terraform.tfvars.example terraform.tfvars
# Edit terraform.tfvars with your key_pair_name and allowed_ssh_cidr (<YOUR_IP>/32)
terraform init
terraform apply
```

Terraform outputs `app_url`, `ssh_command`, and `mailpit_tunnel_command`. After SSHing in, run `git clone`, `./deploy/aws/ec2-setup.sh`, and `docker compose -f deploy/aws/docker-compose.aws.yml up --build -d`.

---

## 5. Optional: Real Emails (Amazon SES) & HTTPS (Certbot)

### Enable Real Emails via Amazon SES
1. Verify a sender email/domain in **AWS SES** and create SMTP credentials.
2. Update `deploy/aws/.env.aws`:
   ```env
   MAIL_ENABLED=true
   MAIL_HOST=email-smtp.ap-south-1.amazonaws.com
   MAIL_PORT=587
   MAIL_USERNAME=<SES_SMTP_USER>
   MAIL_PASSWORD=<SES_SMTP_PASSWORD>
   MAIL_FROM=no-reply@your-verified-domain.com
   MAIL_SMTP_AUTH=true
   MAIL_SMTP_STARTTLS=true
   ```
3. Recreate `notification-service`:
   ```bash
   docker compose -f deploy/aws/docker-compose.aws.yml --env-file deploy/aws/.env.aws up -d --force-recreate notification-service
   ```

### Enable Free HTTPS with a Domain
1. Point a domain (or free DuckDNS subdomain) `A` record to `<EC2_PUBLIC_IP>`.
2. Place an Nginx or Caddy TLS proxy on the host (or terminate TLS at an AWS Application Load Balancer in front of EC2) and update `CORS_ALLOWED_ORIGINS=https://your-domain.com` in `deploy/aws/.env.aws`.

---

## 6. Automated CI/CD (`.github/workflows/ci-cd.yml`)

Every push/PR to `master` or `main` runs backend unit/MockMvc tests plus frontend Vitest + Vite build. To enable one-click or push-triggered EC2 deploys:
1. In GitHub **Settings → Secrets and variables → Actions**, add:
   - Secret `AWS_EC2_HOST`: `<EC2_PUBLIC_IP>`
   - Secret `AWS_EC2_USER`: `ubuntu`
   - Secret `AWS_EC2_SSH_KEY`: contents of your `.pem` private key
   - Variable `AWS_EC2_APP_DIR`: path on EC2 (e.g. `~/hcl-7756/medidesk`)
   - Variable `ENABLE_AWS_CD`: `true` (if you want auto-deploy on every push, or leave unset and run **Actions → Deploy to AWS EC2 → Run workflow** manually).
