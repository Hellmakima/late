mod task;
use crate::task::{Task, Frequency};
use chrono::{Local};

fn main() {
    let t = match Task::new(
        "Hi",
        Some("hello"),
        None,
        Local::now(),
        None,
        1,
        Frequency::Day,
        None,
        None,
        None,
    ) {
        Ok(t) => t,
        Err(e) => {
            println!("Mission Failed! \n {}", e.to_string());
            return;
        }
    };
    println!("{:#?}", t);
}
