import re

with open('ISSUES.md', 'r', encoding='utf-8') as f:
    text = f.read()

sec2 = text.split('## 2. Master Prioritized Checklist')[1].split('## 3. Detailed Issue Specifications')[0]
sec3 = text.split('## 3. Detailed Issue Specifications')[1]

new_prefixes = ['NAV-', 'MEM-', 'UI-', 'PLY-', 'PRP-', 'CON-', 'NET-']
new_cor = [f'COR-{i:02d}' for i in range(25, 31)]
new_sec = [f'SEC-{i:02d}' for i in range(18, 23)]
new_bld = [f'BLD-{i:02d}' for i in range(11, 14)]
new_issue_ids = [bid for bid in re.findall(r'\[ISSUE-([A-Z0-9-]+)\]', sec2)
                 if any(bid.startswith(p) for p in new_prefixes) or bid in new_cor or bid in new_sec or bid in new_bld]

print(f"Total new issue IDs in Sec 2: {len(new_issue_ids)}")

non_empty_sec2 = []
non_empty_sec3 = []

for nid in new_issue_ids:
    m2 = re.search(r'- \[([ x])\] \*\*\[ISSUE-' + nid + r'\]\*\*', sec2)
    if m2 and m2.group(1) != ' ':
        non_empty_sec2.append((nid, m2.group(1)))

    m3 = re.search(r'#### - \[([ x])\] \[ISSUE-' + nid + r'\]', sec3)
    if m3 and m3.group(1) != ' ':
        non_empty_sec3.append((nid, m3.group(1)))

print(f"New issues marked [x] in Sec 2: {non_empty_sec2}")
print(f"New issues marked [x] in Sec 3: {non_empty_sec3}")
