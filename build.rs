//! Puts the icon and the version in the Windows program.

fn main() {
    println!("cargo::rerun-if-changed=assets/app-icon.ico");
    println!("cargo::rerun-if-env-changed=PHONEPASTE_VERSION");
    #[cfg(windows)]
    if let Err(reason) = describe() {
        println!("cargo::error=could not describe the program: {reason}");
    }
}

#[cfg(windows)]
fn describe() -> std::io::Result<()> {
    let mut about = winresource::WindowsResource::new();
    about.set_icon("assets/app-icon.ico");
    about.set("ProductName", "PhonePaste");
    // Task Manager and the firewall's question call the app by this.
    about.set("FileDescription", "PhonePaste");
    if let Ok(version) = std::env::var("PHONEPASTE_VERSION") {
        about.set("ProductVersion", &version);
        about.set("FileVersion", &version);
    }
    about.compile()
}
