import PhonePasteCore
import Testing

/// Which computers the device knows, which one it sends to, and what they sent, as its person sees them.
struct SeveralComputersTests {
    private static func computer(_ id: UInt8, _ name: String) -> PairedComputer {
        PairedComputer(fingerprint: Fingerprint(bytes: [id]), name: name, identifier: "\(id)")
    }

    private let macbook = computer(1, "macbook-pro")
    private let mini = computer(2, "mac-mini")
    private let studio = computer(3, "mac-studio")
    private let link = Arrival.link("https://example.com/a", site: "example.com")
    private var all: PairedComputers { PairedComputers([macbook, mini, studio], chosen: macbook.fingerprint) }

    @Test func `a computer added to others is sent to and the others stay paired`() {
        let computers = PairedComputers([macbook]).adding(mini)

        #expect(computers.usual == mini)
        #expect(computers.others == [macbook])
    }

    @Test func `the share sheet asks only when there are several and starts with the usual one`() {
        #expect(!PairedComputers([macbook]).needsPicking)
        #expect(all.needsPicking)
        #expect(all.choosing(studio).toPickFrom == [studio, macbook, mini])
    }

    @Test func `a second computer of the same name can be told apart`() {
        let computers = PairedComputers([macbook]).adding(Self.computer(4, "macbook-pro"))
            .adding(Self.computer(5, "macbook-pro"))

        #expect(computers.all.map(\.name) == ["macbook-pro", "macbook-pro (2)", "macbook-pro (3)"])
    }

    @Test func `a computer paired once more is there once and keeps its name`() {
        #expect(all.adding(mini).all == all.all)
    }

    @Test func `pairing again replaces the pairing that no longer works`() {
        let reinstalled = Self.computer(4, "mac-mini")

        #expect(all.adding(reinstalled, insteadOf: mini.fingerprint).all == [macbook, reinstalled, studio])
    }

    @Test func `removing a computer goes on with the usual one or else one that is left`() {
        #expect(all.choosing(studio).removing(macbook).usual == studio)
        #expect(all.removing(macbook).usual == mini)
        #expect(PairedComputers([macbook]).removing(macbook).usual == nil)
    }

    @Test func `a link from one computer waits while another one sends`() {
        var arrivals = Arrivals()

        arrivals.take(link, from: macbook)
        arrivals.take(.text("482913"), from: mini)
        #expect(arrivals.newest?.arrival == .text("482913"))
        #expect(arrivals.newest?.from == mini)

        arrivals.putAway()
        #expect(arrivals.newest?.arrival == link)
        #expect(arrivals.newest?.from == macbook)
    }

    @Test func `only the last text is said to be on the clipboard`() {
        var arrivals = Arrivals()

        arrivals.take(.text("482913"), from: macbook)
        arrivals.take(.text("hunter2"), from: mini)
        arrivals.putAway()

        #expect(arrivals.newest == nil)
    }

    @Test func `leaving to paste puts the text away and keeps the link`() {
        var arrivals = Arrivals()
        arrivals.take(link, from: macbook)
        arrivals.take(.text("482913"), from: mini)

        arrivals.putAwayText()

        #expect(arrivals.newest?.arrival == link)
    }

    @Test func `a computer that is off says nothing about another one`() {
        var arrivals = Arrivals()

        arrivals.take(.failed(.outOfReach), from: mini)

        #expect(arrivals.answer(of: macbook) == nil)
        #expect(arrivals.answer(of: mini) == .failed(.outOfReach))
    }
}
