with open('ISSUES.md', 'r', encoding='utf-8') as f:
    text = f.read()

fences = [line for line in text.splitlines() if line.strip().startswith('```')]
print(f"Total markdown code fences: {len(fences)}")
print(f"Is count even? {len(fences) % 2 == 0}")
