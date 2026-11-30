output "namespace" {
  description = "Namespace holding the Release-Trace workloads."
  value       = module.release_trace.namespace
}

output "api_service_name" {
  description = "ClusterIP service that fronts the API."
  value       = module.release_trace.api_service_name
}

output "api_service_port" {
  value = module.release_trace.api_service_port
}
