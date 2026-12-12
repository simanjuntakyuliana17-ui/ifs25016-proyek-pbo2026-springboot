// Pipeline 8 stage sesuai DESKRIPSI-PROYEK PBO 2026.
// Variabel dari "Detail Website" Delcom: URL_REDEPLOY, URL_PROGRESS, DEPLOY_TOKEN, WEBSITE_ID,
// MAVEN_LOCAL_REPO, ARTIFACT_URL (diisi di "Prepare an environment for the run").
pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
    }

    stages {
        stage('1. Checkout') {
            steps {
                checkout scm
            }
        }

        stage('2. Build & Test') {
            steps {
                sh 'if [ -f ./mvnw ]; then chmod +x ./mvnw; ./mvnw -B -Dmaven.repo.local=$MAVEN_LOCAL_REPO clean verify -Pproduction; else mvn -B -Dmaven.repo.local=$MAVEN_LOCAL_REPO clean verify -Pproduction; fi'
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: 'target/surefire-reports/*.xml'
                    archiveArtifacts artifacts: 'target/site/jacoco/**', allowEmptyArchive: true
                }
            }
        }

        stage('3. Trivy') {
            steps {
                sh 'trivy fs --scanners vuln --severity HIGH,CRITICAL --exit-code 1 --skip-dirs target,node_modules,.vaadin .'
            }
        }

        stage('4. SonarQube Analysis') {
            steps {
                withSonarQubeEnv('SonarQube') {
                    sh 'sonar-scanner'
                }
            }
        }

        stage('5. Quality Gate') {
            steps {
                timeout(time: 10, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('6. Package') {
            steps {
                sh '''
                    JAR=$(ls target/*.jar | grep -v original | head -n 1)
                    cp "$JAR" app.jar
                    rm -f latest-app.zip
                    zip -q latest-app.zip app.jar
                '''
            }
        }

        stage('7. Publish') {
            steps {
                archiveArtifacts artifacts: 'latest-app.zip,app.jar', fingerprint: true
                echo "ARTIFACT_URL = ${env.ARTIFACT_URL}"
            }
        }

        stage('8. Deploy') {
            steps {
                sh '''
                    set -e
                    curl -fsS -X POST "$URL_REDEPLOY" \
                         -H "Authorization: Bearer $DEPLOY_TOKEN" \
                         -d "website_id=$WEBSITE_ID" -d "artifact_url=$ARTIFACT_URL"
                    for i in $(seq 1 60); do
                        STATUS=$(curl -fsS -H "Authorization: Bearer $DEPLOY_TOKEN" "$URL_PROGRESS?website_id=$WEBSITE_ID" || true)
                        echo "Status deploy: $STATUS"
                        case "$STATUS" in
                            *SUCCESS*|*DONE*|*FINISHED*) exit 0 ;;
                            *FAILED*|*ERROR*) exit 1 ;;
                        esac
                        sleep 10
                    done
                    echo "Deploy melewati batas waktu"; exit 1
                '''
            }
        }
    }
}
