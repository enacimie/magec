#!/bin/bash
# Arm B (deepseek-v4.1-flash) sequential dispatcher. One agent at a time.
cd /home/x/Escritorio/Code/Simploid/paper/evaluation/agent-authoring
exec >> ds-runner.log 2>&1
for n in trial-1-recipes trial-2-reading-log trial-3-plant-care trial-4-gym-log; do
  echo "=== $n start $(date -Is)"
  flock ds.lock -c "cd $n && opencode run -m alibaba/deepseek-v4.1-flash --auto \"\$(cat PROMPT.md)\" > agent-log.txt 2>&1"
  echo "=== $n exit=$? end $(date -Is)"
done
echo "=== all done $(date -Is)"
