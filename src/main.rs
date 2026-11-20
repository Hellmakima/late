mod utils;
mod task;

use crate::task::{End, Frequency, MonthlyMode, Task, Week};
use crate::utils::{load_tasks, unload_tasks};
use chrono::Local;

fn main() {
    let t = match Task::new(
        "Hi",
        Some("hello"),
        None,
        Local::now(),
        None,
        1,
        Frequency::Month,
        None,
        Some(MonthlyMode::Week(Week::First)),
        Some(End::Count { value: 3 }),
    ) {
        Ok(t) => t,
        Err(e) => {
            println!("Mission Failed! \n {}", e.to_string());
            return;
        }
    };

    // Save task
    if let Err(e) = unload_tasks(vec![t]) {
        eprintln!("Failed to save: {}", e);
    }

    // Load tasks
    match load_tasks() {
        Ok(tasks) => println!("Loaded tasks: {:?}", tasks),
        Err(e) => eprintln!("Failed to load: {}", e),
    }

    // println!("{}", load_task());
    // println!("{:#?}", t);
}
