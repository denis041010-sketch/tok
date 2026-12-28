const HOME: &str = "https://www.tiktok.com/";

pub fn start_url(saved: &str) -> &str {
    if crate::classify(saved) == 0 { saved } else { HOME }
}
