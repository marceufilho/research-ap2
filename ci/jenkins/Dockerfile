# Jenkins LTS with Java 21
FROM jenkins/jenkins:lts-jdk21

USER root

# build tools used by the pipeline
RUN apt-get update \
 && apt-get install -y --no-install-recommends maven curl jq unzip \
 && rm -rf /var/lib/apt/lists/*

# Apache JMeter on PATH (CDN, archive fallback)
ARG JMETER_VERSION=5.6.3
RUN ( curl -fsSL --retry 3 --retry-delay 5 --connect-timeout 30 \
        "https://dlcdn.apache.org/jmeter/binaries/apache-jmeter-${JMETER_VERSION}.tgz" -o /tmp/jmeter.tgz \
   || curl -fsSL --retry 3 --retry-delay 5 --connect-timeout 30 \
        "https://archive.apache.org/dist/jmeter/binaries/apache-jmeter-${JMETER_VERSION}.tgz" -o /tmp/jmeter.tgz ) \
 && tar -xzf /tmp/jmeter.tgz -C /opt \
 && rm /tmp/jmeter.tgz \
 && ln -s "/opt/apache-jmeter-${JMETER_VERSION}/bin/jmeter" /usr/local/bin/jmeter

# plugins resolved for this LTS
COPY plugins.txt /usr/share/jenkins/ref/plugins.txt
RUN jenkins-plugin-cli --plugin-file /usr/share/jenkins/ref/plugins.txt

# JCasC kept outside $JENKINS_HOME (a named volume would hide it)
COPY casc.yaml /var/jenkins_conf/casc.yaml
ENV CASC_JENKINS_CONFIG=/var/jenkins_conf/casc.yaml

# skip setup wizard
ENV JAVA_OPTS="-Djenkins.install.runSetupWizard=false"

USER jenkins
