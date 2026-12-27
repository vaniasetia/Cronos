variable "aws_region" {
  description = "AWS region for the Cronos deployment."
  type        = string
  default     = "us-east-1"
}

variable "project_name" {
  description = "Short name used to tag and name Cronos resources."
  type        = string
  default     = "cronos"
}

variable "allowed_cidr_blocks" {
  description = "Client IPv4 CIDRs allowed to reach the dashboard and API through the ALB. Set this to a trusted address, for example your public IP with /32."
  type        = list(string)
  validation {
    condition     = length(var.allowed_cidr_blocks) > 0
    error_message = "At least one trusted client CIDR is required; do not expose the unauthenticated shell-job API publicly."
  }
}

variable "certificate_arn" {
  description = "Optional ACM certificate ARN. When set, the ALB listens on HTTPS 443; otherwise it uses HTTP 80 restricted to allowed_cidr_blocks."
  type        = string
  default     = null
  nullable    = true
}

variable "db_name" {
  description = "PostgreSQL database name."
  type        = string
  default     = "cronos"
}

variable "db_username" {
  description = "PostgreSQL application username."
  type        = string
  default     = "cronos_app"
}

variable "db_password" {
  description = "PostgreSQL password. Supply through TF_VAR_db_password or an untracked tfvars file."
  type        = string
  sensitive   = true
}

variable "desired_count" {
  description = "Number of Cronos application and worker tasks. Use 0 for the first infrastructure apply, push the image, then apply with 2 or more."
  type        = number
  default     = 0
}

variable "db_instance_class" {
  description = "RDS instance class."
  type        = string
  default     = "db.t4g.micro"
}

variable "db_deletion_protection" {
  description = "Protect the RDS instance from accidental deletion. Set false only for an intentional teardown."
  type        = bool
  default     = true
}

variable "app_cpu" {
  description = "Fargate task CPU units."
  type        = number
  default     = 1024
}

variable "app_memory" {
  description = "Fargate task memory in MiB."
  type        = number
  default     = 2048
}
