#!/bin/sh

# Gradle wrapper launcher for Kazetsumi. The build itself runs in the Gradle daemon,
# whose memory is set in gradle.properties (and capped in ~/.gradle/gradle.properties).
DEFAULT_JVM_OPTS="-Xmx64m -Xms64m"

APP_HOME=$(cd "$(dirname "$0")" && pwd)
CLASSPATH=$APP_HOME/gradle/wrapper/gradle-wrapper.jar

if [ -n "$JAVA_HOME" ]; then
    JAVACMD="$JAVA_HOME/bin/java"
else
    JAVACMD="java"
fi

exec "$JAVACMD" $DEFAULT_JVM_OPTS \
    -classpath "$CLASSPATH" \
    org.gradle.wrapper.GradleWrapperMain "$@"
