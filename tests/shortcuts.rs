//! Which keys send to which device, as the menu and the hotkeys follow it.
#![expect(
    clippy::unwrap_used,
    reason = "a helper that cannot set the test up should fail it on the spot"
)]

#[expect(
    dead_code,
    reason = "shared with the other tests, which use the rest of it"
)]
mod common;
use common::computer::{Computer, StandInMemory};
use common::device;

use std::time::{Duration, Instant};

use phonepaste::{Devices, Memory, PairedDevice, Presses};

fn paired_with(names: &[&str]) -> Computer {
    let computer = Computer::new();
    for name in names {
        computer.devices.remember(device(name));
    }
    computer
}

/// Every key that does something, with where it leads.
fn keys(devices: &Devices) -> Vec<String> {
    let shortcuts = devices.shortcuts().into_iter();
    shortcuts
        .map(|(shortcut, device)| format!("{shortcut} {}", device.name))
        .collect()
}

#[test]
fn a_single_device_has_a_number_too() {
    let computer = paired_with(&["my-phone"]);

    assert_eq!(keys(&computer.devices), ["V my-phone", "1 my-phone"]);
}

#[test]
fn each_of_several_devices_has_a_number_next_to_the_usual_key() {
    let computer = paired_with(&["my-phone", "tablet"]);

    assert_eq!(
        keys(&computer.devices),
        ["V my-phone", "1 my-phone", "2 tablet"]
    );
}

#[test]
fn a_number_stays_with_its_device_when_another_one_is_removed() {
    let computer = paired_with(&["my-phone", "tablet", "other-phone"]);

    computer.devices.forget(&device("my-phone").fingerprint);

    let left = ["2 tablet", "3 other-phone"];
    assert_eq!(keys(&computer.devices), left);
    let restarted = Devices::recall(Box::new(computer.memory));
    assert_eq!(keys(&restarted), left);
}

#[test]
fn pairing_a_device_again_keeps_its_number() {
    let computer = paired_with(&["my-phone", "tablet"]);

    computer.devices.remember(device("my-phone"));

    assert_eq!(
        keys(&computer.devices),
        ["V my-phone", "1 my-phone", "2 tablet"]
    );
}

#[test]
fn a_device_that_cannot_receive_yet_has_a_number_but_not_the_usual_key() {
    let computer = Computer::new();

    computer.devices.remember(PairedDevice {
        identifier: None,
        ..device("tablet")
    });

    assert_eq!(keys(&computer.devices), ["1 tablet"]);
}

#[test]
fn a_tenth_device_has_to_be_picked_in_the_menu() {
    let names: Vec<String> = (1..=10).map(|n| format!("phone-{n}")).collect();
    let computer = paired_with(&names.iter().map(String::as_str).collect::<Vec<_>>());

    assert_eq!(
        keys(&computer.devices).last().map(String::as_str),
        Some("9 phone-9")
    );
}

#[test]
fn devices_paired_before_there_were_numbers_get_them_in_order() {
    let memory = StandInMemory::default();
    let [phone, tablet] = ["my-phone", "tablet"].map(|name| device(name).fingerprint);
    memory.write(&format!(
        "{phone} hotkey id1 my-phone\n{tablet} - id2 tablet\n"
    ));

    let devices = Devices::recall(Box::new(memory));

    assert_eq!(keys(&devices), ["V my-phone", "1 my-phone", "2 tablet"]);
}

#[test]
fn devices_that_can_receive_come_first_when_numbers_are_given_out() {
    let memory = StandInMemory::default();
    let [tablet, phone] = ["tablet", "my-phone"].map(|name| device(name).fingerprint);
    memory.write(&format!(
        "{tablet} - - tablet\n{phone} hotkey id1 my-phone\n"
    ));

    let devices = Devices::recall(Box::new(memory));

    assert_eq!(keys(&devices), ["V my-phone", "2 tablet", "1 my-phone"]);
}

#[test]
fn one_press_that_comes_in_twice_sends_once_and_pressing_again_sends_again() {
    let [phone, tablet] = ["my-phone", "tablet"].map(|name| device(name).fingerprint);
    let (mut presses, now) = (Presses::default(), Instant::now());

    assert!(presses.is_new(phone, now));
    assert!(!presses.is_new(phone, now + Duration::from_millis(50)));
    assert!(presses.is_new(tablet, now + Duration::from_millis(100)));
    assert!(presses.is_new(phone, now + Duration::from_secs(1)));
}

#[test]
fn the_menu_offers_to_send_only_where_something_can_arrive() {
    let not_listening = PairedDevice {
        listening_off: true,
        ..device("tablet")
    };
    let only_sends = PairedDevice {
        identifier: None,
        ..device("other-phone")
    };

    assert_eq!(device("my-phone").obstacle(), None);
    for blocked in [not_listening, only_sends] {
        assert!(blocked.obstacle().is_some(), "{}", blocked.name);
    }
}
