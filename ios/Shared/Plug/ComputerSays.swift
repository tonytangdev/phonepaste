import PhonePasteCore
import SwiftUI

/// What the computer's block says: its name, or what became of what it was sent.
struct ComputerSays: View {
    let name: String
    let delivery: Delivery?
    var isOneOfSeveral = false
    /// Whether something it sent is here to deal with.
    var hasSent = false

    var body: some View {
        // On top of each other, so that one does not push the other away while they change places.
        ZStack(alignment: .topLeading) {
            if let delivery, delivery.whereabouts == .atTheComputer {
                VStack(alignment: .leading, spacing: 6) {
                    Image(systemName: delivery.isDone ? "checkmark.circle.fill" : "exclamationmark.circle.fill")
                        .font(.largeTitle)
                        .accessibilityHidden(true)
                    Text(delivery.title).font(.title2.bold())
                    Text(name).opacity(0.8)
                }
                .transition(.oneAfterTheOther)
            } else {
                VStack(alignment: .leading, spacing: 6) {
                    Text(label).opacity(0.8)
                    Text(name).font(.title.bold())
                }
                .transition(.oneAfterTheOther)
            }
        }
    }

    private var label: String {
        if delivery == .failed(.someoneElse) { return "Not your computer" }
        if hasSent { return "From" }
        return isOneOfSeveral ? "Sends to" : "Paired with"
    }
}

extension Delivery {
    fileprivate var isDone: Bool { self == .opened || self == .copied }
}

extension AnyTransition {
    /// Text that fades over other text cannot be read. This also gives the
    /// paper time to get there before the computer says so.
    static var oneAfterTheOther: AnyTransition {
        .asymmetric(
            insertion: .opacity.animation(.easeOut(duration: 0.2).delay(0.25)),
            removal: .opacity.animation(.easeOut(duration: 0.15)))
    }
}
