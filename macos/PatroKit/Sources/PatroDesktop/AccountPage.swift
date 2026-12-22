import PatroCalendar
import PatroSync
import PatroUI
import SwiftUI

/// Signing up, signing in, and the account itself.
struct AccountPage: View {
    enum Screen { case signUp, signIn, forgot, account, delete }

    let account: Account
    let preferences: Preferences
    let close: () -> Void
    @State private var screen: Screen
    @State private var email = ""
    @State private var password = ""
    @State private var problem: String?
    /// Good news, such as a message on its way.
    @State private var news: String?
    @State private var isBusy = false
    @State private var willLose = false
    /// Google's page is open in the browser.
    @State private var google: GoogleSignIn?
    @FocusState private var focus: Field?
    @Environment(\.colorScheme) private var scheme
    @Environment(\.typeface) private var typeface

    private enum Field { case email, password }

    init(account: Account, preferences: Preferences, screen: Screen? = nil, close: @escaping () -> Void = {}) {
        self.account = account
        self.preferences = preferences
        self.close = close
        _screen = State(
            initialValue: screen ?? (account.isSignedIn ? .account : account.mustSignInAgain ? .signIn : .signUp))
    }

    private var palette: PagePalette { .of(scheme, preferences.themes.current) }
    private var language: Language { preferences.language }

    var body: some View {
        VStack(spacing: 0) {
            ThemeSample(
                theme: preferences.themes.current, crop: CGRect(x: 0, y: 190, width: 390, height: 176), minute: 470
            )
            .frame(height: 176)
            .overlay {
                LinearGradient(
                    colors: [palette.background.opacity(0), palette.background],
                    startPoint: UnitPoint(x: 0.5, y: 0.75), endPoint: .bottom)
            }
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    text(title, 27, .bold).accessibilityAddTraits(.isHeader)
                    text(detail, 16).foregroundStyle(palette.mute).padding(.top, 4)
                    Group { if google != nil { waiting } else if screen == .account { signedIn } else { form } }
                        .padding(.top, 18)
                }
                .padding(EdgeInsets(top: 8, leading: 26, bottom: 24, trailing: 26))
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .frame(width: 390)
        .foregroundStyle(palette.ink)
        .background(palette.background)
        .disabled(isBusy)
        .onDisappear { google?.cancel() }
        .onChange(of: account.isSignedIn) { _, isSignedIn in
            // Signed out by itself, such as when the account was deleted on another device.
            if !isSignedIn, screen == .account || screen == .delete { go(.signIn) }
        }
    }

    private func text(_ text: String, _ size: Double, _ weight: Typeface.Weight = .regular) -> some View {
        Text(text).font(typeface.font(size, weight)).fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var title: String {
        switch screen {
        case .signUp: language("पात्रो सबैतिर लैजानुहोस्", "Take Patro everywhere")
        case .signIn: language("फेरि स्वागत छ", "Welcome back")
        case .forgot: language("पासवर्ड बिर्सनुभयो?", "Forgot your password?")
        case .account: language("सबै उपकरण जोडिएका छन्", "Your devices are in sync")
        case .delete: language("खाता मेटाउने?", "Delete your account?")
        }
    }

    private var detail: String {
        switch screen {
        case .signUp:
            language(
                "थिम, ठाउँ र सेटिङ तपाईंका सबै फोन र Mac मा पुग्छ। तपाईंको ठ्याक्कै स्थान कहिल्यै राखिँदैन।",
                "Your themes, places and settings follow you to every phone and Mac. Your exact location is never saved."
            )
        case .signIn:
            account.mustSignInAgain
                ? language("मिलाइराख्न फेरि साइन इन गर्नुहोस्।", "Sign in again to keep your devices in sync.")
                : language("Google वा इमेलबाट साइन इन गर्नुहोस्।", "Use Google, or your email and password.")
        case .forgot:
            language("नयाँ पासवर्ड राख्ने लिङ्क इमेलमा पठाउँछौँ।", "We will email you a link to set a new one.")
        case .account: account.email ?? ""
        case .delete:
            language(
                "खाता र त्यसमा राखिएका थिम र सेटिङ सधैँका लागि मेटिन्छन्। यो Mac मा भएका यहीँ रहन्छन्।",
                "The account goes for good, with the themes and settings saved in it. What is on this Mac stays here.")
        }
    }

    // MARK: The form

    private var form: some View {
        VStack(spacing: 10) {
            if screen == .signUp || screen == .signIn {
                googleButton(language("Google बाट जारी राख्नुहोस्", "Continue with Google"))
                HStack(spacing: 12) {
                    palette.line.frame(height: 1)
                    Text(language("वा इमेलबाट", "or with email")).type(14.5).padding(.top, 2).fixedSize()
                    palette.line.frame(height: 1)
                }
                .foregroundStyle(palette.mute)
                .frame(height: 24)
            }
            if screen != .delete {
                field(language("इमेल", "Email")) { TextField("", text: $email, prompt: $0) }
                    .textContentType(.username)
                    .focused($focus, equals: .email)
            }
            if screen != .forgot, !confirmsWithGoogle {
                field(
                    screen == .signUp
                        ? language("पासवर्ड, कम्तीमा ८ अक्षर", "Password, at least 8 characters")
                        : language("पासवर्ड", "Password")
                ) { SecureField("", text: $password, prompt: $0) }
                .textContentType(screen == .signUp ? .newPassword : .password)
                .focused($focus, equals: .password)
            }
            message
            if confirmsWithGoogle {
                googleButton(language("Google बाट पुष्टि गरेर मेटाउनुहोस्", "Confirm with Google and delete"))
            } else {
                button(action, palette.accent, .white, isMain: true) { submit() }
                    .disabled(!isFilled)
                    .opacity(isFilled ? 1 : 0.55)
            }
            switch screen {
            case .signUp:
                link(language("खाता छ? साइन इन गर्नुहोस्", "Have an account? Sign in")) { go(.signIn) }
            case .signIn:
                link(language("पासवर्ड बिर्सनुभयो?", "Forgot your password?")) { go(.forgot) }
                link(language("नयाँ खाता खोल्नुहोस्", "Make a new account")) { go(.signUp) }
            case .forgot: link(language("पछाडि", "Back")) { go(.signIn) }
            case .delete: link(language("नमेटाउने", "Keep my account")) { go(.account) }
            case .account: EmptyView()
            }
        }
        .onSubmit { if isFilled { submit() } }
        .onAppear { focus = screen == .delete || !email.isEmpty ? .password : .email }
    }

    private var confirmsWithGoogle: Bool { screen == .delete && account.usesGoogle }

    private var waiting: some View {
        VStack(spacing: 10) {
            text(language("ब्राउजरमा खुलेको Google को पानामा पूरा गर्नुहोस्।", "Finish on Google's page in your browser."), 16)
            link(language("रद्द गर्नुहोस्", "Cancel")) { google?.cancel() }
        }
    }

    private func googleButton(_ title: String) -> some View {
        Button(action: useGoogle) {
            HStack(spacing: 10) {
                GoogleMark()
                Text(title).type(17, .semibold).minimumScaleFactor(0.8).padding(.top, 4)
            }
            .padding(.horizontal, 10)
            .frame(maxWidth: .infinity)
            .frame(height: 52)
            .foregroundStyle(Color(hex: 0x1F1F1F))
            .background(.white, in: .rect(cornerRadius: 17))
            .overlay { RoundedRectangle(cornerRadius: 17).strokeBorder(Color(hex: 0x747775), lineWidth: 1) }
        }
        .buttonStyle(PagePressStyle())
    }

    private func useGoogle() {
        guard google == nil, !isBusy else { return }
        let signIn = GoogleSignIn()
        (google, problem, news) = (signIn, nil, nil)
        let isDeleting = screen == .delete
        Task {
            var token: GoogleToken?
            do throws(CloudError) {
                token = try await signIn.token(language: language, email: isDeleting ? account.email : nil)
            } catch { problem = explain(error) }
            google = nil
            guard let token else { return }
            NSApp.activate()
            work { () async throws(CloudError) in
                if isDeleting {
                    try await account.delete(google: token)
                    return close()
                }
                do throws(CloudError) {
                    try await account.signIn(google: token)
                } catch .needsPassword(let address) {
                    go(.signIn)
                    email = address
                    throw .needsPassword(email: address)
                }
                go(.account)
            }
        }
    }

    private func field(_ title: String, _ input: (Text) -> some View) -> some View {
        input(Text(title).foregroundStyle(palette.mute))
            .textFieldStyle(.plain)
            .font(typeface.font(17, .medium))
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .frame(height: 50)
            .background(palette.bar, in: .rect(cornerRadius: 15))
            .accessibilityLabel(title)
    }

    @ViewBuilder private var message: some View {
        if let problem {
            text(problem, 15).foregroundStyle(palette.red).padding(.horizontal, 4)
        } else if let news {
            text(news, 15).foregroundStyle(palette.mute).padding(.horizontal, 4)
        }
    }

    private var action: String {
        switch screen {
        case .signUp: language("निःशुल्क खाता खोल्नुहोस्", "Sign up free")
        case .signIn: language("साइन इन", "Sign in")
        case .forgot: language("लिङ्क पठाउनुहोस्", "Send the link")
        case .account: ""
        case .delete: language("खाता मेटाउनुहोस्", "Delete the account")
        }
    }

    private var isFilled: Bool {
        let hasEmail = email.contains("@")
        return switch screen {
        case .signUp: hasEmail && password.count >= 8
        case .signIn: hasEmail && !password.isEmpty
        case .forgot: hasEmail
        case .account: true
        case .delete: !password.isEmpty
        }
    }

    private func button(
        _ title: String, _ fill: Color, _ ink: Color, isMain: Bool = false, _ action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            ZStack {
                Text(title).type(17.5, .bold).minimumScaleFactor(0.8).padding(.top, 4).opacity(isMain && isBusy ? 0 : 1)
                if isMain, isBusy { ProgressView().controlSize(.small).tint(ink) }
            }
            .padding(.horizontal, 10)
            .frame(maxWidth: .infinity)
            .frame(height: 52)
            .foregroundStyle(ink)
            .background(fill, in: .rect(cornerRadius: 17))
        }
        .buttonStyle(PagePressStyle())
    }

    private func link(_ title: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).type(15.5, .semibold).padding(.top, 3).frame(maxWidth: .infinity).frame(height: 32)
                .foregroundStyle(palette.link)
        }
        .buttonStyle(PressStyle())
    }

    private func go(_ next: Screen) {
        (problem, news, password, willLose) = (nil, nil, "", false)
        screen = next
    }

    private func submit() {
        let address = email.trimmingCharacters(in: .whitespacesAndNewlines)
        work { () async throws(CloudError) in
            switch screen {
            case .signUp:
                try await account.signUp(email: address, password: password)
                go(.account)
                news = language(
                    "पुष्टि गर्ने इमेल पठायौँ। त्यसको लिङ्क थिच्नुहोस्।",
                    "We sent you an email. Click the link in it to confirm your address.")
            case .signIn:
                try await account.signIn(email: address, password: password)
                go(.account)
            case .forgot:
                try await account.sendReset(email: address)
                news = language(
                    "यो इमेलको खाता छ भने लिङ्क आउँदैछ।", "If there is an account for this email, the link is on its way.")
            case .delete:
                try await account.delete(password: password)
                close()
            case .account: break
            }
        }
    }

    private func work(_ work: @escaping () async throws(CloudError) -> Void) {
        guard !isBusy else { return }
        (isBusy, problem, news) = (true, nil, nil)
        Task {
            do throws(CloudError) {
                try await work()
            } catch {
                problem = explain(error)
                AccessibilityNotification.Announcement(explain(error)).post()
            }
            isBusy = false
        }
    }

    private func explain(_ error: CloudError) -> String {
        switch error {
        case .wrongPassword: language("इमेल वा पासवर्ड मिलेन।", "The email or password is not right.")
        case .emailTaken:
            language(
                "यो इमेलको खाता पहिल्यै छ। साइन इन गर्नुहोस्, वा Google चलाउनुहोस्।",
                "This email already has an account. Sign in instead, or continue with Google.")
        case .needsPassword:
            language(
                "यो इमेलको खाता पहिल्यै छ। Google जोड्न एक पटक त्यसको पासवर्ड लेख्नुहोस्।",
                "This email already has an account. Enter its password once to connect Google.")
        case .otherAccount:
            language("यो अर्कै Google खाता हो।", "That is a different Google account.")
        case .badEmail: language("इमेल ठेगाना मिलेन।", "That email address is not right.")
        case .weakPassword: language("अझ बलियो पासवर्ड राख्नुहोस्।", "Choose a stronger password.")
        case .tooManyTries:
            language("धेरै पटक प्रयास भयो। केही बेरपछि गर्नुहोस्।", "Too many tries. Wait a little and try again.")
        case .unavailable:
            language("इन्टरनेट जाँचेर फेरि प्रयास गर्नुहोस्।", "Check your internet connection and try again.")
        default: language("केही मिलेन। फेरि प्रयास गर्नुहोस्।", "Something went wrong. Try again.")
        }
    }

    // MARK: Signed in

    private var signedIn: some View {
        VStack(spacing: 10) {
            if account.isWaiting {
                text(
                    language(
                        "अहिले जोडिन सकेन। इन्टरनेट आएपछि आफैँ मिल्छ।",
                        "Not connected just now. Your changes will be sent when you are online."), 15
                )
                .foregroundStyle(palette.mute)
            }
            message
            if willLose {
                text(
                    language(
                        "केही परिवर्तन अझै पठाइएको छैन। अहिले साइन आउट गरे ती हराउँछन्।",
                        "Some changes have not been sent yet. If you sign out now, they are lost."), 15
                )
                .foregroundStyle(palette.red)
            } else {
                text(
                    language(
                        "साइन आउट गर्दा आफूले बनाएका थिम खातामै रहन्छन्, यो Mac बाट हट्छन्।",
                        "If you sign out, themes you made stay in your account and leave this Mac."), 15
                )
                .foregroundStyle(palette.mute)
            }
            button(
                willLose ? language("तैपनि साइन आउट", "Sign out anyway") : language("साइन आउट", "Sign out"), palette.bar,
                palette.ink, isMain: true
            ) {
                work { () async throws(CloudError) in
                    if !willLose, await !account.sendBeforeSigningOut() {
                        willLose = true
                        return
                    }
                    account.signOut()
                    close()
                }
            }
            Button {
                go(.delete)
            } label: {
                Text(language("खाता मेटाउने…", "Delete account…")).type(15.5, .semibold).padding(.top, 3)
                    .frame(maxWidth: .infinity).frame(height: 32)
                    .foregroundStyle(palette.red)
            }
            .buttonStyle(PressStyle())
        }
    }
}
