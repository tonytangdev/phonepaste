//! The releases on GitHub, and installing one over this app. Windows does not
//! know who made the installer, so this app checks that with a key of our own.

use std::os::windows::process::CommandExt;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::{env, fs, io};

use aws_lc_rs::signature::{ED25519, UnparsedPublicKey};
use phonepaste::{NotInstalled, RELEASES, Releases, Version, signed_text};

/// Otherwise a black window flashes up every time.
const CREATE_NO_WINDOW: u32 = 0x0800_0000;
const INSTALLER: &str = "PhonePaste-Setup.exe";
/// The other half is a secret of the release: see RELEASING.md.
const OUR_KEY: &[u8] = include_bytes!("../../packaging/windows/update-key.der");

pub(crate) struct OnGitHub;

impl Releases for OnGitHub {
    fn newest(&self) -> Option<String> {
        // Where it leads is enough, and says nothing about this computer.
        curl(
            Command::new(curl_exe()?)
                .args(["--head", "--max-time", "20"])
                .args(["--output", "NUL", "--write-out", "%{redirect_url}"])
                .arg(format!("{RELEASES}/latest")),
        )
    }

    /// A program that runs cannot be replaced on Windows, so the installer only
    /// gets ready here, and does its work once this app has quit.
    fn install(&self, version: Version) -> Result<(), NotInstalled> {
        let folder = folder();
        fs::remove_dir_all(&folder).ok();
        fs::create_dir_all(&folder).map_err(|_| NotInstalled::NotDownloaded)?;
        let done = download_and_check(version, &folder);
        if done.is_err() {
            fs::remove_dir_all(&folder).ok();
        }
        done
    }
}

/// None unless scripts/build-windows-installer.sh made it for a release.
pub(crate) fn running() -> Option<Version> {
    option_env!("PHONEPASTE_VERSION").and_then(Version::parse)
}

/// The installer opens the app again, whether or not it could replace it: see
/// packaging/windows/PhonePaste.iss.
pub(crate) fn start_once_this_has_quit() -> io::Result<()> {
    let arguments = env::args()
        .skip(1)
        .map(|part| format!("\"{part}\""))
        .collect::<Vec<_>>()
        .join(" ");
    Command::new(folder().join(INSTALLER))
        .args(["/VERYSILENT", "/SUPPRESSMSGBOXES", "/NORESTART"])
        // Not as options, because the installer reads quotes in its own way.
        .env("PHONEPASTE_REOPEN", env::current_exe()?)
        .env("PHONEPASTE_ARGUMENTS", arguments)
        .spawn()
        .map(|_| ())
}

/// The installer still runs when the new app starts, so it is left behind here,
/// where Windows tidies up, until the next update.
fn folder() -> PathBuf {
    env::temp_dir().join("phonepaste-update")
}

fn download_and_check(version: Version, folder: &Path) -> Result<(), NotInstalled> {
    let (installer, signature) = (folder.join(INSTALLER), folder.join("signature"));
    let from = format!("{RELEASES}/download/v{version}/{INSTALLER}");
    let read = download(&from, &installer)
        .and_then(|()| download(&format!("{from}.sig"), &signature))
        .and_then(|()| Some((fs::read(&installer).ok()?, fs::read(&signature).ok()?)));
    let (installer, signature) = read.ok_or(NotInstalled::NotDownloaded)?;
    UnparsedPublicKey::new(&ED25519, OUR_KEY)
        .verify(signed_text(version, &installer).as_bytes(), &signature)
        .map_err(|_| NotInstalled::NotGenuine)
}

fn download(from: &str, to: &Path) -> Option<()> {
    curl(
        Command::new(curl_exe()?)
            .args(["--location", "--proto", "=https"])
            // Gives up on a connection that has stalled, not on one that is slow.
            .args(["--connect-timeout", "20"])
            .args(["--speed-limit", "1000", "--speed-time", "30"])
            .arg("--output")
            .arg(to)
            .arg(from),
    )
    .map(|_| ())
}

/// By its full path, so that no other curl.exe is run by accident.
fn curl_exe() -> Option<PathBuf> {
    Some(PathBuf::from(env::var_os("SystemRoot")?).join(r"System32\curl.exe"))
}

/// What it said; none when it failed.
fn curl(command: &mut Command) -> Option<String> {
    let done = command
        .args(["--silent", "--fail"])
        .creation_flags(CREATE_NO_WINDOW)
        .stdin(Stdio::null())
        .output()
        .ok()?;
    done.status
        .success()
        .then(|| String::from_utf8_lossy(&done.stdout).into_owned())
}
