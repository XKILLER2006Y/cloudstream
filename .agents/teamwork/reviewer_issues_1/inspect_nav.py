with open('app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeParentItemAdapter.kt', 'r', encoding='utf-8') as f:
    lines = f.readlines()
print("HomeParentItemAdapter.kt (100-115):")
for i in range(99, min(len(lines), 115)):
    print(f"{i+1}: {lines[i]}", end="")

print("\n------------------------------")
with open('app/src/main/res/layout/fragment_home_head_tv.xml', 'r', encoding='utf-8') as f:
    lines = f.readlines()
print("fragment_home_head_tv.xml (40-60):")
for i in range(39, min(len(lines), 60)):
    print(f"{i+1}: {lines[i]}", end="")

print("\n------------------------------")
with open('app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeFragment.kt', 'r', encoding='utf-8') as f:
    lines = f.readlines()
print("HomeFragment.kt (700-725):")
for i in range(699, min(len(lines), 725)):
    print(f"{i+1}: {lines[i]}", end="")
