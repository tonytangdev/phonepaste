//! The icon in the menu bar or tray.

use std::error::Error;
use std::sync::Arc;

use phonepaste::AboutUpdates;
use tray_icon::menu::MenuEvent;
use tray_icon::{BadIcon, Icon, TrayIcon, TrayIconBuilder};

use super::login;
use super::menu::{choice, menu};
pub(crate) use super::view::{Choice, View};

pub(crate) struct Tray {
    icon: TrayIcon,
    shown: Option<View>,
}

impl Tray {
    pub(crate) fn new(
        chosen: impl Fn(Choice) + Send + Sync + 'static,
    ) -> Result<Self, Box<dyn Error>> {
        MenuEvent::set_event_handler(Some(Arc::new(move |event: MenuEvent| {
            if let Some(choice) = choice(event.id.as_ref()) {
                chosen(choice);
            }
        })));
        let icon = TrayIconBuilder::new().build()?;
        draw(&icon, None)?;
        Ok(Self { icon, shown: None })
    }

    pub(crate) fn show(&mut self, view: View) {
        // A new menu closes the open one, so only when there is something new.
        if self.shown.as_ref() == Some(&view) {
            return;
        }
        if let Err(reason) = draw(&self.icon, view.updates.as_ref()) {
            eprintln!("phonepaste: could not change the icon: {reason}");
        }
        match menu(&view) {
            Ok(menu) => self.icon.set_menu(Some(Box::new(menu))),
            Err(reason) => eprintln!("phonepaste: could not show the menu: {reason}"),
        }
        self.shown = Some(view);
    }

    pub(crate) fn launches_at_login() -> bool {
        login::is_on()
    }

    pub(crate) fn switch_launch_at_login() {
        if let Err(reason) = login::set(!login::is_on()) {
            eprintln!("phonepaste: could not change launch at login: {reason}");
        }
    }
}

/// How solid each dot of the 36 by 36 picture is. Kept raw so that the agent
/// needs no image decoder.
const DOTS: &[u8] = include_bytes!("../../assets/tray-icon.alpha");
const DOTS_ACROSS: u32 = 36;

/// The same picture with a badge, for when a newer version waits.
const DOTS_WITH_BADGE: &[u8] = include_bytes!("../../assets/tray-icon-update.alpha");

fn draw(icon: &TrayIcon, updates: Option<&AboutUpdates>) -> Result<(), Box<dyn Error>> {
    let is_waiting = updates.is_some_and(|about| about.is_waiting);
    let is_busy = updates.is_some_and(|about| about.is_busy);
    let dots = if is_waiting { DOTS_WITH_BADGE } else { DOTS };
    // macOS colours a template to suit its menu bar.
    #[cfg(target_os = "macos")]
    icon.set_icon_templated(Some(picture(dots, is_busy)?))?;
    #[cfg(not(target_os = "macos"))]
    icon.set_icon(Some(picture(dots, is_busy)?))?;
    // VoiceOver and a resting pointer get words for what the icon says.
    let words = updates
        .filter(|about| about.is_waiting || about.is_busy)
        .map(|about| about.action.as_str());
    icon.set_tooltip(Some(words.unwrap_or("PhonePaste")))?;
    Ok(())
}

/// Faded while busy: the menu has closed by then, and words beside the icon
/// would push the other icons around.
fn picture(dots: &[u8], is_busy: bool) -> Result<Icon, BadIcon> {
    let fade = if is_busy { 2 } else { 1 };
    // A blue that shows on the light and the dark taskbars of Windows.
    let pixels = dots
        .iter()
        .flat_map(|solid| [0x3B, 0x82, 0xF6, *solid / fade]);
    Icon::from_rgba(pixels.collect(), DOTS_ACROSS, DOTS_ACROSS)
}
