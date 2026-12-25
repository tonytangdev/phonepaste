import SwiftUI

/// Asks first: undoing it means pairing again.
struct RemovingScreen: View {
    let computer: String
    let remove: () -> Void
    let keep: () -> Void

    var body: some View {
        Plug(fit: .apart) {
            Text(computer).font(.title.bold())
        } device: {
            Text("Remove \(computer)?").font(.title2.bold())
            Text("This device and \(computer) can no longer send to each other. To undo it, you pair them again.")
            Spacer(minLength: 0)
            Button("Remove", action: remove).buttonStyle(.block)
            Button("Keep", action: keep).buttonStyle(.block)
        }
    }
}
