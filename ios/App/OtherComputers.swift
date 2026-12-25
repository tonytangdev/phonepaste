import PhonePasteCore
import SwiftUI

/// Under the computer that is sent to: one tap makes another take its place.
struct OtherComputers: View {
    let others: [PairedComputer]
    let isSending: Bool
    let choose: (PairedComputer) -> Void

    var body: some View {
        Wrap(spacing: 8) {
            ForEach(others, id: \.fingerprint) { computer in
                Button {
                    choose(computer)
                } label: {
                    Label(computer.name, systemImage: "arrow.left.arrow.right")
                        .font(.subheadline.weight(.semibold))
                        .multilineTextAlignment(.leading)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .frame(minHeight: 44)
                        // Of the ink, since the block is only an outline while its computer is out of reach.
                        .background(.foreground.opacity(0.14), in: .capsule)
                        .contentShape(.capsule)
                        .contentShape(.hoverEffect, .capsule)
                        .hoverEffect()
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Send to \(computer.name) instead")
            }
        }
        .padding(.top, 10)
        // Keeps its place while sending, out of the way of the paper, which passes here.
        .opacity(isSending ? 0 : 1)
        .animation(isSending ? nil : .easeOut(duration: 0.2).delay(0.25), value: isSending)
        .disabled(isSending)
    }
}

/// Puts views in a row, and goes on in the next one when they do not fit.
private struct Wrap: Layout {
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let frames = frames(of: subviews, within: proposal.width ?? .infinity)
        return CGSize(width: frames.map(\.maxX).max() ?? 0, height: frames.map(\.maxY).max() ?? 0)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (view, frame) in zip(subviews, frames(of: subviews, within: bounds.width)) {
            view.place(
                at: CGPoint(x: bounds.minX + frame.minX, y: bounds.minY + frame.minY),
                proposal: ProposedViewSize(frame.size))
        }
    }

    private func frames(of subviews: Subviews, within width: CGFloat) -> [CGRect] {
        var next = CGPoint.zero
        var rowHeight: CGFloat = 0
        return subviews.map { view in
            let size = view.sizeThatFits(ProposedViewSize(width: width, height: nil))
            if next.x > 0, next.x + size.width > width {
                next = CGPoint(x: 0, y: next.y + rowHeight + spacing)
                rowHeight = 0
            }
            defer {
                next.x += size.width + spacing
                rowHeight = max(rowHeight, size.height)
            }
            return CGRect(origin: next, size: size)
        }
    }
}
