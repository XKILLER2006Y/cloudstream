with open('ISSUES.md', 'r', encoding='utf-8') as f:
    text = f.read()

pos2 = text.find('#### - [ ] [ISSUE-SEC-18]')
next_issue = text.find('#### - [ ] [ISSUE-SEC-19]', pos2)
print("SEC-18 end of block:")
print(text[next_issue-500:next_issue])
