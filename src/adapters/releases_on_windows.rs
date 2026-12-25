//! The releases on GitHub. The Windows app does not replace itself: it is not
//! signed yet, so it could not tell a genuine download from another one.

use std::os::windows::process::CommandExt;
use std::path::PathBuf;
use std::process::{Command, Stdio};
use std::{env, io};

use phonepaste::{NotInstalled, RELEASES, Releases, Version};

/// Otherwise a black window flashes up every time.
const CREATE_NO_WINDOW: u32 = 0x0800_0000;

pub(crate) struct OnGitHub;

impl Releases for OnGitHub {
    fn newest(&self) -> Option<String> {
        // By its full path, so that no other curl.exe is run by accident.
        let curl = PathBuf::from(env::var_os("SystemRoot")?).join(r"System32\curl.exe");
        // Where it leads is enough, and says nothing about this computer.
        let done = Command::new(curl)
            .args(["--silent", "--fail", "--head", "--max-time", "20"])
            .args(["--output", "NUL", "--write-out", "%{redirect_url}"])
            .arg(format!("{RELEASES}/latest"))
            .creation_flags(CREATE_NO_WINDOW)
            .stdin(Stdio::null())
            .output()
            .ok()?;
        done.status
            .success()
            .then(|| String::from_utf8_lossy(&done.stdout).into_owned())
    }

    fn can_install(&self) -> bool {
        false
    }

    fn install(&self, _version: Version) -> Result<(), NotInstalled> {
        Err(NotInstalled::NotAllowed)
    }
}

/// None unless scripts/build-windows-installer.sh made it for a release.
pub(crate) fn running() -> Option<Version> {
    option_env!("PHONEPASTE_VERSION").and_then(Version::parse)
}

pub(crate) fn start_once_this_has_quit() -> io::Result<()> {
    Err(io::ErrorKind::Unsupported.into())
}
