//! Starting the agent when the person logs in, the way Windows does it: from a
//! list in the registry. Task Manager shows the same list.

use std::{env, io};

use windows_registry::CURRENT_USER;

const LIST: &str = r"Software\Microsoft\Windows\CurrentVersion\Run";
/// packaging/windows/PhonePaste.iss takes it off the list when it uninstalls.
const NAME: &str = "PhonePaste";

pub(crate) const fn is_possible() -> bool {
    true
}

pub(crate) fn is_on() -> bool {
    CURRENT_USER
        .open(LIST)
        .and_then(|list| list.get_string(NAME))
        .is_ok()
}

pub(crate) fn set(on: bool) -> io::Result<()> {
    let list = CURRENT_USER.create(LIST).map_err(io::Error::other)?;
    if !on {
        return list.remove_value(NAME).map_err(io::Error::other);
    }
    // The arguments it runs with now name the devices, and there is nowhere
    // else to find them after a login.
    let command = std::iter::once(env::current_exe()?.display().to_string())
        .chain(env::args().skip(1))
        .map(|part| format!("\"{part}\""))
        .collect::<Vec<_>>()
        .join(" ");
    list.set_string(NAME, command).map_err(io::Error::other)
}
