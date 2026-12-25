//! The menu under the icon: sending first, what is seldom changed further away.

use phonepaste::{Fingerprint, PairedDevice, Shortcut};
use tray_icon::menu::accelerator::Accelerator;
use tray_icon::menu::{CheckMenuItem, Error, Menu, MenuItem, PredefinedMenuItem, Submenu};

use super::view::{Choice, View};
use super::{hotkey, login};

const ADD: &str = "add";
const USE_WIFI: &str = "wifi";
const SEND_TO: &str = "send:";
const HOTKEY_TO: &str = "hotkey:";
const REMOVE: &str = "remove:";
const LAUNCH_AT_LOGIN: &str = "launch-at-login";
const UPDATE: &str = "update";
const UPDATES_BY_ITSELF: &str = "updates-by-itself";
const FEEDBACK: &str = "feedback";
const QUIT: &str = "quit";

pub(crate) fn choice(id: &str) -> Option<Choice> {
    if let Some(device) = id.strip_prefix(SEND_TO) {
        return Fingerprint::from_hex(device).map(Choice::SendClipboardTo);
    }
    if let Some(device) = id.strip_prefix(HOTKEY_TO) {
        return Fingerprint::from_hex(device).map(Choice::HotkeyTo);
    }
    if let Some(device) = id.strip_prefix(REMOVE) {
        return Fingerprint::from_hex(device).map(Choice::Remove);
    }
    match id {
        ADD => Some(Choice::AddDevice),
        USE_WIFI => Some(Choice::UseWifi),
        LAUNCH_AT_LOGIN => Some(Choice::LaunchAtLogin),
        UPDATE => Some(Choice::Update),
        UPDATES_BY_ITSELF => Some(Choice::UpdatesByItself),
        FEEDBACK => Some(Choice::SendFeedback),
        QUIT => Some(Choice::Quit),
        _ => None,
    }
}

pub(crate) fn menu(view: &View) -> Result<Menu, Error> {
    let menu = Menu::new();
    menu.append(&words(&view.status))?;
    if let Some(text) = &view.about_scripts {
        menu.append(&words(text))?;
    }
    menu.append(&PredefinedMenuItem::separator())?;
    if !view.devices.is_empty() {
        menu.append(&words("Send the clipboard to"))?;
        for device in &view.devices {
            menu.append(&send_to(device))?;
        }
        menu.append(&PredefinedMenuItem::separator())?;
    }
    menu.append(&MenuItem::with_id(ADD, "Add a device…", true, None))?;
    if !view.devices.is_empty() {
        menu.append(&manage_devices(view)?)?;
    }
    menu.append(&settings(view)?)?;
    menu.append(&PredefinedMenuItem::separator())?;
    // Always here, also when a newer version waits: people find things by their place.
    if let Some(about) = &view.updates {
        menu.append(&MenuItem::with_id(
            UPDATE,
            &about.action,
            !about.is_busy,
            None,
        ))?;
    }
    menu.append(&MenuItem::with_id(FEEDBACK, "Send feedback…", true, None))?;
    menu.append(&MenuItem::with_id(QUIT, "Quit PhonePaste", true, None))?;
    Ok(menu)
}

fn words(text: &str) -> MenuItem {
    MenuItem::new(text, false, None)
}

fn send_to(device: &PairedDevice) -> MenuItem {
    let id = format!("{SEND_TO}{}", device.fingerprint);
    if let Some(obstacle) = device.obstacle() {
        let text = format!("{}  ({})", device.name, obstacle.note);
        return MenuItem::with_id(id, text, false, None);
    }
    let keys = device
        .number
        .and_then(|number| hotkey::keys(Shortcut::Number(number)))
        .map(|keys| Accelerator::new(keys.mods, keys.key));
    MenuItem::with_id(id, &device.name, true, keys)
}

fn manage_devices(view: &View) -> Result<Submenu, Error> {
    let manage = Submenu::new("Manage devices", true);
    let usual = view
        .shortcuts
        .iter()
        .find(|(shortcut, _)| *shortcut == Shortcut::Usual)
        .map(|(_, to)| *to);
    if view.devices.iter().any(PairedDevice::can_receive) {
        let keys = hotkey::name(Shortcut::Usual);
        manage.append(&words(&format!("{keys} sends the clipboard to")))?;
        for device in view.devices.iter().filter(|d| d.can_receive()) {
            manage.append(&CheckMenuItem::with_id(
                format!("{HOTKEY_TO}{}", device.fingerprint),
                &device.name,
                true,
                usual == Some(device.fingerprint),
                None,
            ))?;
        }
        manage.append(&PredefinedMenuItem::separator())?;
    }
    let mut is_any_blocked = false;
    for device in &view.devices {
        if let Some(obstacle) = device.obstacle() {
            let text = format!("To send to {}, {}", device.name, obstacle.remedy);
            manage.append(&words(&text))?;
            is_any_blocked = true;
        }
    }
    if is_any_blocked {
        manage.append(&PredefinedMenuItem::separator())?;
    }
    for device in &view.devices {
        manage.append(&MenuItem::with_id(
            format!("{REMOVE}{}", device.fingerprint),
            format!("Remove {}…", device.name),
            true,
            None,
        ))?;
    }
    Ok(manage)
}

fn settings(view: &View) -> Result<Submenu, Error> {
    let settings = Submenu::new("Settings", true);
    settings.append(&CheckMenuItem::with_id(
        USE_WIFI,
        "Use the local network",
        true,
        view.use_wifi,
        None,
    ))?;
    settings.append(&CheckMenuItem::with_id(
        LAUNCH_AT_LOGIN,
        "Launch at login",
        login::is_possible(),
        view.at_login,
        None,
    ))?;
    if let Some(about) = &view.updates {
        settings.append(&CheckMenuItem::with_id(
            UPDATES_BY_ITSELF,
            "Check for updates every day",
            true,
            about.by_itself,
            None,
        ))?;
        settings.append(&PredefinedMenuItem::separator())?;
        settings.append(&words(&about.version))?;
    }
    Ok(settings)
}
