//! What waits here for a device that cannot listen, until it comes to ask.

use std::collections::HashMap;
use std::sync::{Condvar, Mutex, MutexGuard, PoisonError};
use std::time::{Duration, SystemTime};

use crate::Fingerprint;

/// Long enough to pick the phone up. Not longer, since it is often a password,
/// and would take the place of whatever the phone's clipboard holds by then.
const WAITS: Duration = Duration::from_mins(5);
/// An open app asks every second.
const SOON: Duration = Duration::from_secs(2);

struct Left {
    content: String,
    /// By the clock on the wall, which goes on while the computer sleeps.
    at: SystemTime,
}

/// Kept in memory only, and no more than the last thing for each device.
#[derive(Default)]
#[expect(
    missing_debug_implementations,
    reason = "holds content, which must not be printed"
)]
pub struct Outbox {
    waiting: Mutex<HashMap<Fingerprint, Left>>,
    taken: Condvar,
}

impl Outbox {
    pub(crate) fn leave(&self, device: Fingerprint, content: &str) {
        self.waiting().insert(
            device,
            Left {
                content: content.to_owned(),
                at: SystemTime::now(),
            },
        );
    }

    /// Gives it away once: what arrived twice would overwrite what was copied since.
    pub(crate) fn take(&self, device: &Fingerprint) -> Option<String> {
        let left = self.waiting().remove(device)?;
        self.taken.notify_all();
        left.is_fresh(SystemTime::now()).then_some(left.content)
    }

    /// Whether something still waits, and this has to be called again: a password
    /// must not stay for a device that never comes.
    pub fn forget_old(&self, now: SystemTime) -> bool {
        let mut waiting = self.waiting();
        waiting.retain(|_, left| left.is_fresh(now));
        !waiting.is_empty()
    }

    /// Waits a moment for `device` to fetch what was left for it.
    pub(crate) fn is_taken_soon(&self, device: &Fingerprint) -> bool {
        let (waiting, _) = self
            .taken
            .wait_timeout_while(self.waiting(), SOON, |waiting| waiting.contains_key(device))
            .unwrap_or_else(PoisonError::into_inner);
        !waiting.contains_key(device)
    }

    fn waiting(&self) -> MutexGuard<'_, HashMap<Fingerprint, Left>> {
        // Every change is complete before the lock is let go.
        self.waiting.lock().unwrap_or_else(PoisonError::into_inner)
    }
}

impl Left {
    fn is_fresh(&self, now: SystemTime) -> bool {
        // A clock that was set back is no reason to keep it for longer.
        let since = now.duration_since(self.at).unwrap_or_else(|e| e.duration());
        since < WAITS
    }
}
