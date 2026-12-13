#!/bin/bash
# Arm B (deepseek-v4.1-flash) sequential dispatcher, isolated ds-* workspaces.
cd /home/x/Escritorio/Code/Simploid/paper/evaluation/agent-authoring
exec >> ds-runner2.log 2>&1
for n in ds-trial-1-recipes ds-trial-2-reading-log ds-trial-3-plant-care ds-trial-4-gym-log; do
  echo "=== $n start $(date -Is)"
  flock ds.lock -c "cd $n && opencode run -m alibaba/deepseek-v4.1-flash --auto \"\$(cat PROMPT.md)\" > agent-log.txt 2>&1"
  echo "=== $n exit=$? end $(date -Is)"
done
echo "=== all done $(date -Is)"
