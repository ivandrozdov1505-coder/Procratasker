import sys

with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    lines = f.read()

target = """            } else {
                val taskPairs = tasks.chunked(2)
                items(
                    items = taskPairs,
                    key = { pair -> pair.map { it.id }.joinToString("-") }
                ) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val firstTask = pair[0]
                        val secondTask = pair.getOrNull(1)
                        
                        Box(modifier = Modifier.weight(1f)) {
                            CompactTaskCard(
                                task = firstTask,
                                onToggleComplete = { viewModel.toggleTaskCompletion(firstTask) },
                                onEdit = { taskToEdit = firstTask },
                                onDelete = { viewModel.deleteTask(firstTask) },
                                onUpdateTask = { viewModel.updateTask(it) }
                            )
                        }
                        if (secondTask != null) {
                            Box(modifier = Modifier.weight(1f)) {
                                CompactTaskCard(
                                    task = secondTask,
                                    onToggleComplete = { viewModel.toggleTaskCompletion(secondTask) },
                                    onEdit = { taskToEdit = secondTask },
                                    onDelete = { viewModel.deleteTask(secondTask) },
                                    onUpdateTask = { viewModel.updateTask(it) }
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }"""

replacement = """            } else {
                item {
                    androidx.compose.foundation.lazy.LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = tasks,
                            key = { it.id }
                        ) { task ->
                            Box(modifier = Modifier.width(180.dp)) {
                                CompactTaskCard(
                                    task = task,
                                    onToggleComplete = { viewModel.toggleTaskCompletion(task) },
                                    onEdit = { taskToEdit = task },
                                    onDelete = { viewModel.deleteTask(task) },
                                    onUpdateTask = { viewModel.updateTask(it) }
                                )
                            }
                        }
                    }
                }
            }"""

if target in lines:
    lines = lines.replace(target, replacement)
    with open("app/src/main/java/com/example/MainActivity.kt", "w") as f:
        f.write(lines)
    print("Replaced!")
else:
    print("Target not found")
