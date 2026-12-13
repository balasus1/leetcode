#!/usr/bin/env bash
set -euo pipefail

# Zero-dependency Java 21 compilation & execution script for local bootcamp exercises.
# Works cleanly even when Maven/Gradle are not installed on the machine.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT_DIR="/tmp/citi-prep-classes"
rm -rf "$OUT_DIR" && mkdir -p "$OUT_DIR"

echo "=== Compiling Java 21 exercises with --release 21 ==="
JAVA_FILES=$(find "$SCRIPT_DIR/coding-exercises" -name "*.java" ! -name "*PracticeBroken*")

if [ -z "$JAVA_FILES" ]; then
    echo "No Java exercise files found."
    exit 0
fi

javac --release 21 -d "$OUT_DIR" $JAVA_FILES
echo "Compilation succeeded cleanly!"

for cls in $(find "$OUT_DIR" -name "*.class" ! -name "*\$*" | sed "s|$OUT_DIR/||; s|\.class$||; s|/|.|g"); do
    if javap -cp "$OUT_DIR" "$cls" | grep -q "public static void main(java.lang.String\[\])"; then
        echo ""
        echo "--- Running $cls ---"
        java -cp "$OUT_DIR" "$cls"
    fi
done

echo ""
echo "All runnable Java 21 bootcamp exercises executed cleanly."
