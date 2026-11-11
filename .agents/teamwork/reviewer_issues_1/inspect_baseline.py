import re

with open('ISSUES.md', 'r', encoding='utf-8') as f:
    text = f.read()

pos = text.find('#### - [ ] [ISSUE-BLD-01]')
print(text[pos+1000:pos+2500])
