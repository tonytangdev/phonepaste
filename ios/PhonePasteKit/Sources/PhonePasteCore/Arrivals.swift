/// What asking each computer led to, and what they sent until the person has dealt with it.
public struct Arrivals: Equatable, Sendable {
    public struct Sent: Equatable, Sendable {
        public let arrival: Arrival
        public let from: PairedComputer
    }

    private var waiting: [Sent] = []
    private var answers: [Fingerprint: Arrival] = [:]

    public init() {}

    /// What to show now: the newest, since the person has just sent it.
    public var newest: Sent? { waiting.first }

    /// What asking `computer` last led to; nil until it was first asked. Only the one that
    /// is sent to is worth a word: another may well be off, or at work.
    public func answer(of computer: PairedComputer) -> Arrival? { answers[computer.fingerprint] }

    public mutating func take(_ arrival: Arrival, from computer: PairedComputer) {
        guard arrival.isHere else {
            answers[computer.fingerprint] = arrival
            return
        }
        // A computer keeps only the last thing it sent, and a text is on the clipboard
        // already. A link from another computer still waits to be opened.
        waiting.removeAll { $0.from.fingerprint == computer.fingerprint || $0.arrival.isText }
        waiting.insert(Sent(arrival: arrival, from: computer), at: 0)
    }

    /// The person has dealt with the newest.
    public mutating func putAway() {
        if !waiting.isEmpty { waiting.removeFirst() }
    }

    /// The person has left, to paste.
    public mutating func putAwayText() { waiting.removeAll { $0.arrival.isText } }
}

extension Arrival {
    fileprivate var isText: Bool { if case .text = self { true } else { false } }
}
