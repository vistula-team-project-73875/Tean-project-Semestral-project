#!/bin/bash
set -e
cd "$(dirname "$0")"
if [ ! -f target/financeflow-1.0.0.jar ] || [ -n "$(find src/main pom.xml -newer target/financeflow-1.0.0.jar -print -quit)" ]; then
  ./mvnw package
fi
echo "FinanceFlow: http://127.0.0.1:8080/ (Ctrl+C to stop)"
(
  for attempt in {1..30}; do
    if curl -fs http://127.0.0.1:8080/ >/dev/null; then
      open http://127.0.0.1:8080/
      exit
    fi
    sleep 1
  done
) &
exec java -jar target/financeflow-1.0.0.jar
