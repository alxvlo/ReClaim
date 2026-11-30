# ReClaim for OpenShift (docs/openshift-setup.md). OpenShift builds this file straight from the Git repo.
FROM docker.io/library/tomcat:9.0-jdk17-temurin

# 1. The MySQL driver goes in Tomcat's lib folder (the pool is created by Tomcat, not by the app)
ADD https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/9.4.0/mysql-connector-j-9.4.0.jar /usr/local/tomcat/lib/

# 2. Copy the site in, then compile the Java with the same settings as the Ant build
COPY web /usr/local/tomcat/webapps/ROOT
COPY src/java /build/src
RUN javac -encoding UTF-8 --release 17 \
    -cp "/usr/local/tomcat/lib/servlet-api.jar:/usr/local/tomcat/webapps/ROOT/WEB-INF/lib/gson-2.13.1.jar" \
    -d /usr/local/tomcat/webapps/ROOT/WEB-INF/classes $(find /build/src -name '*.java') \
 && rm -rf /build

# 3. The database settings, read from OpenShift environment variables. The AI settings template is copied in too:
#    setenv.sh turns it into conf/smartmatch.properties when a GEMINI_API_KEY is set (no key: Smart Match stays off).
COPY openshift/context.xml /usr/local/tomcat/conf/context.xml
COPY openshift/setenv.sh /usr/local/tomcat/bin/setenv.sh
COPY smartmatch.properties.example /usr/local/tomcat/conf/smartmatch.properties.example

# 4. OpenShift runs the container as a random user in group 0, so let group 0 write
RUN chgrp -R 0 /usr/local/tomcat && chmod -R g=u /usr/local/tomcat

EXPOSE 8080
