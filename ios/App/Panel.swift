import SwiftUI

/// What is seldom needed, together and out of the way of the main thing to do.
struct Panel<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        VStack(spacing: 0) {
            Group(subviews: content) { rows in
                ForEach(rows) { row in
                    row
                    if row.id != rows.last?.id {
                        Rectangle().fill(.white.opacity(0.16)).frame(height: 1).padding(.horizontal, 18)
                    }
                }
            }
        }
        .background(Color.onBlock)
        .clipShape(.rect(cornerRadius: 24, style: .continuous))
    }
}

/// A whole row to tap; `leadsOn` when it opens another screen.
struct PanelButtonStyle: ButtonStyle {
    var leadsOn = false
    @Environment(\.dynamicTypeSize) private var textSize

    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 16) {
            configuration.label.multilineTextAlignment(.leading)
            Spacer(minLength: 0)
            // The largest text needs the whole row, or breaks in the middle of a word.
            if leadsOn, !textSize.isAccessibilitySize {
                Image(systemName: "chevron.forward").accessibilityHidden(true)
            }
        }
        .font(.headline)
        .padding(.horizontal, 18)
        .padding(.vertical, 12)
        .frame(minHeight: 54)
        .background(.black.opacity(configuration.isPressed ? 0.12 : 0))
        .contentShape(.rect)
        .hoverEffect()
    }
}
