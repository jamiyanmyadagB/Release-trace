{{- define "release-trace.name" -}}
{{- default .Chart.Name .Values.nameOverride | trunc 63 | trimSuffix "-" -}}
{{- end -}}

{{- define "release-trace.fullname" -}}
{{- if .Values.fullnameOverride -}}
{{- .Values.fullnameOverride | trunc 63 | trimSuffix "-" -}}
{{- else -}}
{{- printf "%s-%s" .Release.Name (include "release-trace.name" .) | trunc 63 | trimSuffix "-" -}}
{{- end -}}
{{- end -}}

{{- define "release-trace.labels" -}}
app.kubernetes.io/name: {{ include "release-trace.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
helm.sh/chart: {{ printf "%s-%s" .Chart.Name .Chart.Version }}
{{- end -}}

{{- define "release-trace.env" -}}
- name: SERVER_PORT
  value: {{ .Values.api.port | quote }}
- name: DATABASE_URL
  valueFrom:
    secretKeyRef:
      name: {{ include "release-trace.fullname" . }}-secrets
      key: DATABASE_URL
- name: POSTGRES_USER
  valueFrom:
    secretKeyRef:
      name: {{ include "release-trace.fullname" . }}-secrets
      key: POSTGRES_USER
- name: POSTGRES_PASSWORD
  valueFrom:
    secretKeyRef:
      name: {{ include "release-trace.fullname" . }}-secrets
      key: POSTGRES_PASSWORD
- name: RABBITMQ_HOST
  value: {{ .Values.config.rabbitmqHost | quote }}
- name: RABBITMQ_PORT
  value: {{ .Values.config.rabbitmqPort | quote }}
- name: RABBITMQ_USER
  valueFrom:
    secretKeyRef:
      name: {{ include "release-trace.fullname" . }}-secrets
      key: RABBITMQ_USER
- name: RABBITMQ_PASSWORD
  valueFrom:
    secretKeyRef:
      name: {{ include "release-trace.fullname" . }}-secrets
      key: RABBITMQ_PASSWORD
- name: JWT_SIGNING_SECRET
  valueFrom:
    secretKeyRef:
      name: {{ include "release-trace.fullname" . }}-secrets
      key: JWT_SIGNING_SECRET
- name: FRONTEND_ORIGIN
  value: {{ .Values.config.frontendOrigin | quote }}
- name: REFRESH_COOKIE_SECURE
  value: {{ .Values.config.cookieSecure | quote }}
- name: DEV_SAMPLE_EVENTS
  value: {{ .Values.config.devSampleEvents | quote }}
{{- end -}}
