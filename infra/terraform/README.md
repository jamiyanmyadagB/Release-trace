# Terraform — Release-Trace on Kubernetes

Modular IaC for the API, worker, configuration, secret, and service that the Helm
chart also describes. Terraform is the cloud/cluster path; the Helm chart stays
the hand-off artifact for teams that deploy with `helm upgrade`.

```
infra/terraform/
├── versions.tf          Terraform + provider pinning, local backend
├── main.tf              provider + module call
├── variables.tf         root inputs (images, replicas, secrets)
├── outputs.tf           namespace, API service name/port
├── modules/release-trace/   namespace, secret, configmap, deployments, service, ingress
└── envs/dev/            dev environment entrypoint
```

## Rules

- `terraform validate` and `terraform plan` only. **Never `terraform apply`** from this
  repository; a human approves changes against a real cluster.
- Never commit `terraform.tfvars`, `*.tfstate`, or plan files. `.gitignore` covers them.
- Secrets come from `TF_VAR_*` environment variables:

```bash
export TF_VAR_postgres_password='...'
export TF_VAR_rabbitmq_password='...'
export TF_VAR_jwt_signing_secret="$(openssl rand -base64 32)"
```

## Commands

```bash
cd infra/terraform
terraform init -backend=false      # provider download only, no state
terraform validate
terraform fmt -check -recursive

cd envs/dev
terraform init
terraform validate
terraform plan                     # review only
```

`kube_context` defaults to `docker-desktop`; point it at a disposable local
cluster. The dev environment's image references are placeholders — replace them
with the registry tags produced by CI before planning against a real cluster.

## Validate/plan status

`terraform` is not installed on the development machine this work was verified
on, so `terraform validate` / `terraform plan` were **not run** there. The
commands above are the exact checks to run once the CLI is available. This is
recorded as UNVERIFIED in `docs/VERIFICATION_LOG.md`.
