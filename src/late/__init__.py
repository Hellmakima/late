from late.utils import load_tasks

print("main")
tasks = load_tasks()
# tasks = initiate_tasks(tasks)
if not tasks:
    print("No tasks loaded")
for task in tasks:
    print(task.model_dump_json(indent=2))