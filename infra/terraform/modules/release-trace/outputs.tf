output "namespace" {
  value = kubernetes_namespace_v1.this.metadata[0].name
}

output "api_service_name" {
  value = kubernetes_service_v1.api.metadata[0].name
}

output "api_service_port" {
  value = kubernetes_service_v1.api.spec[0].port[0].port
}
