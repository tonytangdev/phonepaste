//! What the menu says about a device.

use super::PairedDevice;

/// Why nothing can be sent to a device.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Obstacle {
    /// Short enough to stand next to its name.
    pub note: &'static str,
    /// What the person can do about it, on the device.
    pub remedy: &'static str,
}

impl PairedDevice {
    #[must_use]
    pub const fn obstacle(&self) -> Option<Obstacle> {
        if !self.can_receive() {
            return Some(Obstacle {
                note: "only sends so far",
                remedy: "open the newest PhonePaste there",
            });
        }
        if self.listening_off {
            return Some(Obstacle {
                note: "not listening",
                remedy: "open PhonePaste there and turn listening on",
            });
        }
        None
    }
}
