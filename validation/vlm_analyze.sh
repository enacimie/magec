#!/bin/bash
set -e

SCREENSHOT="$1"
TREE_XML="$2"
OUTPUT="$3"
MODEL="${4:-alibaba/qwen3.7-plus}"

if [ -z "$SCREENSHOT" ] || [ -z "$OUTPUT" ]; then
    echo "Usage: vlm_analyze.sh <screenshot.png> [tree.xml] <output.json> [model]"
    exit 1
fi

TREE_CONTEXT=""
if [ -n "$TREE_XML" ] && [ -f "$TREE_XML" ]; then
    TREE_CONTEXT="

Here is the accessibility tree (uiautomator dump) for reference:
$(cat "$TREE_XML")"
fi

PROMPT="You are an accessibility expert auditor. Analyze this Android app screenshot for WCAG 2.2 AA conformance.

Check for:
1. Color contrast (text vs background, minimum 4.5:1 for normal text, 3:1 for large text)
2. Touch target sizes (minimum 48x48dp for interactive elements)
3. Visual hierarchy and focus indicators
4. Text readability and font sizes
5. Icon clarity and labeling
6. Layout issues that could affect screen reader navigation
7. Error state visibility
8. Consistent spacing and alignment
$TREE_CONTEXT

Respond ONLY with valid JSON in this exact format:
{
  \"screen\": \"<screen name or description>\",
  \"overall_score\": <1-10>,
  \"wcag_aa_pass\": <true|false>,
  \"findings\": [
    {
      \"rule\": \"<WCAG criterion, e.g. 1.4.3 Contrast Minimum>\",
      \"level\": \"<A|AA|AAA>\",
      \"severity\": \"<error|warning|info>\",
      \"description\": \"<what is wrong>\",
      \"location\": \"<where on screen>\",
      \"suggestion\": \"<how to fix>\"
    }
  ],
  \"positive_observations\": [\"<things done well>\"]
}"

echo "  Calling VLM ($MODEL)..."
RESULT=$(opencode run -m "$MODEL" -f "$SCREENSHOT" --format json "$PROMPT" 2>/dev/null)

if [ -z "$RESULT" ]; then
    echo "  [!] VLM returned empty result"
    echo '{"error": "VLM returned empty result"}' > "$OUTPUT"
    exit 1
fi

echo "$RESULT" | python3 -c "
import sys, json

raw = sys.stdin.read()
text_parts = []
for line in raw.strip().splitlines():
    try:
        ev = json.loads(line)
        if isinstance(ev, dict) and ev.get('type') == 'text':
            part = ev.get('part', {})
            text_parts.append(part.get('text', ''))
    except json.JSONDecodeError:
        continue

text = ''.join(text_parts)
start = text.find('{')
end = text.rfind('}') + 1
if start >= 0 and end > start:
    parsed = json.loads(text[start:end])
    print(json.dumps(parsed, indent=2))
else:
    print(json.dumps({'raw_response': text[:2000]}, indent=2))
" > "$OUTPUT"

echo "  [✓] VLM analysis saved to $OUTPUT"
