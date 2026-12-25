/// The computers this device is paired with, in the order they were added, and
/// the one it usually sends to.
public struct PairedComputers: Equatable, Sendable {
    public let all: [PairedComputer]
    private let chosen: Fingerprint?

    public init(_ all: [PairedComputer] = [], chosen: Fingerprint? = nil) {
        self.all = all
        self.chosen = chosen
    }

    /// Nil only when there is none at all.
    public var usual: PairedComputer? { all.first { $0.fingerprint == chosen } ?? all.first }
    public var others: [PairedComputer] { all.filter { $0 != usual } }
    /// The usual one first, for the person to pick from.
    public var toPickFrom: [PairedComputer] { all.filter { $0 == usual } + others }

    /// Whether the share sheet asks which one. With several it always does: what is
    /// sent is often a password, and cannot be taken back.
    public var needsPicking: Bool { all.count > 1 }

    public func choosing(_ computer: PairedComputer) -> Self { Self(all, chosen: computer.fingerprint) }

    /// With `new`, which is the usual one from now on: the person has just reached for it.
    /// It takes the place of `old`, whose pairing no longer worked, and of its own earlier self.
    public func adding(_ new: PairedComputer, insteadOf old: Fingerprint? = nil) -> Self {
        let isReplaced = { (one: PairedComputer) in one.fingerprint == new.fingerprint || one.fingerprint == old }
        let place = all.firstIndex(where: isReplaced) ?? all.count
        var kept = all.filter { !isReplaced($0) }
        let named = PairedComputer(
            fingerprint: new.fingerprint, name: nameApart(new.name, from: kept.map(\.name)),
            identifier: new.identifier)
        kept.insert(named, at: min(place, kept.count))
        return Self(kept, chosen: new.fingerprint)
    }

    public func removing(_ computer: PairedComputer) -> Self {
        Self(all.filter { $0.fingerprint != computer.fingerprint }, chosen: usual?.fingerprint)
    }
}

/// Many computers are called the same out of the box, and the name is all there is to pick by.
private func nameApart(_ name: String, from taken: [String]) -> String {
    var apart = name
    var number = 2
    while taken.contains(apart) {
        apart = "\(name) (\(number))"
        number += 1
    }
    return apart
}
