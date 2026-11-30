// Release-Trace Jenkins pipeline.
// Jenkins owns port 8080 on this machine, so the API is published on 8081.
// Credentials are injected by Jenkins (jwt-signing-secret, webhook secrets) and
// are never written to the workspace or archived as artifacts.

pipeline {
    agent any

    options {
        timestamps()
        timeout(time: 45, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20'))
        disableConcurrentBuilds()
    }

    environment {
        API_PORT       = '8081'
        FRONTEND_PORT  = '5173'
        GITLEAKS_IMAGE = 'zricethezav/gitleaks:v8.21.2'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                sh 'git rev-parse --short HEAD'
            }
        }

        stage('Secret scan') {
            steps {
                sh '''
                    docker run --rm -v "$WORKSPACE:/repo" -w /repo \
                        "$GITLEAKS_IMAGE" detect --source=/repo --config=/repo/.gitleaks.toml --redact -v
                '''
            }
        }

        stage('Backend verify') {
            steps {
                dir('backend') {
                    sh 'mvn -B -Dstart-class=com.releasetrace.ReleaseTraceApplication verify'
                }
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: 'backend/target/surefire-reports/*.xml'
                }
            }
        }

        stage('Frontend check') {
            steps {
                dir('frontend') {
                    sh 'npm ci'
                    sh 'npm run check'
                }
            }
        }

        stage('Compose validation') {
            steps {
                sh 'docker compose -f docker-compose.yml config -q'
                sh 'docker compose -f docker-compose.full.yml config -q'
                sh 'docker compose -f docker-compose.full.yml -f docker-compose.monitoring.yml config -q'
            }
        }

        stage('Build images') {
            steps {
                sh 'docker compose -f docker-compose.full.yml build'
            }
        }

        stage('Smoke test') {
            steps {
                sh '''
                    set -eu
                    docker compose -f docker-compose.full.yml up -d
                    for attempt in $(seq 1 60); do
                        if curl -fsS "http://localhost:${API_PORT}/actuator/health/readiness" >/dev/null 2>&1 \
                           && curl -fsS "http://localhost:${FRONTEND_PORT}/healthz" >/dev/null 2>&1; then
                            echo "stack responded after ${attempt} attempt(s)"
                            exit 0
                        fi
                        sleep 5
                    done
                    docker compose -f docker-compose.full.yml ps
                    docker compose -f docker-compose.full.yml logs --tail 200
                    exit 1
                '''
            }
        }
    }

    post {
        always {
            sh 'docker compose -f docker-compose.full.yml down -v || true'
            archiveArtifacts artifacts: 'backend/target/*.jar', allowEmptyArchive: true, fingerprint: true
        }
        failure {
            echo 'Pipeline failed — see stage logs. Do not deploy this build.'
        }
    }
}
