#!/bin/sh
set -eu
cd "$(dirname "$0")"
exec "${JAVA_HOME:+"$JAVA_HOME/bin/"}java" -Dfile.encoding=UTF-8 -jar runtime/seminar.jar
