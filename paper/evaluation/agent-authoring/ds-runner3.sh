#!/bin/bash
# Round 2, arm B (deepseek-v4.1-flash): sequential dispatcher, p2-ds-* workspaces.
cd /home/x/Escritorio/Code/Simploid/paper/evaluation/agent-authoring
exec >> ds-runner3.log 2>&1
for n in p2-ds-trial-1-recipes p2-ds-trial-2-reading-log p2-ds-trial-3-plant-care p2-ds-trial-4-gym-log; do
  echo "=== $n start $(date -Is)"
  flock ds3.lock -c "cd $n && opencode run -m alibaba/deepseek-v4.1-flash --auto \"\$(cat PROMPT.md)\" > agent-log.txt 2>&1"
  echo "=== $n exit=$? end $(date -Is)"
done
echo "=== all done $(date -Is)"
