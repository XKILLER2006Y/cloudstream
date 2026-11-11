with open('.agents/teamwork/worker_issues_audit/data_high_part2.py', 'r', encoding='utf-8') as f:
    lines = f.readlines()

for i, line in enumerate(lines):
    if '"""' in line and i != 20 and i != len(lines) - 1:
        print(i + 1, line)
