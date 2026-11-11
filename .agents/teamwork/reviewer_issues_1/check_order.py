import re

with open('ISSUES.md', 'r', encoding='utf-8') as f:
    text = f.read()

sec2 = text.split('## 2. Master Prioritized Checklist')[1].split('## 3. Detailed Issue Specifications')[0]
sec3 = text.split('## 3. Detailed Issue Specifications')[1]

sec2_order = re.findall(r'\[ISSUE-([A-Z0-9-]+)\]', sec2)
sec3_order = re.findall(r'#### - \[[ x]\] \[ISSUE-([A-Z0-9-]+)\]', sec3)

print(f"Sec 2 count: {len(sec2_order)}, Sec 3 count: {len(sec3_order)}")

mismatches = []
for i, (id2, id3) in enumerate(zip(sec2_order, sec3_order)):
    if id2 != id3:
        mismatches.append((i, id2, id3))

print(f"Ordering mismatches between Section 2 and Section 3: {len(mismatches)}")
for m in mismatches[:10]:
    print(f"  Index {m[0]}: Sec2={m[1]} vs Sec3={m[2]}")
