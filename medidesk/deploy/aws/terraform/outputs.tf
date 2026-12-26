output "ec2_public_ip" {
  description = "Public IPv4 address of the MediDesk EC2 instance"
  value       = aws_instance.medidesk.public_ip
}

output "app_url" {
  description = "MediDesk web URL once containers finish booting"
  value       = "http://${aws_instance.medidesk.public_ip}"
}

output "ssh_command" {
  description = "SSH login command"
  value       = "ssh -i /path/to/${var.key_pair_name}.pem ubuntu@${aws_instance.medidesk.public_ip}"
}

output "mailpit_tunnel_command" {
  description = "SSH tunnel to view Mailpit inbox securely on your laptop"
  value       = "ssh -N -L 8025:127.0.0.1:8025 -i /path/to/${var.key_pair_name}.pem ubuntu@${aws_instance.medidesk.public_ip}"
}
