#![cfg(target_os = "android")]

use jni::{
    EnvUnowned,
    errors::ThrowRuntimeExAndDefault,
    objects::{JClass, JString},
};

#[unsafe(no_mangle)]
#[allow(non_snake_case)]
pub extern "system" fn Java_com_hellmakima_late_MainActivity_greeting<'a>(
    mut env: EnvUnowned<'a>,
    _class: JClass<'a>,
) -> JString<'a> {
    env.with_env(|env| env.new_string("Hello from Rust."))
        .resolve::<ThrowRuntimeExAndDefault>()
}
