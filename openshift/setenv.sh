#!/bin/sh
# Tomcat's catalina.sh runs this file at start-up (see docs/openshift-setup.md).
#  1. It stops Tomcat with a clear message if a required OpenShift setting is missing.
#  2. It lets conf/context.xml read ${DB_HOST}, ${DB_PORT}, ${DB_NAME}, ${DB_USER} and ${DB_PASSWORD}
#     straight from the environment. The password is deliberately not passed as a Java option:
#     Tomcat prints its Java options in the log, and anyone in the project can read the log.

[ -n "$DB_HOST" ]     || { echo "ReClaim: DB_HOST is not set (see docs/openshift-setup.md)" >&2; exit 1; }
[ -n "$DB_USER" ]     || { echo "ReClaim: DB_USER is not set (see docs/openshift-setup.md)" >&2; exit 1; }
[ -n "$DB_PASSWORD" ] || { echo "ReClaim: DB_PASSWORD is not set (see docs/openshift-setup.md)" >&2; exit 1; }

# The two optional settings get their defaults here, so context.xml can always read them.
DB_PORT="${DB_PORT:-3306}"
DB_NAME="${DB_NAME:-reclaim}"
export DB_PORT DB_NAME

# Smart Match (optional). If GEMINI_API_KEY is set, build conf/smartmatch.properties from the image's copy of
# smartmatch.properties.example plus the key. The key is only ever written into that file, never printed.
# Without the variable no file is made, and Smart Match stays off.
if [ -n "$GEMINI_API_KEY" ]; then
    { grep -v '^apiKey=' "${CATALINA_BASE:-/usr/local/tomcat}/conf/smartmatch.properties.example"; printf 'apiKey=%s\n' "$GEMINI_API_KEY"; } > "${CATALINA_BASE:-/usr/local/tomcat}/conf/smartmatch.properties"
fi

# The environment property source makes ${...} in context.xml read environment variables.
# The container runs in UTC, so user.timezone makes the site use Manila time (report dates, the date check).
CATALINA_OPTS="$CATALINA_OPTS -Dorg.apache.tomcat.util.digester.PROPERTY_SOURCE=org.apache.tomcat.util.digester.EnvironmentPropertySource -Duser.timezone=Asia/Manila"
export CATALINA_OPTS
