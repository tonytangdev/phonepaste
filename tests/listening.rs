//! Knowing which phones listen, so that nothing is sent to one that does not:
//! the HTTP API, with stand-ins for the computer, its memory and the way there.
#![expect(
    clippy::unwrap_used,
    reason = "a helper that cannot set the test up should fail it on the spot"
)]

use std::sync::atomic::{AtomicUsize, Ordering};

#[expect(
    dead_code,
    reason = "shared with the other tests, which use the rest of it"
)]
mod common;
use common::computer::Computer;
use common::{FakeDesktop, device};

use phonepaste::{
    Courier, Devices, Fingerprint, Outbox, Parcel, Receipt, Route, Undelivered, send_clipboard_to,
};

/// A way that always leads there, and counts how often it was taken.
#[derive(Default)]
struct OpenWay(AtomicUsize);

impl Courier for OpenWay {
    fn deliver(&self, _: &Parcel<'_>, _: Route) -> Result<Receipt, Undelivered> {
        self.0.fetch_add(1, Ordering::Relaxed);
        Ok(Receipt {
            status: 200,
            tailscale: None,
        })
    }
}

/// The person presses the hotkey: how often the phone was tried, and what they are told.
fn press_the_hotkey(devices: &Devices) -> (usize, String) {
    let desktop = FakeDesktop {
        clipboard: "hunter2".into(),
        ..Default::default()
    };
    let way = OpenWay::default();
    let phone = devices.hotkey_goes_to().unwrap();
    send_clipboard_to(&desktop, &way, &Outbox::default(), devices, &phone);
    (way.0.into_inner(), desktop.notifications().concat())
}

fn computer_with_a_phone() -> (Computer, Fingerprint) {
    let computer = Computer::new();
    let phone = device("my-phone");
    computer.devices.remember(phone.clone());
    (computer, phone.fingerprint)
}

#[tokio::test]
async fn nothing_is_sent_to_a_phone_that_does_not_listen_until_it_does_again() {
    let (computer, phone) = computer_with_a_phone();

    let status = computer
        .hears_listening(phone, "off", "/listening", "")
        .await;
    assert_eq!(status, 200);
    let (tries, told) = press_the_hotkey(&computer.devices);
    assert_eq!(tries, 0);
    assert!(told.contains("my-phone is not listening"), "{told}");

    computer
        .hears_listening(phone, "on", "/listening", "")
        .await;
    let (tries, told) = press_the_hotkey(&computer.devices);
    assert_eq!((tries, told.as_str()), (1, "Sent to my-phone"));
}

#[tokio::test]
async fn a_phone_that_could_not_say_so_earlier_says_it_with_its_next_send() {
    let (computer, phone) = computer_with_a_phone();

    computer
        .hears_listening(phone, "off", "/send", "hello")
        .await;

    assert_eq!(press_the_hotkey(&computer.devices).0, 0);
}

#[tokio::test]
async fn a_phone_that_does_not_listen_is_still_known_not_to_after_a_restart() {
    let (computer, phone) = computer_with_a_phone();

    computer
        .hears_listening(phone, "off", "/listening", "")
        .await;

    let restarted = Devices::recall(Box::new(computer.memory.clone()));
    assert_eq!(press_the_hotkey(&restarted).0, 0);
}

#[tokio::test]
async fn a_phone_that_says_nothing_about_listening_changes_nothing() {
    let (computer, phone) = computer_with_a_phone();
    computer
        .hears_listening(phone, "off", "/listening", "")
        .await;

    computer.hears(phone, "/send", "hello").await;
    computer
        .hears_listening(phone, "perhaps", "/listening", "")
        .await;

    assert_eq!(press_the_hotkey(&computer.devices).0, 0);
}

#[tokio::test]
async fn a_stranger_cannot_say_whether_a_phone_listens() {
    let (computer, _) = computer_with_a_phone();
    let stranger = Fingerprint::of_certificate(b"stranger");

    let status = computer
        .hears_listening(stranger, "off", "/listening", "")
        .await;

    assert_eq!(status, 403);
    assert_eq!(press_the_hotkey(&computer.devices).0, 1);
}
