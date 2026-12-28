mod diagnostics;
mod settings;

use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use jni::JNIEnv;

pub fn classify(url: &str) -> i32 {
    let Some(rest) = url.strip_prefix("https://") else { return 2 };
    let auth = rest.split(['/', '?', '#']).next().unwrap_or("");
    if auth.is_empty() || auth.contains(['@', '\\']) {
        return 2;
    }
    let host = auth.split(':').next().unwrap_or("").to_ascii_lowercase();
    let is = |d: &str| host == d || host.ends_with(&format!(".{d}"));
    if is("tiktok.com") || is("tiktokv.com") {
        0
    } else if ["onelink.me", "musical.ly", "play.google.com", "apps.apple.com"].into_iter().any(is) {
        2 // эти ссылки ведут в приложение TikTok или в магазин
    } else {
        1
    }
}

fn read(env: &mut JNIEnv, s: &JString) -> String {
    env.get_string(s).map(|v| v.into()).unwrap_or_default()
}

fn write(env: &mut JNIEnv, s: &str) -> jstring {
    env.new_string(s).map(|v| v.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_tok_app_RustBridge_classify<'l>(mut env: JNIEnv<'l>, _c: JClass<'l>, url: JString<'l>) -> jint {
    classify(&read(&mut env, &url))
}

#[no_mangle]
pub extern "system" fn Java_com_tok_app_RustBridge_startUrl<'l>(mut env: JNIEnv<'l>, _c: JClass<'l>, saved: JString<'l>) -> jstring {
    let saved = read(&mut env, &saved);
    write(&mut env, settings::start_url(&saved))
}

#[no_mangle]
pub extern "system" fn Java_com_tok_app_RustBridge_diagnostics<'l>(mut env: JNIEnv<'l>, _c: JClass<'l>) -> jstring {
    write(&mut env, &diagnostics::report())
}

#[cfg(test)]
mod tests {
    use super::classify;
    #[test]
    fn domains() {
        assert_eq!(classify("https://www.tiktok.com/@a"), 0);
        assert_eq!(classify("https://tiktok.com.evil.io/"), 1);
        assert_eq!(classify("https://snssdk1233.onelink.me/x"), 2);
        assert_eq!(classify("snssdk1233://feed"), 2);
    }
}
