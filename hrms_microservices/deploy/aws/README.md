# AWS demo deployment (EC2 + Docker Compose)

This template targets **ap-south-1 (Mumbai)**. It creates one Amazon Linux 2023 EC2 instance, a public VPC/subnet, HTTP-only security group, encrypted 30 GiB root disk, and an instance role for Systems Manager Session Manager. Docker Compose builds the React frontend, gateway, Eureka server, HRMS database API, payroll API, and a MySQL container. MySQL data is kept in a named Docker volume on the EC2 EBS disk.

The template defaults to **m7i-flex.large** (8 GiB RAM), which suits four JVM services plus MySQL. In the AWS Console, confirm it is marked Free tier eligible for your account and region before creating the stack; Free Tier benefits vary by account. This demo creates an EC2 instance, public IPv4 address, and EBS disk. It creates no RDS instance or load balancer.

## Create the demo

1. In the AWS Console, select **Asia Pacific (Mumbai), ap-south-1**.
2. Open CloudFormation and create a stack using hrms_microservices/deploy/aws/ec2-demo.yaml.
3. Keep defaults unless you want to change the instance type.
4. Wait for bootstrap to finish. The stack output may show the IP before image builds finish.
5. Open FrontendUrl. On the instance, /opt/hrms/DEPLOYMENT_READY is created once Compose starts the services. If it is missing, connect through Systems Manager Session Manager and read /var/log/hrms-user-data.log.

The template opens only port 80 to the internet and does not open SSH. Use Session Manager for admin access. The Compose network keeps MySQL and service ports private; only Nginx exposes port 80. The frontend uses same-origin /api requests, which Nginx proxies to the gateway.

## Database and shutdown

At first boot, the instance generates separate MySQL root/app passwords and writes them to /opt/hrms/.env with mode 0600. Compose initializes hrms_db and hrms_payroll. MySQL data persists in the Docker named volume across container and instance restarts. Back it up before deleting the EC2 instance; the template deletes its EBS root volume with the instance.

This is an HTTP demo by public IP. Add a domain and HTTPS before using real employee or login data. To stop AWS charges, delete the CloudFormation stack after backing up data you need.
