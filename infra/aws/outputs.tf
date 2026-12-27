output "ecr_repository_url" {
  value = aws_ecr_repository.app.repository_url
}

output "ecs_cluster_name" {
  value = aws_ecs_cluster.main.name
}

output "ecs_service_name" {
  value = aws_ecs_service.app.name
}

output "application_url" {
  value = "${var.certificate_arn == null ? "http" : "https"}://${aws_lb.app.dns_name}"
}

output "database_endpoint" {
  value = aws_db_instance.main.address
}
