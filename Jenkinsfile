// ============================================================================
// Jenkinsfile — the CI/CD pipeline (declarative).
// ----------------------------------------------------------------------------
// Jenkins runs this from a copy of the repo (provided by the File System SCM).
// It tests the ALREADY-RUNNING app over the Docker network by service name:
//   backend  -> http://backend:8080      frontend -> http://frontend (nginx :80)
//   selenium -> http://selenium:4444     influxdb -> http://influxdb:8086
//
// Stage names are intentionally clear so they read well in Jenkins and Grafana.
// ============================================================================
pipeline {
  agent any

  options {
    timeout(time: 30, unit: 'MINUTES')    // safety net for a hung build
  }

  environment {
    BACKEND        = 'http://backend:8080'
    FRONTEND       = 'http://frontend'
    SELENIUM       = 'http://selenium:4444'
    ADMIN_EMAIL    = 'admin@ibmec.br'     // seeded at runtime by DataInitializer
    ADMIN_PASSWORD = 'admin123'
  }

  stages {

    // 1) Run the existing backend JUnit tests (surefire). We only RUN them.
    stage('Unit tests') {
      steps {
        sh 'mvn -B test'
      }
      post {
        always { junit 'target/surefire-reports/*.xml' }
      }
    }

    // 2) Make sure at least one course exists so a professor can register.
    //    Idempotent (shared with the standalone selenium/jmeter jobs): if
    //    courses already exist (they do — DataInitializer seeds a few), this
    //    just finds them and moves on.
    stage('Seed course') {
      steps {
        sh 'bash ci/scripts/seed-course.sh'
      }
    }

    // 3) Drive the real UI: register a professor through the frontend.
    stage('Selenium — register professor (UI)') {
      steps {
        dir('ci/selenium') {
          sh 'mvn -B test -DremoteUrl="$SELENIUM" -DbaseUrl="$FRONTEND"'
        }
      }
      post {
        always { junit 'ci/selenium/target/surefire-reports/*.xml' }
      }
    }

    // 4) Small, repeatable smoke load test against a public read-only endpoint.
    stage('JMeter — load test') {
      steps {
        sh 'jmeter -n -t ci/jmeter/courses_smoke.jmx -l ci/jmeter/result.jtl -Jhost=backend -Jport=8080'
      }
      post {
        always { perfReport sourceDataFiles: 'ci/jmeter/result.jtl' }
      }
    }
  }

  // 5) Push build + stage metrics to InfluxDB no matter how the build ended,
  //    so Grafana always has fresh data to chart.
  post {
    always {
      influxDbPublisher selectedTarget: 'jenkins'
    }
  }
}
