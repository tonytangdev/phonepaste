import PhonePasteCore
import SwiftUI

/// Sends the clipboard to the usual computer, tries it, and gets what every
/// computer sends for as long as the app is in front.
struct SendingScreen: View {
    let computers: PairedComputers
    let usual: PairedComputer
    let choose: (PairedComputer) -> Void
    let add: () -> Void
    let remove: () -> Void
    let pairAgain: () -> Void

    private struct Asking: Equatable {
        let isInFront: Bool
        let computers: [PairedComputer]
    }

    @State private var arrivals = Arrivals()
    @Environment(\.scenePhase) private var scenePhase
    @State private var parcel: ParcelPlace?
    @State private var delivery: Delivery?

    var body: some View {
        Plug(
            fit: isWaiting ? .halfway : Fit(after: outcome), computerLook: ComputerLook(after: outcome),
            parcel: parcel
        ) {
            ComputerSays(
                name: arrivals.newest?.from.name ?? usual.name, delivery: outcome,
                isOneOfSeveral: !computers.others.isEmpty, hasSent: arrivals.newest != nil)
            if arrivals.newest == nil, !computers.others.isEmpty {
                OtherComputers(others: computers.others, isSending: isSending, choose: change)
            }
            if let key, outcome == nil, arrivals.newest == nil {
                Text("Press ⌃⌥⌘\(key) there (Ctrl+Alt+Win+\(key) on Windows) to send its clipboard here.")
                    .accessibilityLabel(
                        "Press Control Option Command \(key) there, or Control Alt Windows \(key) on Windows, to send its clipboard here."
                    )
                    .padding(.top, 6)
                    // Keeps its place, out of the way of the paper.
                    .opacity(isSending ? 0 : 1)
                    .animation(nil, value: isSending)
            }
        } device: {
            if let newest = arrivals.newest {
                ArrivedView(arrival: newest.arrival, done: putAway)
            } else {
                controls.allowsHitTesting(!isSending)
            }
        }
        // Choosing another one does not start over: what is on its way would be lost.
        .task(id: Asking(isInFront: scenePhase != .background, computers: computers.all)) {
            guard scenePhase != .background else {
                // They left to paste it. A link still waits to be opened.
                arrivals.putAwayText()
                settle()
                return
            }
            await withDiscardingTaskGroup { group in
                for computer in computers.all {
                    guard let neighbourhood = Settings.neighbourhood(of: computer) else { return }
                    group.addTask {
                        await keepAsking(computer, over: neighbourhood) { await take($0, from: computer) }
                    }
                }
            }
        }
        .sensoryFeedback(trigger: arrivals.newest) { _, newest in newest == nil ? nil : .success }
        .sensoryFeedback(trigger: delivery) { _, delivery in
            switch delivery {
            case .opened, .copied: .success
            case .failed: .error
            case nil: nil
            }
        }
    }

    @ViewBuilder private var controls: some View {
        if let outcome, case .failed(let problem) = outcome {
            let title = delivery?.title ?? answer?.title ?? ""
            let advice = delivery?.advice ?? answer?.advice ?? ""
            if outcome.whereabouts != .atTheComputer { Text(title).font(.title2.bold()) }
            if !advice.isEmpty { Text(advice) }
            if problem.needsPairing { Button("Pair again", action: pairAgain).buttonStyle(.block) } else { paste }
        } else {
            Spacer(minLength: 0)
            Text("Send the clipboard")
                .font(.title2.bold())
                .frame(maxWidth: .infinity)
                // Out of the way of the paper, which passes here.
                .opacity(isSending ? 0 : 1)
                .animation(nil, value: isSending)
            paste
            Text("Or share a link or text from any app and pick PhonePaste.")
                .opacity(isSending ? 0 : 1)
                .overlay(alignment: .top) {
                    Text("Sending…").font(.headline).opacity(isSending ? 1 : 0)
                }
                .animation(nil, value: isSending)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
        }
        Spacer(minLength: 12)
        Panel {
            Button("Send a test") { deliver { "Hello from PhonePaste" } }.buttonStyle(PanelButtonStyle())
            Button("Add a computer", action: add).buttonStyle(PanelButtonStyle(leadsOn: true))
            Button("Remove \(usual.name)", action: remove).buttonStyle(PanelButtonStyle(leadsOn: true))
        }
        FeedbackButton()
    }

    private var paste: some View {
        PasteControl { items in deliver { await whatToSend(from: items) } }
            .frame(maxWidth: 300)
            .frame(height: PasteControl.height)
            .overlay { if parcel == .leaving { ParcelStart() } }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 6)
    }

    private var isSending: Bool { parcel == .leaving || parcel == .onItsWay }
    private var isWaiting: Bool { arrivals.newest == nil && answer == nil && delivery == nil && !isSending }

    /// What asking the usual computer last led to; nil until it was first asked.
    private var answer: Arrival? { arrivals.answer(of: usual) }

    /// The last one of the keys that send here, once the computer has said so.
    private var key: String? { if case .nothing(let key) = answer { key } else { nil } }

    /// What became of the last send or, before there was one, of asking.
    private var outcome: Delivery? {
        if let delivery { return delivery }
        guard !isSending, arrivals.newest == nil, case .failed(let problem) = answer else { return nil }
        return .failed(problem)
    }

    private func take(_ new: Arrival, from computer: PairedComputer) async {
        guard new.isHere else { return arrivals.take(new, from: computer) }
        if case .text(let text) = new { copyFromComputer(text) }
        // One paper at a time.
        while isSending { try? await Task.sleep(for: Journey.start) }
        delivery = nil
        arrivals.take(new, from: computer)
        parcel = .atTheComputer
        try? await Task.sleep(for: Journey.start)
        settle()
        AccessibilityNotification.Announcement("\(new.title). \(new.advice)").post()
    }

    private func putAway() {
        arrivals.putAway()
        settle()
    }

    /// The paper lies here for as long as there is something to deal with.
    private func settle() {
        guard !isSending else { return }
        parcel = arrivals.newest == nil ? nil : .here
    }

    private func change(to computer: PairedComputer) {
        delivery = nil
        parcel = nil
        choose(computer)
    }

    private func deliver(_ content: @escaping @MainActor () async -> String) {
        guard !isSending else { return }
        parcel = .leaving
        delivery = nil
        Task {
            try? await Task.sleep(for: Journey.start)
            parcel = .onItsWay
            let outcome = await sendVisibly(to: usual, content)
            parcel = ParcelPlace(after: outcome)
            delivery = outcome
            AccessibilityNotification.Announcement(outcome.message).post()
        }
    }
}
