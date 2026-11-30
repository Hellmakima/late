#![cfg(target_os = "android")]

use jni::{
    EnvUnowned,
    errors::ThrowRuntimeExAndDefault,
    objects::{JClass, JString},
};
use std::sync::Mutex;

const NAMES: [&str; 2] = ["Buy milk", "Call mom"];
static DONE: Mutex<u8> = Mutex::new(0);

fn name(i: i32) -> &'static str {
    NAMES.get(i as usize).copied().unwrap_or("")
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_taskName<'a>(
    mut env: EnvUnowned<'a>,
    _class: JClass<'a>,
    i: i32,
) -> JString<'a> {
    env.with_env(|env| env.new_string(name(i)))
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_isDone<'a>(
    _env: EnvUnowned<'a>,
    _class: JClass<'a>,
    i: i32,
) -> u8 {
    ((*DONE.lock().unwrap() >> i) & 1) as u8
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_toggle<'a>(
    _env: EnvUnowned<'a>,
    _class: JClass<'a>,
    i: i32,
) {
    *DONE.lock().unwrap() ^= 1 << i;
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_restore<'a>(
    _env: EnvUnowned<'a>,
    _class: JClass<'a>,
    mask: i32,
) {
    *DONE.lock().unwrap() = mask as u8;
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_dump<'a>(
    _env: EnvUnowned<'a>,
    _class: JClass<'a>,
) -> i32 {
    *DONE.lock().unwrap() as i32
}

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_greeting<'a>(
    mut env: EnvUnowned<'a>,
    _class: JClass<'a>,
) -> JString<'a> {
    env.with_env(|env| env.new_string("Hello from Rust."))
        .resolve::<ThrowRuntimeExAndDefault>()
}
