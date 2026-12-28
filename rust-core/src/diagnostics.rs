pub fn report() -> String {
    format!("tokcore {} ({})", env!("CARGO_PKG_VERSION"), std::env::consts::ARCH)
}
