import SwiftUI
import UIKit
import AVFoundation
import BookAmigoShared

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }
    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

final class IntroPlayerUIView: UIView {
    private let playerLayer = AVPlayerLayer()
    private var endObserver: NSObjectProtocol?

    init(url: URL, onFinished: @escaping () -> Void) {
        super.init(frame: .zero)
        backgroundColor = UIColor(red: 11.0 / 255.0, green: 23.0 / 255.0, blue: 57.0 / 255.0, alpha: 1.0)
        let player = AVPlayer(url: url)
        player.actionAtItemEnd = .pause
        playerLayer.player = player
        playerLayer.videoGravity = .resizeAspect
        layer.addSublayer(playerLayer)

        endObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemDidPlayToEndTime,
            object: player.currentItem,
            queue: .main
        ) { _ in
            onFinished()
        }
        player.play()
    }

    required init?(coder: NSCoder) {
        nil
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        playerLayer.frame = bounds
    }

    deinit {
        if let endObserver {
            NotificationCenter.default.removeObserver(endObserver)
        }
        playerLayer.player?.pause()
    }
}

struct IntroSplashPlayerRepresentable: UIViewRepresentable {
    let url: URL
    let onFinished: () -> Void

    func makeUIView(context: Context) -> IntroPlayerUIView {
        IntroPlayerUIView(url: url, onFinished: onFinished)
    }

    func updateUIView(_ uiView: IntroPlayerUIView, context: Context) {}
}

struct ContentView: View {
    @State private var showIntroVideo: Bool = Bundle.main.url(forResource: "bookamigo_intro", withExtension: "mp4") != nil

    var body: some View {
        ZStack {
            ComposeView().ignoresSafeArea(.keyboard)
            if showIntroVideo, let url = Bundle.main.url(forResource: "bookamigo_intro", withExtension: "mp4") {
                ZStack(alignment: .topTrailing) {
                    Color(red: 11.0 / 255.0, green: 23.0 / 255.0, blue: 57.0 / 255.0)
                        .ignoresSafeArea()
                    IntroSplashPlayerRepresentable(url: url) {
                        withAnimation(.easeOut(duration: 0.25)) {
                            showIntroVideo = false
                        }
                    }
                    .ignoresSafeArea()

                    Button {
                        withAnimation(.easeOut(duration: 0.25)) {
                            showIntroVideo = false
                        }
                    } label: {
                        Text("Skip")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(Color(red: 1.0, green: 0.824, blue: 0.353))
                            .padding(.horizontal, 14)
                            .padding(.vertical, 6)
                            .background(Color(red: 11.0 / 255.0, green: 23.0 / 255.0, blue: 57.0 / 255.0).opacity(0.75))
                            .clipShape(Capsule())
                            .overlay(
                                Capsule().stroke(Color(red: 0.957, green: 0.714, blue: 0.141).opacity(0.7), lineWidth: 1)
                            )
                    }
                    .padding(.top, 54)
                    .padding(.trailing, 16)
                }
                .onAppear {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 8.5) {
                        withAnimation(.easeOut(duration: 0.25)) {
                            showIntroVideo = false
                        }
                    }
                }
            }
        }
    }
}
