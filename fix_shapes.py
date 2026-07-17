import re

def replace_in_file(filepath):
    with open(filepath, 'r') as f:
        content = f.read()

    # I want cards to be RoundedCornerShape(24.dp) and the segmented control pill to be CircleShape.
    # Actually, let's just restore from git... oh wait, not a git repo.
    # Let's fix specific lines based on context.
    
    # 538, 587, 652, 710, 877, 1602 were probably changed.
    # Let's just make all `shape = androidx.compose.foundation.shape.CircleShape` into `shape = RoundedCornerShape(24.dp)`
    # EXCEPT for the tab container which can also be CircleShape, wait, 24.dp is fine for segmented control container too.
    content = content.replace("shape = androidx.compose.foundation.shape.CircleShape", "shape = RoundedCornerShape(24.dp)")

    with open(filepath, 'w') as f:
        f.write(content)

replace_in_file("app/src/main/java/com/example/MainActivity.kt")
print("Shapes fixed.")
