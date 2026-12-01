#![cfg(target_os = "android")]

mod task;

use chrono::Local;
use jni::{
    EnvUnowned,
    errors::ThrowRuntimeExAndDefault,
    objects::{JClass, JString},
};
use std::sync::Mutex;
use task::{Frequency, Task};

const NAMES: [&str; 2] = ["Buy milk", "Call mom"];
static TASKS: Mutex<Vec<Task>> = Mutex::new(Vec::new());

fn init(counts: [u32; 2]) {
    let now = Local::now();
    let mut tasks = TASKS.lock().unwrap();
    tasks.clear();
    for (name, count) in NAMES.iter().zip(counts) {
        if let Ok(task) = Task::new(
            *name,
            None::<String>,
            None,
            now,
            Some(count),
            1,
            Frequency::Day,
            None,
            None,
            None,
        ) {
            tasks.push(task);
        }
    }
}

fn counts() -> [u32; 2] {
    let tasks = TASKS.lock().unwrap();
    let mut out = [0; 2];
    for (i, slot) in out.iter_mut().enumerate() {
        if let Some(task) = tasks.get(i) {
            *slot = task.complete_count();
        }
    }
    out
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_restore<'a>(
    _env: EnvUnowned<'a>,
    _class: JClass<'a>,
    mask: i32,
) {
    let counts = [
        if mask & 1 != 0 { 1 } else { 0 },
        if mask & 2 != 0 { 1 } else { 0 },
    ];
    init(counts);
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_taskName<'a>(
    mut env: EnvUnowned<'a>,
    _class: JClass<'a>,
    i: i32,
) -> JString<'a> {
    let name = TASKS
        .lock()
        .unwrap()
        .get(i as usize)
        .map(|t| t.name().to_string())
        .unwrap_or_default();
    env.with_env(|env| env.new_string(name))
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_isDone<'a>(
    _env: EnvUnowned<'a>,
    _class: JClass<'a>,
    i: i32,
) -> u8 {
    TASKS
        .lock()
        .unwrap()
        .get(i as usize)
        .map(|t| t.is_done() as u8)
        .unwrap_or(0)
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_toggle<'a>(
    _env: EnvUnowned<'a>,
    _class: JClass<'a>,
    i: i32,
) {
    if let Some(task) = TASKS.lock().unwrap().get_mut(i as usize) {
        task.mark_done();
    }
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_dump<'a>(
    _env: EnvUnowned<'a>,
    _class: JClass<'a>,
) -> i32 {
    let c = counts();
    (c[0] > 0) as i32 | ((c[1] > 0) as i32) << 1
}
