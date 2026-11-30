# ReClaim image for OpenShift
FROM docker.io/library/tomcat:9.0-jdk17-temurin

# 1. MySQL driver
ADD https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/9.4.0/mysql-connector-j-9.4.0.jar /usr/local/tomcat/lib/

# 2. Copy the site in and compile the Java
COPY web /usr/local/tomcat/webapps/ROOT
# remove the WAR's own pool and driver
RUN rm -f /usr/local/tomcat/webapps/ROOT/META-INF/context.xml /usr/local/tomcat/webapps/ROOT/WEB-INF/lib/mysql-connector-j-*.jar
COPY src/java /build/src
RUN javac -encoding UTF-8 --release 17 \
    -cp "/usr/local/tomcat/lib/servlet-api.jar:/usr/local/tomcat/webapps/ROOT/WEB-INF/lib/gson-2.13.1.jar" \
    -d /usr/local/tomcat/webapps/ROOT/WEB-INF/classes $(find /build/src -name '*.java') \
 && rm -rf /build

# 3. DB settings and the Smart Match template
COPY openshift/context.xml /usr/local/tomcat/conf/context.xml
COPY openshift/setenv.sh /usr/local/tomcat/bin/setenv.sh
COPY smartmatch.properties.example /usr/local/tomcat/conf/smartmatch.properties.example

# 4. Let group 0 write
RUN chgrp -R 0 /usr/local/tomcat && chmod -R g=u /usr/local/tomcat

EXPOSE 8080
