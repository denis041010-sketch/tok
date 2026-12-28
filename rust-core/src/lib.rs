use jni::objects::{JClass, JString};
use jni::sys::jint;
use jni::JNIEnv;

pub fn classify(url: &str) -> i32 {
    let Some(rest) = url.strip_prefix("https://") else { return 2 };
    let auth = rest.split(['/', '?', '#']).next().unwrap_or("");
    if auth.is_empty() || auth.contains(['@', '\\']) {
        return 2;
    }
    let host = auth.split(':').next().unwrap_or("").to_ascii_lowercase();
    if host == "tiktok.com" || host.ends_with(".tiktok.com") { 0 } else { 1 }
}

#[no_mangle]
pub extern "system" fn Java_com_tok_app_RustBridge_classify<'l>(
    mut env: JNIEnv<'l>, _class: JClass<'l>, url: JString<'l>,
) -> jint {
    let result = env.get_string(&url).map(|s| classify(&String::from(s)));
    result.unwrap_or(2)
}

#[cfg(test)]
mod tests {
    use super::classify;
    #[test]
    fn domains() {
        assert_eq!(classify("https://www.tiktok.com/@a"), 0);
        assert_eq!(classify("https://tiktok.com.evil.io/"), 1);
        assert_eq!(classify("http://tiktok.com/"), 2);
    }
}
