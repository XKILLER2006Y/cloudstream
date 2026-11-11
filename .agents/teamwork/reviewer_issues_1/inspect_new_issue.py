import re

with open('ISSUES.md', 'r', encoding='utf-8') as f:
    text = f.read()

pos = text.find('#### - [ ] [ISSUE-MEM-01]')
print("MEM-01 full text:")
print(text[pos:pos+2500])

pos2 = text.find('#### - [ ] [ISSUE-SEC-18]')
print("\nSEC-18 full text:")
print(text[pos2:pos2+2500])
