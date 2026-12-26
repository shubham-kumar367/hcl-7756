variable "aws_region" {
  description = "AWS region for the EC2 instance"
  type        = string
  default     = "ap-south-1"
}

variable "project_name" {
  description = "Prefix for AWS resource names"
  type        = string
  default     = "medidesk"
}

variable "instance_type" {
  description = "EC2 instance type (t3.small minimum with 2 GB swap; t3.medium recommended)"
  type        = string
  default     = "t3.small"
}

variable "root_volume_gb" {
  description = "Root gp3 EBS disk size in GB (holds Docker images, Maven cache, and MySQL volume)"
  type        = number
  default     = 30
}

variable "key_pair_name" {
  description = "Existing EC2 Key Pair name in the target region for SSH login"
  type        = string
}

variable "allowed_ssh_cidr" {
  description = "Your public IP CIDR allowed to SSH on port 22 (for example 203.0.113.10/32)"
  type        = string
}
