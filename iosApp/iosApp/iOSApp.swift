import SwiftUI
import Shared
import KMPObservableViewModelSwiftUI

@main
struct iOSApp: App {
    init() {
        KoinKt.doInitKoin()
    }

    var body: some Scene {
        WindowGroup {
            RootView()
        }
    }
}

enum AlaTheme {
    static let primary = Color(red: 0.118, green: 0.251, blue: 0.686)     // #1E40AF
    static let secondary = Color(red: 0.051, green: 0.580, blue: 0.533)   // #0D9488
    static let tealDark = Color(red: 0.059, green: 0.463, blue: 0.431)    // #0F766E
    static let amber = Color(red: 0.706, green: 0.325, blue: 0.035)       // #B45309
    static let amberBg = Color(red: 1.0, green: 0.984, blue: 0.922)       // #FFFBEB
    static let amberBorder = Color(red: 0.992, green: 0.902, blue: 0.541) // #FDE68A
    static let amberText = Color(red: 0.573, green: 0.251, blue: 0.055)   // #92400E
    static let background = Color(red: 0.973, green: 0.980, blue: 0.988)  // #F8FAFC
    static let textPrimary = Color(red: 0.059, green: 0.090, blue: 0.165) // #0F172A
    static let textMuted = Color(red: 0.392, green: 0.455, blue: 0.545)   // #64748B
}

struct RootView: View {
    @StateViewModel
    var authViewModel = KoinDependencies().authViewModel

    var body: some View {
        if let session = authViewModel.currentSession {
            MainDashboardView(
                session: session,
                onLogout: { authViewModel.logout() }
            )
        } else {
            AuthView(authViewModel: authViewModel)
        }
    }
}

struct AuthView: View {
    @ObservedViewModel var authViewModel: AuthViewModel

    @State private var isRegisterMode = false
    @State private var email = ""
    @State private var username = ""
    @State private var password = ""
    @State private var showServerSheet = false
    @State private var serverUrlInput = ""

    private var isLoading: Bool {
        authViewModel.uiState is AuthUiState.Loading
    }

    private var verifiedInfo: CheckEmailResponse? {
        authViewModel.verifiedEmailInfo
    }

    private var errorMessage: String? {
        (authViewModel.uiState as? AuthUiState.Error)?.message
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 24) {
                    VStack(spacing: 10) {
                        ZStack {
                            RoundedRectangle(cornerRadius: 20)
                                .fill(AlaTheme.primary)
                                .frame(width: 72, height: 72)
                            Image(systemName: "car.2.fill")
                                .font(.system(size: 32, weight: .semibold))
                                .foregroundColor(.white)
                        }
                        .padding(.top, 24)

                        Text("ALA Sales Mobile")
                            .font(.title2.bold())
                            .foregroundColor(AlaTheme.textPrimary)

                        Text(isRegisterMode ? "Salesperson Self-Registration" : "Sign in to your ALA Group CRM account")
                            .font(.subheadline)
                            .foregroundColor(AlaTheme.textMuted)
                            .multilineTextAlignment(.center)
                    }

                    VStack(spacing: 14) {
                        if !isRegisterMode {
                            VStack(alignment: .leading, spacing: 6) {
                                Text("Username")
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(AlaTheme.textMuted)
                                TextField("Enter username", text: $username)
                                    .textInputAutocapitalization(.never)
                                    .autocorrectionDisabled()
                                    .disabled(isLoading)
                                    .onChange(of: username) { _ in authViewModel.clearError() }
                                    .padding(12)
                                    .background(Color.white)
                                    .cornerRadius(10)
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.gray.opacity(0.25)))
                            }

                            VStack(alignment: .leading, spacing: 6) {
                                Text("Password")
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(AlaTheme.textMuted)
                                SecureField("Enter password", text: $password)
                                    .disabled(isLoading)
                                    .onChange(of: password) { _ in authViewModel.clearError() }
                                    .padding(12)
                                    .background(Color.white)
                                    .cornerRadius(10)
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.gray.opacity(0.25)))
                            }

                            Button {
                                authViewModel.login(username: username, pass: password)
                            } label: {
                                HStack {
                                    if isLoading {
                                        ProgressView()
                                            .tint(.white)
                                    }
                                    Text(isLoading ? "Signing In..." : "Sign In")
                                        .fontWeight(.semibold)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 14)
                                .background(AlaTheme.primary)
                                .foregroundColor(.white)
                                .cornerRadius(12)
                            }
                            .disabled(isLoading || username.trimmingCharacters(in: .whitespaces).isEmpty || password.isEmpty)
                            .padding(.top, 6)

                            Button("New Sales Personnel? Register here") {
                                isRegisterMode = true
                                authViewModel.resetRegistration()
                            }
                            .font(.subheadline.weight(.medium))
                            .foregroundColor(AlaTheme.primary)
                            .disabled(isLoading)
                            .padding(.top, 4)
                        } else {
                            if let info = verifiedInfo {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text("Verified: \(info.salespersonName ?? email.trimmingCharacters(in: .whitespaces))")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(AlaTheme.primary)
                                    if let branch = info.branchName, !branch.isEmpty {
                                        Text("Branch: \(branch)")
                                            .font(.caption)
                                            .foregroundColor(AlaTheme.textMuted)
                                    }
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(12)
                                .background(AlaTheme.primary.opacity(0.08))
                                .cornerRadius(10)

                                TextField("Choose Username", text: $username)
                                    .textInputAutocapitalization(.never)
                                    .autocorrectionDisabled()
                                    .disabled(isLoading)
                                    .onChange(of: username) { _ in authViewModel.clearError() }
                                    .padding(12)
                                    .background(Color.white)
                                    .cornerRadius(10)
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.gray.opacity(0.25)))

                                SecureField("Choose Password", text: $password)
                                    .disabled(isLoading)
                                    .onChange(of: password) { _ in authViewModel.clearError() }
                                    .padding(12)
                                    .background(Color.white)
                                    .cornerRadius(10)
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.gray.opacity(0.25)))

                                Button {
                                    authViewModel.completeRegistration(
                                        email: email,
                                        username: username,
                                        pass: password
                                    )
                                } label: {
                                    HStack {
                                        if isLoading { ProgressView().tint(.white) }
                                        Text(isLoading ? "Registering..." : "Complete Registration")
                                            .fontWeight(.semibold)
                                    }
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 14)
                                    .background(AlaTheme.primary)
                                    .foregroundColor(.white)
                                    .cornerRadius(12)
                                }
                                .disabled(isLoading || username.trimmingCharacters(in: .whitespaces).isEmpty || password.isEmpty)

                                Button("Use a different email") {
                                    authViewModel.resetRegistration()
                                }
                                .font(.caption.weight(.medium))
                                .foregroundColor(AlaTheme.textMuted)
                                .disabled(isLoading)
                            } else {
                                Text("Enter your official company email to verify your sales personnel record.")
                                    .font(.footnote)
                                    .foregroundColor(AlaTheme.textMuted)
                                    .frame(maxWidth: .infinity, alignment: .leading)

                                TextField("Company Email", text: $email)
                                    .keyboardType(.emailAddress)
                                    .textInputAutocapitalization(.never)
                                    .autocorrectionDisabled()
                                    .disabled(isLoading)
                                    .onChange(of: email) { _ in authViewModel.clearError() }
                                    .padding(12)
                                    .background(Color.white)
                                    .cornerRadius(10)
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.gray.opacity(0.25)))

                                Button {
                                    authViewModel.checkEmail(email: email)
                                } label: {
                                    HStack {
                                        if isLoading { ProgressView().tint(.white) }
                                        Text(isLoading ? "Verifying..." : "Verify Email")
                                            .fontWeight(.semibold)
                                    }
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 14)
                                    .background(AlaTheme.primary)
                                    .foregroundColor(.white)
                                    .cornerRadius(12)
                                }
                                .disabled(isLoading || email.trimmingCharacters(in: .whitespaces).isEmpty)
                            }

                            Button("Already registered? Sign In") {
                                isRegisterMode = false
                                authViewModel.resetRegistration()
                            }
                            .font(.subheadline.weight(.medium))
                            .foregroundColor(AlaTheme.primary)
                            .disabled(isLoading)
                            .padding(.top, 4)
                        }

                        if let err = errorMessage {
                            Text(err)
                                .font(.footnote)
                                .foregroundColor(.red)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(10)
                                .background(Color.red.opacity(0.08))
                                .cornerRadius(8)
                        }
                    }
                    .padding(20)
                    .background(Color.white)
                    .cornerRadius(16)
                    .shadow(color: .black.opacity(0.05), radius: 8, y: 3)

                    Button {
                        serverUrlInput = authViewModel.getServerUrl()
                        showServerSheet = true
                    } label: {
                        Label("Server: \(authViewModel.getServerUrl())", systemImage: "server.rack")
                            .font(.caption)
                            .foregroundColor(AlaTheme.textMuted)
                    }
                }
                .padding(20)
            }
            .background(AlaTheme.background.ignoresSafeArea())
            .navigationBarTitleDisplayMode(.inline)
            .sheet(isPresented: $showServerSheet) {
                NavigationStack {
                    Form {
                        Section(header: Text("Backend API URL"), footer: Text("Default: https://alagroup-hub.appspot.com")) {
                            TextField("https://alagroup-hub.appspot.com", text: $serverUrlInput)
                                .keyboardType(.URL)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                        }
                    }
                    .navigationTitle("Server Settings")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Cancel") { showServerSheet = false }
                        }
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Save") {
                                authViewModel.setServerUrl(url: serverUrlInput)
                                showServerSheet = false
                            }
                        }
                    }
                }
                .presentationDetents([.medium])
            }
        }
    }
}
