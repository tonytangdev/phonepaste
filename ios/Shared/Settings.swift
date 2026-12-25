import Foundation
import PhonePasteAdapters
import PhonePasteCore
import Security

/// What the app remembers. The share extension is a separate program, so it is
/// kept where both can read it.
enum Settings {
    private static let group = "group.io.github.tonytangdev.phonepaste"
    private static var shared: UserDefaults? { UserDefaults(suiteName: group) }

    static var computers: PairedComputers {
        get {
            keepTheOnlyComputer()
            let kept = shared?.array(forKey: "computers") as? [[String]] ?? []
            return PairedComputers(
                kept.compactMap(computer(in:)),
                chosen: shared?.string(forKey: "usual_computer").flatMap(Fingerprint.init(hex:)))
        }
        set {
            for old in computers.all where !newValue.all.contains(where: { $0.fingerprint == old.fingerprint }) {
                LastAddress(of: old).forget()
            }
            shared?.set(newValue.all.map { [$0.fingerprint.hex, $0.identifier, $0.name] }, forKey: "computers")
            shared?.set(newValue.usual?.fingerprint.hex, forKey: "usual_computer")
        }
    }

    /// Remembers a computer paired just now, and where it was found while pairing.
    static func add(_ computer: PairedComputer, insteadOf old: PairedComputer?) {
        computers = computers.adding(computer, insteadOf: old?.fingerprint)
        let found = LastAddress(of: nil)
        let kept = LastAddress(of: computer)
        kept.address = found.address
        kept.tailscaleAddress = found.tailscaleAddress
        found.forget()
    }

    /// The network as this device, or nil when the keychain is out of reach. `computer`
    /// is nil for one that is still being paired.
    static func neighbourhood(of computer: PairedComputer?) -> NeighbourhoodOverTLS<LastAddress>? {
        identity.map { NeighbourhoodOverTLS(identity: $0, lastSeen: LastAddress(of: computer)) }
    }

    struct LastAddress: LastSeen {
        private let name: String

        init(of computer: PairedComputer?) { name = computer?.fingerprint.hex ?? "pairing" }

        var address: String? {
            get { shared?.string(forKey: "last_seen_\(name)") }
            nonmutating set { shared?.set(newValue, forKey: "last_seen_\(name)") }
        }

        var tailscaleAddress: String? {
            get { shared?.string(forKey: "tailscale_\(name)") }
            nonmutating set { shared?.set(newValue, forKey: "tailscale_\(name)") }
        }

        func forget() {
            address = nil
            tailscaleAddress = nil
        }
    }

    private static func computer(in kept: [String]) -> PairedComputer? {
        guard kept.count == 3, let fingerprint = Fingerprint(hex: kept[0]) else { return nil }
        return PairedComputer(fingerprint: fingerprint, name: kept[2], identifier: kept[1])
    }

    /// Up to 0.11 a device had one computer, kept under names of its own. It stays paired.
    private static func keepTheOnlyComputer() {
        guard let shared, let kept = shared.stringArray(forKey: "computer") else { return }
        if let only = computer(in: kept) {
            shared.set([kept], forKey: "computers")
            let seen = LastAddress(of: only)
            seen.address = shared.string(forKey: "computer_last_seen")
            seen.tailscaleAddress = shared.string(forKey: "computer_tailscale")
        }
        for name in ["computer", "computer_last_seen", "computer_tailscale"] { shared.removeObject(forKey: name) }
    }

    /// Made the first time it is needed. It stays on this device, and is there
    /// for the share sheet once the device has been unlocked after a restart.
    private static var identity: Identity? {
        let item: [CFString: Any] = [
            kSecClass: kSecClassGenericPassword, kSecAttrService: "phonepaste", kSecAttrAccount: "identity",
            kSecAttrAccessGroup: group,
        ]
        var found: CFTypeRef?
        let status = SecItemCopyMatching(item.merging([kSecReturnData: true]) { $1 } as CFDictionary, &found)
        if status == errSecSuccess, let kept = found as? Data { return try? Identity(kept: kept) }
        // Only when there is none: a new identity means pairing again.
        guard status == errSecItemNotFound, let new = try? Identity() else { return nil }
        let kept: [CFString: Any] = [
            kSecValueData: new.kept, kSecAttrAccessible: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
        ]
        return SecItemAdd(item.merging(kept) { $1 } as CFDictionary, nil) == errSecSuccess ? new : nil
    }
}

func sendToComputer(_ content: String, _ computer: PairedComputer?) async -> Delivery {
    guard let neighbourhood = Settings.neighbourhood(of: computer) else {
        return .failed(.locked)
    }
    return await send(content, to: computer, over: neighbourhood)
}
