//! Everything that touches the operating system. Adapters decide nothing: see
//! AGENTS.md.

mod agent;
mod bonjour;
mod confirming;
mod courier;
mod doorway;
mod encryption;
pub(crate) mod event_loop;
mod hotkey;
#[cfg(any(target_os = "macos", windows))]
#[cfg_attr(windows, path = "login_on_windows.rs")]
mod login;
#[cfg(any(target_os = "macos", windows))]
mod menu;
mod network;
mod notifications;
mod person;
#[cfg_attr(windows, path = "releases_on_windows.rs")]
mod releases;
mod shown;
mod storage;
mod this_computer;
#[cfg_attr(not(any(target_os = "macos", windows)), path = "no_tray.rs")]
mod tray;
mod updates;
mod view;
#[cfg_attr(not(any(target_os = "macos", windows)), path = "no_window.rs")]
mod window;
