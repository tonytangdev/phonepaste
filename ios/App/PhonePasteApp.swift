import PhonePasteCore
import SwiftUI

@main
struct PhonePasteApp: App {
    private enum Aside {
        /// `insteadOf` is a computer whose pairing no longer works.
        case pairing(insteadOf: PairedComputer?)
        case removing(PairedComputer)
    }

    @State private var computers = Settings.computers
    @State private var aside: Aside?

    var body: some Scene {
        WindowGroup {
            if let usual = computers.usual {
                switch aside {
                case nil:
                    SendingScreen(
                        computers: computers, usual: usual,
                        choose: { keep(computers.choosing($0)) },
                        add: { aside = .pairing(insteadOf: nil) },
                        remove: { aside = .removing(usual) },
                        pairAgain: { aside = .pairing(insteadOf: usual) })
                case .pairing(let old):
                    PairingScreen(cancel: { aside = nil }, paired: { add($0, insteadOf: old) })
                case .removing(let computer):
                    RemovingScreen(
                        computer: computer.name,
                        remove: { keep(computers.removing(computer)) },
                        keep: { aside = nil })
                }
            } else {
                PairingScreen(cancel: nil, paired: { add($0, insteadOf: nil) })
            }
        }
    }

    private func add(_ computer: PairedComputer, insteadOf old: PairedComputer?) {
        Settings.add(computer, insteadOf: old)
        computers = Settings.computers
        aside = nil
    }

    private func keep(_ new: PairedComputers) {
        Settings.computers = new
        computers = new
        aside = nil
    }
}
