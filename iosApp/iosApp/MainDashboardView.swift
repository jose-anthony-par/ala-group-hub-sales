import SwiftUI
import Shared
import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI

struct MainDashboardView: View {
    let session: AuthSession
    let onLogout: () -> Void

    @StateViewModel var customerViewModel = KoinDependencies().customerViewModel
    @StateViewModel var catalogueViewModel = KoinDependencies().catalogueViewModel
    @StateViewModel var followUpViewModel = KoinDependencies().followUpViewModel

    private let syncManager = KoinDependencies().syncManager

    @State private var isSyncing = false
    @State private var pendingOutboxCount = 0
    @State private var syncBannerMessage: String?
    @State private var syncBannerIsError = false

    var body: some View {
        ZStack(alignment: .top) {
            TabView {
                NavigationStack {
                    ClientsView(
                        customerViewModel: customerViewModel,
                        onRefresh: { await triggerSync(showSuccessBanner: true) }
                    )
                    .navigationTitle("Clients")
                    .toolbar { dashboardToolbar }
                }
                .tabItem {
                    Label("Clients", systemImage: "person.2.fill")
                }

                NavigationStack {
                    ApprovalsView(
                        customerViewModel: customerViewModel,
                        onRefresh: { await triggerSync(showSuccessBanner: true) }
                    )
                    .navigationTitle("Approvals")
                    .toolbar { dashboardToolbar }
                }
                .tabItem {
                    Label("Approvals", systemImage: "checkmark.seal.fill")
                }

                NavigationStack {
                    FollowUpsView(
                        followUpViewModel: followUpViewModel,
                        onRefresh: { await triggerSync(showSuccessBanner: true) }
                    )
                    .navigationTitle("Follow-ups")
                    .toolbar { dashboardToolbar }
                }
                .tabItem {
                    Label("Follow-ups", systemImage: "calendar.badge.clock")
                }

                NavigationStack {
                    CatalogueView(
                        catalogueViewModel: catalogueViewModel,
                        customerViewModel: customerViewModel
                    )
                    .navigationTitle("Showroom")
                    .toolbar { dashboardToolbar }
                }
                .tabItem {
                    Label("Catalogue", systemImage: "car.2.fill")
                }
            }
            .tint(AlaTheme.primary)

            if let message = syncBannerMessage {
                HStack(spacing: 8) {
                    Image(systemName: syncBannerIsError ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                    Text(message)
                        .font(.caption.weight(.semibold))
                        .multilineTextAlignment(.leading)
                    Spacer(minLength: 4)
                    Button {
                        withAnimation { syncBannerMessage = nil }
                    } label: {
                        Image(systemName: "xmark")
                            .font(.caption2.bold())
                    }
                }
                .foregroundColor(.white)
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .background((syncBannerIsError ? Color.red : AlaTheme.secondary).opacity(0.95))
                .cornerRadius(12)
                .shadow(radius: 4)
                .padding(.horizontal, 16)
                .padding(.top, 8)
                .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .task(id: session.user.id) {
            await triggerSync(showSuccessBanner: false)
        }
        .task(id: session.user.id) {
            pendingOutboxCount = syncManager.outbox.count
            do {
                let sequence = asyncSequence(for: syncManager.outboxFlow)
                for try await items in sequence {
                    pendingOutboxCount = items.count
                }
            } catch {
                // Ignore cancellation on logout/disappear
            }
        }
    }

    @ToolbarContentBuilder
    private var dashboardToolbar: some ToolbarContent {
        ToolbarItem(placement: .navigationBarLeading) {
            Text(session.user.fullName)
                .font(.caption.weight(.medium))
                .foregroundColor(AlaTheme.textMuted)
                .lineLimit(1)
        }
        ToolbarItemGroup(placement: .navigationBarTrailing) {
            Button {
                Task { await triggerSync(showSuccessBanner: true) }
            } label: {
                if isSyncing {
                    ProgressView()
                } else if pendingOutboxCount > 0 {
                    ZStack(alignment: .topTrailing) {
                        Image(systemName: "arrow.triangle.2.circlepath")
                        Text(pendingOutboxCount > 99 ? "99+" : "\(pendingOutboxCount)")
                            .font(.system(size: 9, weight: .bold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 4)
                            .padding(.vertical, 1)
                            .background(Color.orange)
                            .clipShape(Capsule())
                            .offset(x: 8, y: -6)
                    }
                } else {
                    Image(systemName: "arrow.triangle.2.circlepath")
                }
            }
            .disabled(isSyncing)

            Button(role: .destructive, action: onLogout) {
                Image(systemName: "rectangle.portrait.and.arrow.right")
            }
        }
    }

    @MainActor
    private func triggerSync(showSuccessBanner: Bool) async {
        guard !isSyncing else { return }
        isSyncing = true
        defer { isSyncing = false }
        do {
            _ = try await asyncFunction(for: syncManager.performFullSync())
            if let error = syncManager.syncState as? SyncState.Error {
                showToast(error.error, isError: true)
            } else if showSuccessBanner {
                if let success = syncManager.syncState as? SyncState.Success {
                    showToast(success.message, isError: false)
                } else {
                    showToast("Sync complete", isError: false)
                }
            }
        } catch {
            showToast("Sync error: \(error.localizedDescription)", isError: true)
        }
    }

    @MainActor
    private func showToast(_ text: String, isError: Bool) {
        withAnimation {
            syncBannerIsError = isError
            syncBannerMessage = text
        }
        let duration: UInt64 = isError ? 5_000_000_000 : 2_500_000_000
        Task {
            try? await Task.sleep(nanoseconds: duration)
            withAnimation {
                if syncBannerMessage == text {
                    syncBannerMessage = nil
                }
            }
        }
    }
}
