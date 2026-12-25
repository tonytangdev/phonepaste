//! What has been released, and which of it is newer.

use std::fmt;

use sha2::{Digest, Sha256};

/// Where the releases are. `/latest` leads to the page of the newest one.
pub const RELEASES: &str = "https://github.com/tonytangdev/phonepaste/releases";

/// Numbers only, since it becomes part of an address and is shown to the person.
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub struct Version(u32, u32, u32);

impl Version {
    #[must_use]
    pub fn parse(text: &str) -> Option<Self> {
        let mut parts = text.split('.').map(|part| part.parse().ok());
        let version = Self(parts.next()??, parts.next()??, parts.next()??);
        parts.next().is_none().then_some(version)
    }
}

impl fmt::Display for Version {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(f, "{}.{}.{}", self.0, self.1, self.2)
    }
}

/// Where newer versions come from.
pub trait Releases: Send + Sync {
    /// The address of the newest one's page; none when nobody answered.
    fn newest(&self) -> Option<String>;
    /// Gets `version` ready to be what runs after a restart; until then this one
    /// keeps running. Unless it succeeds, nothing has changed.
    fn install(&self, version: Version) -> Result<(), NotInstalled>;
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum NotInstalled {
    NotDownloaded,
    /// It is not that version, or not signed by who signed the one that runs.
    NotGenuine,
    /// This computer does not let the app be replaced where it is.
    NotAllowed,
}

/// What our key signs for the Windows installer. With the version in it, because
/// an older one is signed just as well, with whatever was wrong with it.
#[must_use]
pub fn signed_text(version: Version, installer: &[u8]) -> String {
    let hash = Sha256::digest(installer)
        .iter()
        .map(|byte| format!("{byte:02x}"))
        .collect::<Vec<_>>()
        .concat();
    format!("phonepaste windows {version} {hash}")
}

pub(crate) fn newest(releases: &dyn Releases) -> Option<Version> {
    let page = releases.newest()?;
    Version::parse(page.strip_prefix(RELEASES)?.strip_prefix("/tag/v")?)
}
