use std::{fs::File, io::{Read, Write}};
// use std::io::BufReader;
use crate::task::{Task};

// def load_tasks() -> dict[int, Task]:
//     data = None
//     with open("tasks.json", "r", encoding="utf-8") as f:
//         data = json.load(f)

//     tasks: dict[int, Task] = {}

//     for schedule in data.get("schedules", []):
//         for task in schedule.get("tasks", []):
//             task["frequency"] = schedule["frequency"]
//             task["monthly_mode"] = schedule.get("monthly_mode", None)
//             task["interval"] = schedule.get("interval", None)
//             task["end"] = schedule.get("end", None)
//             t = Task.model_validate(task)
//             tasks[t.id] = t

//     return tasks
pub fn load_tasks() -> Result<Vec<Task>, String> {
    let mut file = File::open("Tasks.json").map_err(|e| e.to_string())?;
    let mut contents = String::new();
    file.read_to_string(&mut contents).map_err(|e| e.to_string())?;

    // Deserialize JSON string to Vec<Task>
    serde_json::from_str(&contents).map_err(|e| e.to_string())
}

pub fn unload_tasks(tasks: Vec<Task>) -> Result<(), String> {
   // Use File::create to overwrite the existing file
   let mut file = File::create("Tasks.json").map_err(|e| e.to_string())?;

   // Serialize Vec<Task> to JSON string
   let json = serde_json::to_string_pretty(&tasks).map_err(|e| e.to_string())?;

   let _ = file.write_all(json.as_bytes());
   Ok(())
}
