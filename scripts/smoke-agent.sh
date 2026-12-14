#!/usr/bin/env bash
# Start a real Weaver-Girl sample agent with its management API on 19430, for a console demo.
# Requires the weaver-girl repository checked out beside this one.
set -euo pipefail
WG="${WEAVER_GIRL:-../weaver-girl}"
[ -d "$WG" ] || { echo "missing $WG (set WEAVER_GIRL)" >&2; exit 1; }
(cd "$WG" && ./mvnw -q -pl weaver-girl-sample dependency:build-classpath \
  -Dmdep.outputFile=/tmp/wgc-agent/sample.cp)
mkdir -p /tmp/wgc-agent
cat > /tmp/wgc-agent/agent.yml <<'YML'
apiPort: 19430
plugins: ${WG}/weaver-girl-agent/target/plugins
YML
sed -i "s|\${WG}|$WG|g" /tmp/wgc-agent/agent.yml
(cd "$WG" && setsid java -javaagent:weaver-girl-agent/target/weaver-girl-agent-1.1.0.jar=config=/tmp/wgc-agent/agent.yml \
  -Dsample.port=18110 -cp "weaver-girl-sample/target/classes:$(cat /tmp/wgc-agent/sample.cp)" \
  com.github.cc11001100.weavergirl.sample.app.SampleApplication --no-demo \
  > /tmp/wgc-agent/app.log 2>&1 < /dev/null &)
echo "starting the sample agent; poll http://127.0.0.1:19430/status until it answers"
