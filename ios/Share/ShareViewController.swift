import PhonePasteCore
import SwiftUI

/// Sends what was shared, says what happened, and disappears. With several
/// computers it first asks which one.
@objc(ShareViewController)
final class ShareViewController: UIViewController {
    private static let timeToReadSeconds = 1.6

    private let computers = Settings.computers
    private lazy var result = UIHostingController(
        rootView: ShareResult(
            computers: computers, pick: { [weak self] in self?.send(to: $0) }, done: { [weak self] in self?.finish() }))

    override func viewDidLoad() {
        super.viewDidLoad()
        addChild(result)
        result.view.frame = view.bounds
        result.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(result.view)
        result.didMove(toParent: self)
        if !computers.needsPicking { send(to: computers.usual) }
    }

    private func send(to computer: PairedComputer?) {
        Task {
            let items = extensionContext?.inputItems.compactMap { $0 as? NSExtensionItem } ?? []
            let delivery = await sendVisibly(to: computer) {
                await whatToSend(from: items.flatMap { $0.attachments ?? [] })
            }
            result.rootView.delivery = delivery
            AccessibilityNotification.Announcement(delivery.message).post()
            // A failure stays until it is dismissed: it says what to do about it.
            if case .failed = delivery { return }
            try? await Task.sleep(for: .seconds(Self.timeToReadSeconds))
            finish()
        }
    }

    private func finish() {
        extensionContext?.completeRequest(returningItems: nil)
    }
}

struct ShareResult: View {
    let computers: PairedComputers
    var delivery: Delivery?
    let pick: (PairedComputer) -> Void
    let done: () -> Void
    @State private var picked: PairedComputer?
    @State private var hasLeft = false

    init(computers: PairedComputers, pick: @escaping (PairedComputer) -> Void, done: @escaping () -> Void) {
        self.computers = computers
        self.pick = pick
        self.done = done
    }

    var body: some View {
        Plug(
            fit: isAsking ? .halfway : Fit(after: delivery), computerLook: ComputerLook(after: delivery),
            parcel: isAsking ? nil : delivery.map(ParcelPlace.init(after:)) ?? (hasLeft ? .onItsWay : .leaving)
        ) {
            if isAsking {
                Text("Which computer?").font(.title.bold()).transition(.oneAfterTheOther)
            } else {
                ComputerSays(
                    name: target?.name ?? "Your computer", delivery: delivery,
                    isOneOfSeveral: computers.needsPicking
                )
                .transition(.oneAfterTheOther)
            }
        } device: {
            if isAsking || (computers.needsPicking && !hasLeft) {
                choices
            } else {
                if let delivery {
                    if !isThere { Text(delivery.title).font(.title2.bold()) }
                    if !delivery.advice.isEmpty { Text(delivery.advice) }
                } else {
                    Text("Sending…").font(.title2.bold())
                }
                Spacer(minLength: 0)
                Button("Done", action: done).buttonStyle(.block)
            }
        }
        .task(id: isAsking) {
            guard !isAsking else { return }
            try? await Task.sleep(for: Journey.start)
            hasLeft = true
        }
    }

    /// Once one is picked they stay a moment, unseen, for the paper to come out of the button.
    @ViewBuilder private var choices: some View {
        ForEach(computers.toPickFrom, id: \.fingerprint) { computer in
            Button(computer.name) {
                guard picked == nil else { return }
                picked = computer
                pick(computer)
            }
            .buttonStyle(.block)
            .opacity(picked == nil ? 1 : 0)
            // At once, as the paper crosses no text, not even text that is fading.
            .animation(nil, value: picked)
            .transition(.identity)
            .overlay { if picked == computer { ParcelStart() } }
            .accessibilityLabel("Send to \(computer.name)")
        }
        Spacer(minLength: 0)
        Button("Cancel", action: done)
            .buttonStyle(.quiet)
            .frame(maxWidth: .infinity)
            .opacity(picked == nil ? 1 : 0)
            .animation(nil, value: picked)
            .transition(.identity)
    }

    private var isAsking: Bool { computers.needsPicking && picked == nil }
    private var target: PairedComputer? { picked ?? computers.usual }
    private var isThere: Bool { delivery?.whereabouts == .atTheComputer }
}
