//! Asking for a yes before something that is hard to undo.

/// Blocks until the person answers. Anything but a clear yes is a no.
///
/// The system's own script runner asks, since a dialog of our own takes unsafe
/// code. The words are passed as arguments, never spliced into the script.
#[cfg(target_os = "macos")]
pub(super) fn is_sure(question: &str, consequence: &str, yes: &str) -> bool {
    std::process::Command::new("/usr/bin/osascript")
        .args(["-e", "on run argv", "-e", "activate"])
        .args([
            "-e",
            "display alert (item 1 of argv) message (item 2 of argv) as critical \
             buttons {\"Cancel\", item 3 of argv} default button \"Cancel\" cancel button \"Cancel\"",
        ])
        .args(["-e", "end run", "--", question, consequence, yes])
        .stdout(std::process::Stdio::null())
        .stderr(std::process::Stdio::null())
        .status()
        // Cancelling ends the script with an error.
        .is_ok_and(|status| status.success())
}

/// Blocks until the person answers. Anything but a clear yes is a no.
#[cfg(windows)]
pub(super) fn is_sure(question: &str, consequence: &str, _yes: &str) -> bool {
    use rfd::{MessageButtons, MessageDialog, MessageDialogResult, MessageLevel};

    let answer = MessageDialog::new()
        .set_level(MessageLevel::Warning)
        .set_title("PhonePaste")
        .set_description(format!("{question}\n\n{consequence}"))
        .set_buttons(MessageButtons::OkCancel)
        .show();
    answer == MessageDialogResult::Ok
}

/// Only a Mac and Windows can pair so far, so elsewhere there is nothing to lose yet.
#[cfg(not(any(target_os = "macos", windows)))]
pub(super) const fn is_sure(_question: &str, _consequence: &str, _yes: &str) -> bool {
    true
}
