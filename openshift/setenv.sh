#!/bin/sh
# runs when tomcat starts. checks the db settings are set

[ -n "$DB_HOST" ]     || { echo "ReClaim: DB_HOST is not set (see docs/openshift-setup.md)" >&2; exit 1; }
[ -n "$DB_USER" ]     || { echo "ReClaim: DB_USER is not set (see docs/openshift-setup.md)" >&2; exit 1; }
[ -n "$DB_PASSWORD" ] || { echo "ReClaim: DB_PASSWORD is not set (see docs/openshift-setup.md)" >&2; exit 1; }

# defaults for port and name
DB_PORT="${DB_PORT:-3306}"
DB_NAME="${DB_NAME:-reclaim}"
export DB_PORT DB_NAME

# makes smartmatch.properties when the key is set
if [ -n "$GEMINI_API_KEY" ]; then
    { grep -v '^apiKey=' "${CATALINA_BASE:-/usr/local/tomcat}/conf/smartmatch.properties.example"; printf 'apiKey=%s\n' "$GEMINI_API_KEY"; } > "${CATALINA_BASE:-/usr/local/tomcat}/conf/smartmatch.properties"
fi

# lets context.xml read env variables, and sets Manila time
CATALINA_OPTS="$CATALINA_OPTS -Dorg.apache.tomcat.util.digester.PROPERTY_SOURCE=org.apache.tomcat.util.digester.EnvironmentPropertySource -Duser.timezone=Asia/Manila"
export CATALINA_OPTS
