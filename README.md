# Cronos, Distributed Job Scheduler

Cronos is a Java 17 and Spring Boot distributed job scheduler backed by PostgreSQL. The application exposes a REST API and dashboard and runs shell commands on worker threads.

## Features

- Five and six field cron expressions and one-time jobs
- Priority ordering, retries, execution history, and worker heartbeats
- PostgreSQL `FOR UPDATE SKIP LOCKED` claims for multi-node execution
- REST endpoints and a browser dashboard
- Docker image that runs as an unprivileged Linux user
- Terraform starter infrastructure for ECS Fargate, RDS PostgreSQL, ECR, an Application Load Balancer, Secrets Manager, and CloudWatch Logs

## Local run

Requirements: Java 17, Maven 3.8+, and PostgreSQL 14 or later.

Set database configuration with Spring's standard environment variables, or use the local defaults in `src/main/resources/application.yml`:

```sh
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/cronos
export SPRING_DATASOURCE_USERNAME=postgres
export SPRING_DATASOURCE_PASSWORD=postgres
mvn spring-boot:run
```

The dashboard and API start on `http://localhost:8080`. The app applies Flyway migrations at startup.

## Container run

```sh
docker build -t cronos:local .
docker run --rm -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/cronos \
  -e SPRING_DATASOURCE_USERNAME=postgres \
  -e SPRING_DATASOURCE_PASSWORD=postgres \
  cronos:local
```

The image uses Java 17, includes `curl` for container health checks, and runs the application as UID 10001. Do not use local database credentials in a shared environment.

## AWS deployment with Terraform

The AWS files create a VPC with public load-balancer subnets, private ECS and database subnets, one NAT gateway for private task egress, a private encrypted RDS PostgreSQL instance, an ECR repository, an ECS Fargate service, an ALB, a Secrets Manager secret, and a CloudWatch log group.

The ALB is restricted to `allowed_cidr_blocks`. Set that to your trusted public IP as a `/32`; the sample CIDR in the example file is documentation-only. Cronos currently has no application-level authentication, and its API can create shell commands. Keep the ALB restricted to trusted operators and schedule only trusted commands. This setup is intended as a single-tenant project deployment, not a public multi-tenant scheduler. Add an ACM certificate and set `certificate_arn` to use HTTPS. Without a certificate, the ALB uses HTTP but still applies the IP allow-list.

### Prerequisites

- AWS CLI configured for an account with permissions to create VPC, ECS, ECR, RDS, ALB, IAM, Secrets Manager, and CloudWatch resources
- Terraform 1.6 or later
- Docker
- An encrypted remote Terraform state backend for shared or production use. Terraform state includes the database password even though Terraform marks it sensitive.

### Provision and deploy

1. Configure the deployment inputs:

   ```sh
   cd infra/aws
   cp terraform.tfvars.example terraform.tfvars
   ```

   Edit `terraform.tfvars`: replace the sample CIDR with your trusted public IP/CIDR, replace the sample database password with a unique password, and optionally set an ACM certificate ARN. Keep `terraform.tfvars` and Terraform state private; `.gitignore` excludes them.

2. Create the infrastructure with the service scaled to zero so ECS does not try to start an image before it has been pushed:

   ```sh
   terraform init
   terraform apply -var='desired_count=0'
   ```

3. Build and push the application image:

   ```sh
   cd ../..
   AWS_REGION=us-east-1
   ECR_REPOSITORY=$(terraform -chdir=infra/aws output -raw ecr_repository_url)
   aws ecr get-login-password --region "$AWS_REGION" | docker login --username AWS --password-stdin "$(echo "$ECR_REPOSITORY" | cut -d/ -f1)"
   docker build -t "$ECR_REPOSITORY:latest" .
   docker push "$ECR_REPOSITORY:latest"
   ```

   Set `AWS_REGION` to the same value as `aws_region` in `terraform.tfvars` if you changed the default.

4. Start two ECS tasks and read the URL:

   ```sh
   terraform -chdir=infra/aws apply -var='desired_count=2'
   terraform -chdir=infra/aws output -raw application_url
   ```

   Check `/actuator/health` and then open the dashboard at the returned URL. When publishing a new image to the mutable `latest` tag, force ECS to pull it again:

   ```sh
   aws ecs update-service \
     --cluster "$(terraform -chdir=infra/aws output -raw ecs_cluster_name)" \
     --service "$(terraform -chdir=infra/aws output -raw ecs_service_name)" \
     --force-new-deployment \
     --region "$AWS_REGION"
   ```

The ECS tasks run in private subnets and receive no public IP. The single NAT gateway keeps the starter setup simpler and less costly, but is an egress availability dependency shared by both private subnets. For higher availability, use one NAT gateway per availability zone. RDS is private, encrypted at rest, and accepts PostgreSQL traffic only from the ECS security group.

### Teardown

RDS deletion protection is on by default. To intentionally remove the stack, first run `terraform apply -var='db_deletion_protection=false'`, then `terraform destroy`. This deletes the database and its data; the Secrets Manager secret enters its configured recovery window.

## Configuration

Spring configuration is environment-driven. Key values are `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, and `CRONOS_LOG_LEVEL`. Scheduler and worker timing and pool size settings remain configurable in `application.yml`.

## REST API

```text
GET    /api/v1/jobs
GET    /api/v1/jobs/{id}
POST   /api/v1/jobs
PUT    /api/v1/jobs/{id}
DELETE /api/v1/jobs/{id}
POST   /api/v1/jobs/{id}/pause
POST   /api/v1/jobs/{id}/resume
POST   /api/v1/jobs/{id}/trigger
GET    /api/v1/executions
GET    /api/v1/executions/{id}
GET    /api/v1/jobs/{id}/executions
GET    /api/v1/workers
GET    /api/v1/workers/{id}
```
