pipeline {
  agent any
  environment { APP = 'devops-lab' }
  stages {
    stage('Checkout') {
      steps {
        checkout scm
        script { env.TAG = sh(script: 'git rev-parse --short HEAD', returnStdout: true).trim() }
      }
    }
    stage('Test & Build') { steps { sh 'chmod +x gradlew && ./gradlew --no-daemon clean test bootJar' } }
    stage('Docker Build') { steps { sh 'docker build -t $APP:$TAG .' } }
    stage('Deploy') {
      steps {
        sh 'docker rm -f $APP || true'
        sh 'docker run -d --name $APP -p 8088:8088 --restart unless-stopped $APP:$TAG'
      }
    }
  }
  post { failure { echo "배포 실패: 이전 태그로 롤백하세요" } }
}
