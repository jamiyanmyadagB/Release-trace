locals {
  labels = {
    "app.kubernetes.io/part-of"    = "release-trace"
    "app.kubernetes.io/managed-by" = "terraform"
    "release-trace.io/environment" = var.environment
  }
}

resource "kubernetes_namespace_v1" "this" {
  metadata {
    name   = var.namespace
    labels = local.labels
  }
}

resource "kubernetes_secret_v1" "app" {
  metadata {
    name      = "release-trace-secrets"
    namespace = kubernetes_namespace_v1.this.metadata[0].name
    labels    = local.labels
  }

  type = "Opaque"
  data = {
    DATABASE_URL          = var.database_url
    POSTGRES_USER         = var.postgres_username
    POSTGRES_PASSWORD     = var.postgres_password
    RABBITMQ_USER         = var.rabbitmq_username
    RABBITMQ_PASSWORD     = var.rabbitmq_password
    JWT_SIGNING_SECRET    = var.jwt_signing_secret
    GITHUB_WEBHOOK_SECRET = var.github_webhook_secret
    GITLAB_WEBHOOK_TOKEN  = var.gitlab_webhook_token
  }
}

resource "kubernetes_config_map_v1" "app" {
  metadata {
    name      = "release-trace-config"
    namespace = kubernetes_namespace_v1.this.metadata[0].name
    labels    = local.labels
  }

  data = {
    SERVER_PORT                 = "8080"
    RABBITMQ_HOST               = var.rabbitmq_host
    RABBITMQ_PORT               = "5672"
    FRONTEND_ORIGIN             = var.frontend_origin
    REFRESH_COOKIE_SECURE       = "true"
    DEV_SAMPLE_EVENTS           = "false"
    JAVA_TOOL_OPTIONS           = "-XX:MaxRAMPercentage=75 -XX:+UseContainerSupport"
  }
}

resource "kubernetes_deployment_v1" "api" {
  metadata {
    name      = "release-trace-api"
    namespace = kubernetes_namespace_v1.this.metadata[0].name
    labels    = merge(local.labels, { "app.kubernetes.io/name" = "release-trace-api" })
  }

  spec {
    replicas = var.api_replicas

    selector {
      match_labels = { "app.kubernetes.io/name" = "release-trace-api" }
    }

    template {
      metadata {
        labels = merge(local.labels, { "app.kubernetes.io/name" = "release-trace-api" })
        annotations = {
          "prometheus.io/scrape" = "true"
          "prometheus.io/path"   = "/actuator/prometheus"
          "prometheus.io/port"   = "8080"
        }
      }

      spec {
        security_context {
          run_as_non_root = true
          seccomp_profile {
            type = "RuntimeDefault"
          }
        }

        container {
          name              = "api"
          image             = var.api_image
          image_pull_policy = "IfNotPresent"

          port {
            name           = "http"
            container_port = 8080
          }

          env_from {
            config_map_ref { name = kubernetes_config_map_v1.app.metadata[0].name }
          }
          env_from {
            secret_ref { name = kubernetes_secret_v1.app.metadata[0].name }
          }

          readiness_probe {
            http_get {
              path = "/actuator/health/readiness"
              port = 8080
            }
            initial_delay_seconds = 30
            period_seconds        = 10
            failure_threshold     = 6
          }

          liveness_probe {
            http_get {
              path = "/actuator/health/liveness"
              port = 8080
            }
            initial_delay_seconds = 60
            period_seconds        = 20
            failure_threshold     = 4
          }

          resources {
            requests = { cpu = "200m", memory = "384Mi" }
            limits   = { cpu = "1", memory = "768Mi" }
          }

          security_context {
            allow_privilege_escalation = false
            read_only_root_filesystem  = true
            capabilities {
              drop = ["ALL"]
            }
          }
        }
      }
    }
  }
}

resource "kubernetes_deployment_v1" "worker" {
  metadata {
    name      = "release-trace-worker"
    namespace = kubernetes_namespace_v1.this.metadata[0].name
    labels    = merge(local.labels, { "app.kubernetes.io/name" = "release-trace-worker" })
  }

  spec {
    replicas = var.worker_replicas

    selector {
      match_labels = { "app.kubernetes.io/name" = "release-trace-worker" }
    }

    template {
      metadata {
        labels = merge(local.labels, { "app.kubernetes.io/name" = "release-trace-worker" })
      }

      spec {
        security_context {
          run_as_non_root = true
          seccomp_profile {
            type = "RuntimeDefault"
          }
        }

        container {
          name              = "worker"
          image             = var.worker_image
          image_pull_policy = "IfNotPresent"

          env_from {
            config_map_ref { name = kubernetes_config_map_v1.app.metadata[0].name }
          }
          env_from {
            secret_ref { name = kubernetes_secret_v1.app.metadata[0].name }
          }

          resources {
            requests = { cpu = "100m", memory = "256Mi" }
            limits   = { cpu = "500m", memory = "512Mi" }
          }

          security_context {
            allow_privilege_escalation = false
            read_only_root_filesystem  = true
            capabilities {
              drop = ["ALL"]
            }
          }
        }
      }
    }
  }
}

resource "kubernetes_service_v1" "api" {
  metadata {
    name      = "release-trace-api"
    namespace = kubernetes_namespace_v1.this.metadata[0].name
    labels    = merge(local.labels, { "app.kubernetes.io/name" = "release-trace-api" })
  }

  spec {
    selector = { "app.kubernetes.io/name" = "release-trace-api" }
    port {
      name        = "http"
      port        = 8080
      target_port = 8080
    }
    type = "ClusterIP"
  }
}

resource "kubernetes_ingress_v1" "api" {
  count = var.ingress_host == "" ? 0 : 1

  metadata {
    name      = "release-trace-api"
    namespace = kubernetes_namespace_v1.this.metadata[0].name
    labels    = local.labels
    annotations = {
      "nginx.ingress.kubernetes.io/limit-rps" = "20"
    }
  }

  spec {
    rule {
      host = var.ingress_host
      http {
        path {
          path      = "/api"
          path_type = "Prefix"
          backend {
            service {
              name = kubernetes_service_v1.api.metadata[0].name
              port { number = 8080 }
            }
          }
        }
      }
    }
  }
}
