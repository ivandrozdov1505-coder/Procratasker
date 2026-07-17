import sys

with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    lines = f.readlines()

status_start = -1
cat_start = -1
cat_end = -1
tasks_end = -1

for i, line in enumerate(lines):
    if "// 4. Status Chips Row (Все / Активные / Выполненные)" in line:
        status_start = i
    if "// 5. Category scroll list" in line:
        cat_start = i
    if "// 6. Dynamic Scrollable Listing of Task objects" in line:
        cat_end = i - 1

# Let's find tasks end
for i, line in enumerate(lines):
    if "} else if (activeTab == 1) {" in line:
        tasks_end = i - 1
        break

if tasks_end == -1:
    print("Could not find tasks end")
    sys.exit(1)

# status chip is lines[status_start:cat_start]
# category is lines[cat_start:cat_end+1]
# task list is lines[cat_end+1:tasks_end+1]

new_lines = lines[:status_start] + lines[cat_end+1:tasks_end+1] + ["\n"] + lines[cat_start:cat_end+1] + lines[tasks_end+1:]

with open("app/src/main/java/com/example/MainActivity.kt", "w") as f:
    f.writelines(new_lines)
print("Moved categories and deleted status chips.")
