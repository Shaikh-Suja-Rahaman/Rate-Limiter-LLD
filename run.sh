#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"

cd "$ROOT_DIR/src/main/java"

# Clean stale compiled classes from previous runs.
find com -name "*.class" -delete

# Compile all source files so package dependencies are available.
javac $(find com -name "*.java")

# Run the application using fully qualified class name.
java com.ratelimiter.App
