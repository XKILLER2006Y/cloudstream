# build_issues.py - script to assemble and verify ISSUES.md
import re
import os

with open("ISSUES.md", "r", encoding="utf-8") as f:
    original_lines = f.readlines()

print(f"Original ISSUES.md line count: {len(original_lines)}")
