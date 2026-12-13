#!/usr/bin/env bash
# Compact Layer-1 summary line for the sweep scripts.
# Usage: python3 l1_summary.py <l1.json>
import json
import sys

j = json.load(open(sys.argv[1]))["summary"]
print("errors", j["total_errors"],
      "warnings", j["total_warnings"],
      "labels", j["avg_label_coverage"],
      "conformant", j["wcag_conformant"],
      "screens", j["screens_analyzed"])
