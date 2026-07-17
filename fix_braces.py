import sys

with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    lines = f.readlines()

for i, line in enumerate(lines):
    if "} else if (activeTab == 1) {" in line:
        # we need to ensure the closing brace for LazyColumn is right before this
        lines.insert(i, "        }\n")
        break

# Now we need to remove the brace at line 1001 (which is index 1000)
# But let's find the exact brace. It's the one before "// 5. Category scroll list"
for i, line in enumerate(lines):
    if "// 5. Category scroll list" in line:
        # The brace should be 2 lines above
        if lines[i-2].strip() == "}":
            del lines[i-2]
        elif lines[i-3].strip() == "}":
            del lines[i-3]
        break

with open("app/src/main/java/com/example/MainActivity.kt", "w") as f:
    f.writelines(lines)
print("Fixed braces")
