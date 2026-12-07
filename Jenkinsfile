// Release-Trace Jenkins pipeline.
// Jenkins owns port 8080 on this machine, so the API is published on 8081.
pipeline {
    agent any

    options {
        timestamps()
        timeout(time: 45, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20'))
        disableConcurrentBuilds()
    }

    environment {
        API_PORT      = '8081'
        FRONTEND_PORT = '5173'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                sh 'git rev-parse --short HEAD'
            }
        }

        stage('Backend Build & Test') {
            steps {
                dir('backend') {
                    sh 'mvn -B verify'
                }
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: 'backend/target/surefire-reports/*.xml'
                }
            }
        }

        stage('Frontend Check & Build') {
            steps {
                dir('frontend') {
                    sh 'npm ci'
                    sh 'npm run check'
                    sh 'npm run build'
                }
            }
        }

        stage('Docker Image / Compose Validation') {
            steps {
                sh 'docker compose -f docker-compose.yml config -q'
                sh 'docker compose -f docker-compose.yml -f services/docker-compose.monitoring.yml config -q'
            }
        }

        stage('Post-build Test / Artifact Reporting') {
            steps {
                archiveArtifacts artifacts: 'backend/target/*.jar', allowEmptyArchive: true, fingerprint: true
            }
        }
    }

    post {
        always {
            echo "API published on port ${API_PORT}; Jenkins remains on 8080."
        }
        failure {
            echo 'Pipeline failed - see stage logs. Do not deploy this build.'
        }
    }
}
EOF