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
    @State private var syncBannerMessage: String?

    var body: some View {
        ZStack(alignment: .top) {
            TabView {
                NavigationStack {
                    ClientsView(customerViewModel: customerViewModel)
                        .navigationTitle("Clients")
                        .toolbar { dashboardToolbar }
                }
                .tabItem {
                    Label("Clients", systemImage: "person.2.fill")
                }

                NavigationStack {
                    ApprovalsView(customerViewModel: customerViewModel)
                        .navigationTitle("Approvals")
                        .toolbar { dashboardToolbar }
                }
                .tabItem {
                    Label("Approvals", systemImage: "checkmark.seal.fill")
                }

                NavigationStack {
                    FollowUpsView(followUpViewModel: followUpViewModel)
                        .navigationTitle("Follow-ups")
                        .toolbar { dashboardToolbar }
                }
                .tabItem {
                    Label("Follow-ups", systemImage: "calendar.badge.clock")
                }

                NavigationStack {
                    CatalogueView(catalogueViewModel: catalogueViewModel)
                        .navigationTitle("Showroom")
                        .toolbar { dashboardToolbar }
                }
                .tabItem {
                    Label("Catalogue", systemImage: "car.2.fill")
                }
            }
            .tint(AlaTheme.primary)

            if let message = syncBannerMessage {
                Text(message)
                    .font(.caption.weight(.semibold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(AlaTheme.primary.opacity(0.95))
                    .clipShape(Capsule())
                    .shadow(radius: 4)
                    .padding(.top, 8)
                    .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .task {
            await triggerSync(showBanner: false)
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
                Task { await triggerSync(showBanner: true) }
            } label: {
                if isSyncing {
                    ProgressView()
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
    private func triggerSync(showBanner: Bool) async {
        guard !isSyncing else { return }
        isSyncing = true
        defer { isSyncing = false }
        do {
            _ = try await asyncFunction(for: syncManager.performFullSync())
            if showBanner {
                if let success = syncManager.syncState as? SyncState.Success {
                    showToast(success.message)
                } else if let error = syncManager.syncState as? SyncState.Error {
                    showToast(error.error)
                } else {
                    showToast("Sync complete")
                }
            }
        } catch {
            if showBanner {
                showToast("Sync error: \(error.localizedDescription)")
            }
        }
    }

    @MainActor
    private func showToast(_ text: String) {
        withAnimation {
            syncBannerMessage = text
        }
        Task {
            try? await Task.sleep(nanoseconds: 2_500_000_000)
            withAnimation {
                if syncBannerMessage == text {
                    syncBannerMessage = nil
                }
            }
        }
    }
}
