import re

with open('ISSUES.md', 'r', encoding='utf-8') as f:
    text = f.read()

sec2 = text.split('## 2. Master Prioritized Checklist')[1].split('## 3. Detailed Issue Specifications')[0]
sec3 = text.split('## 3. Detailed Issue Specifications')[1]

baseline_ids = [f'BLD-{i:02d}' for i in range(1, 11)] + \
               [f'COR-{i:02d}' for i in range(1, 25)] + \
               [f'SEC-{i:02d}' for i in range(1, 18)]

print(f"Total expected baseline issues: {len(baseline_ids)}")

missing_in_sec2 = []
missing_in_sec3 = []
checkbox_status = {}

for bid in baseline_ids:
    m2 = re.search(r'- \[([ x])\] \*\*\[ISSUE-' + bid + r'\]\*\*', sec2)
    if not m2:
        missing_in_sec2.append(bid)
    else:
        checkbox_status[bid] = m2.group(1)

    m3 = re.search(r'#### - \[([ x])\] \[ISSUE-' + bid + r'\]', sec3)
    if not m3:
        missing_in_sec3.append(bid)

print(f"Baseline missing in Sec 2: {missing_in_sec2}")
print(f"Baseline missing in Sec 3: {missing_in_sec3}")

# Count how many are [x] vs [ ]
checked_count = sum(1 for v in checkbox_status.values() if v == 'x')
unchecked_count = sum(1 for v in checkbox_status.values() if v == ' ')
print(f"Baseline checkbox counts: [x] = {checked_count}, [ ] = {unchecked_count}")
