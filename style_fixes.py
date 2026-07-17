import re

def replace_in_file(filepath):
    with open(filepath, 'r') as f:
        content = f.read()

    # 1. Update border strokes
    content = content.replace("BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))", 
                              "BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))")
    content = content.replace("border = BorderStroke(1.5.dp,", "border = BorderStroke(1.dp,")
    
    # 2. Corner shapes for big cards from 16.dp to 24.dp
    content = content.replace("shape = RoundedCornerShape(16.dp)", "shape = RoundedCornerShape(24.dp)")
    content = content.replace("shape = RoundedCornerShape(18.dp)", "shape = RoundedCornerShape(24.dp)")
    
    # 3. Pill styling for tabs (20dp -> CircleShape)
    # Actually CircleShape is best for pills
    content = content.replace("clip(RoundedCornerShape(20.dp))", "clip(androidx.compose.foundation.shape.CircleShape)")
    
    # 4. Top tab container was 24.dp, make it CircleShape too
    content = content.replace("shape = RoundedCornerShape(24.dp)", "shape = androidx.compose.foundation.shape.CircleShape")

    with open(filepath, 'w') as f:
        f.write(content)

replace_in_file("app/src/main/java/com/example/MainActivity.kt")
replace_in_file("app/src/main/java/com/example/ui/TaskComponents.kt")
print("Style fixes applied.")
