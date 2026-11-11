import re

with open('ISSUES.md', 'r', encoding='utf-8') as f:
    text = f.read()

headings = [line for line in text.splitlines() if line.startswith('### ')]
for h in headings:
    print(h)
