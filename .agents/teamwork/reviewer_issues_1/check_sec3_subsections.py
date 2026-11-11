import re

with open('ISSUES.md', 'r', encoding='utf-8') as f:
    text = f.read()

s3_1 = text.split('### Section 3.1: Critical Severity Issues')[1].split('### Section 3.2: High Severity Issues')[0]
s3_2 = text.split('### Section 3.2: High Severity Issues')[1].split('### Section 3.3: Medium Severity Issues')[0]
s3_3 = text.split('### Section 3.3: Medium Severity Issues')[1].split('### Section 3.4: Low Severity Issues')[0]
s3_4 = text.split('### Section 3.4: Low Severity Issues')[1]

c_31 = len(re.findall(r'#### - \[[ x]\] \[ISSUE-[A-Z0-9-]+\]', s3_1))
c_32 = len(re.findall(r'#### - \[[ x]\] \[ISSUE-[A-Z0-9-]+\]', s3_2))
c_33 = len(re.findall(r'#### - \[[ x]\] \[ISSUE-[A-Z0-9-]+\]', s3_3))
c_34 = len(re.findall(r'#### - \[[ x]\] \[ISSUE-[A-Z0-9-]+\]', s3_4))

print(f"Section 3.1 (Critical): {c_31} (expected 13)")
print(f"Section 3.2 (High): {c_32} (expected 49)")
print(f"Section 3.3 (Medium): {c_33} (expected 45)")
print(f"Section 3.4 (Low): {c_34} (expected 10)")
print(f"Total Section 3 specifications: {c_31 + c_32 + c_33 + c_34}")
