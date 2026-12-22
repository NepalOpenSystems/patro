import { signal } from "@preact/signals";
import type { TargetedInputEvent, TargetedSubmitEvent } from "preact";
import { useEffect, useState } from "preact/hooks";
import { SkyPicture } from "../sky/SkyPicture.tsx";
import { closeOverlay, home, text, theme } from "../state.ts";
import { say } from "../ui/Toast.tsx";
import { ThreeScreens } from "./AccountCard.tsx";
import { type Account, account, loadSync } from "./account.ts";
import { explain } from "./errors.ts";

const SHORTEST_PASSWORD = 8;

/** Whether the sheet opens to sign in or to sign up. It stays as the person left it. */
const hasAccount = signal(false);

/** Runs one thing at a time and keeps what went wrong. */
function useTask() {
  const [isBusy, setBusy] = useState(false);
  const [problem, setProblem] = useState("");
  async function run(task: () => Promise<void>) {
    if (isBusy) return;
    setBusy(true);
    setProblem("");
    try {
      await task();
    } catch (error) {
      setProblem(explain(error));
    } finally {
      setBusy(false);
    }
  }
  return { isBusy, problem, setProblem, run };
}

function Problem({ children }: { children: string }) {
  return (
    <p class="account-problem" role="alert">
      {children}
    </p>
  );
}

const GOOGLE = [
  [
    "#4285f4",
    "M22.5 12.3c0-.8-.1-1.5-.2-2.2H12v4.2h5.900a5 5 0 0 1-2.2 3.300v2.800h3.600c2.100-1.900 3.2-4.700 3.2-8.100z",
  ],
  [
    "#34a853",
    "M12 23c3 0 5.5-1 7.300-2.600l-3.600-2.800c-1 .7-2.2 1.100-3.700 1.100-2.900 0-5.300-1.900-6.2-4.5H2.2V17A11 11 0 0 0 12 23z",
  ],
  ["#fbbc05", "M5.800 14.2a6.600 6.600 0 0 1 0-4.2V7.100H2.2a11 11 0 0 0 0 9.900z"],
  [
    "#ea4335",
    "M12 5.400c1.600 0 3.100.6 4.2 1.600l3.2-3.100A11 11 0 0 0 2.2 7.100L5.800 10C6.700 7.300 9.100 5.400 12 5.400z",
  ],
] as const;

function GoogleButton({ isBusy, onClick, children }: { isBusy: boolean; onClick: () => void; children: string }) {
  return (
    <button type="button" class="google-button press" aria-disabled={isBusy} onClick={onClick}>
      <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">
        {GOOGLE.map(([color, path]) => (
          <path key={color} fill={color} d={path} />
        ))}
      </svg>
      {children}
    </button>
  );
}

function PasswordField({ isNew }: { isNew: boolean }) {
  const [isShown, setShown] = useState(false);
  const [value, setValue] = useState("");
  const field = {
    name: "password",
    autocomplete: isNew ? "new-password" : "current-password",
    minLength: isNew ? SHORTEST_PASSWORD : undefined,
    required: true,
    value,
    onInput: (event: TargetedInputEvent<HTMLInputElement>) => setValue(event.currentTarget.value),
  } as const;
  return (
    <label class="account-field">
      <span>{text("पासवर्ड", "Password")}</span>
      {isShown ? <input type="text" {...field} /> : <input type="password" {...field} />}
      <button type="button" aria-pressed={isShown} onClick={() => setShown(!isShown)}>
        {isShown ? text("लुकाउने", "Hide") : text("देखाउने", "Show")}
      </button>
      {isNew && <small>{text("कम्तीमा ८ अक्षर", "At least 8 characters")}</small>}
    </label>
  );
}

function SignInForm() {
  const isNew = !hasAccount.value;
  const { isBusy, problem, setProblem, run } = useTask();
  const [email, setEmail] = useState("");
  // Firebase is ready before the button is pressed: some browsers only open Google's window right after the press.
  useEffect(() => {
    loadSync().catch(() => {});
  }, []);

  const google = () =>
    run(async () => {
      const { signInWithGoogle } = await loadSync();
      const known = await signInWithGoogle();
      if (known === null) {
        closeOverlay("account");
        say(text("साइन इन भयो", "You are signed in"));
        return;
      }
      hasAccount.value = true;
      setEmail(known);
      setProblem(
        text(
          "यो इमेलको खाता पासवर्डले खोलिएको छ। एक पटक पासवर्ड हाल्नुहोस्, अर्को पटकदेखि Google ले पनि खुल्छ।",
          "This email has an account with a password. Enter it once, and Google works from then on.",
        ),
      );
    });

  function submit(event: TargetedSubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const password = String(new FormData(event.currentTarget).get("password"));
    run(async () => {
      const { signUp, signInWithPassword } = await loadSync();
      await (isNew ? signUp : signInWithPassword)(email.trim(), password);
      closeOverlay("account");
      say(isNew ? text("खाता खुल्यो", "You are signed up") : text("साइन इन भयो", "You are signed in"));
    });
  }

  const forgot = () =>
    run(async () => {
      const { sendNewPassword } = await loadSync();
      await sendNewPassword(email.trim());
      say(text("खाता छ भने इमेल पुग्छ। त्यहाँबाट नयाँ पासवर्ड राख्नुहोस्।", "If there is an account, an email is on its way."));
    });

  return (
    <form class="account-form" onSubmit={submit}>
      <GoogleButton isBusy={isBusy} onClick={google}>
        {text("Google बाट अघि बढ्नुहोस्", "Continue with Google")}
      </GoogleButton>
      <p class="account-or">{text("वा इमेलबाट", "or with your email")}</p>
      <label class="account-field">
        <span>{text("इमेल", "Email")}</span>
        <input
          type="email"
          name="email"
          autocomplete="username"
          autocapitalize="none"
          required
          value={email}
          onInput={(event) => setEmail(event.currentTarget.value)}
        />
      </label>
      <PasswordField key={String(isNew)} isNew={isNew} />
      {problem && <Problem>{problem}</Problem>}
      <button type="submit" class="main-button wide-button press" aria-disabled={isBusy} data-busy={isBusy}>
        {isNew ? text("खाता खोल्नुहोस्", "Sign up") : text("साइन इन गर्नुहोस्", "Sign in")}
      </button>
      <div class="account-others">
        <button
          type="button"
          onClick={() => {
            hasAccount.value = isNew;
            setProblem("");
          }}
        >
          {isNew
            ? text("पहिल्यै खाता छ? साइन इन गर्नुहोस्", "Have an account? Sign in")
            : text("नयाँ हो? खाता खोल्नुहोस्", "New here? Sign up")}
        </button>
        {!isNew && (
          <button type="button" onClick={forgot}>
            {text("पासवर्ड बिर्सनुभयो?", "Forgot password?")}
          </button>
        )}
      </div>
    </form>
  );
}

function SignedOut() {
  return (
    <>
      <div class="account-picture">
        <SkyPicture theme={theme.value} place={home.value} minute={470} crop={[0, 184, 390, 150]} />
        <ThreeScreens />
      </div>
      <p class="account-about">
        {text(
          "थिम, ठाउँ र सेटिङ हरेक फोन, Mac र ब्राउजरमा आफैँ पुग्छ।",
          "Your theme, places and settings follow you to every phone, Mac and browser.",
        )}
      </p>
      <SignInForm />
      <p class="account-note">
        {text(
          "खाता नबनाए पनि सबै चल्छ। तपाईंको ठ्याक्कै स्थान हामी राख्दैनौँ।",
          "Everything works without an account. We never store your exact location.",
        )}
      </p>
    </>
  );
}

function DeleteForm({ isUnfinished, hasPassword, onCancel }: DeleteFormProps) {
  const { isBusy, problem, run } = useTask();
  function submit(event: TargetedSubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const password = hasPassword ? String(new FormData(event.currentTarget).get("password")) : null;
    run(async () => {
      const { deleteAccount } = await loadSync();
      await deleteAccount(password);
      closeOverlay("account");
      say(text("खाता मेटियो", "Your account is deleted"));
    });
  }
  return (
    <form class="account-form rise" onSubmit={submit}>
      <p class="account-warning">
        {isUnfinished
          ? text("खाता मेटाउने काम बीचमै रोकियो। अब पूरा गर्नुहोस्।", "Deleting your account was cut short. Finish it here.")
          : text(
              "खाता, यसमा राखिएका सेटिङ र थिम सधैँका लागि मेटिन्छन्। यो उपकरणमा भएका यहीँ रहन्छन्।",
              "Your account and the settings and themes in it are deleted for good. What is on this device stays here.",
            )}
      </p>
      {hasPassword ? (
        <PasswordField isNew={false} />
      ) : (
        <p class="account-note">{text("Google ले फेरि सोध्छ, तपाईं नै हो कि भनेर।", "Google asks again that it is you.")}</p>
      )}
      {problem && <Problem>{problem}</Problem>}
      <button type="submit" class="account-delete press" aria-disabled={isBusy} data-busy={isBusy}>
        {text("सधैँका लागि मेटाउनुहोस्", "Delete for good")}
      </button>
      {!isUnfinished && (
        <button type="button" class="quiet-button" onClick={onCancel}>
          {text("नमेटाउने", "Keep my account")}
        </button>
      )}
    </form>
  );
}

interface DeleteFormProps {
  isUnfinished: boolean;
  hasPassword: boolean;
  onCancel: () => void;
}

function SignedIn({ of: { email, hasPassword, leaving = false } }: { of: Account }) {
  const { isBusy, problem, run } = useTask();
  const [isDeleting, setDeleting] = useState(leaving);
  const [wouldLose, setWouldLose] = useState(false);

  const leave = () =>
    run(async () => {
      const { leaveAccount } = await loadSync();
      if (!(await leaveAccount(wouldLose))) {
        setWouldLose(true);
        return;
      }
      closeOverlay("account");
      say(text("साइन आउट भयो", "You are signed out"));
    });

  return (
    <>
      <div class="account-picture">
        <SkyPicture theme={theme.value} place={home.value} minute={470} crop={[0, 184, 390, 150]} />
        <ThreeScreens />
      </div>
      <h3 class="account-title">{text("तपाईंको रोजाइ सुरक्षित छ", "Your choices are saved")}</h3>
      <p class="account-about">
        {text("अर्को फोन वा Mac मा यही खाताले खोल्नुहोस्।", "Sign in with the same account on any other device.")}
      </p>
      <p class="account-email">{email}</p>
      {isDeleting ? (
        <DeleteForm isUnfinished={leaving} hasPassword={hasPassword} onCancel={() => setDeleting(false)} />
      ) : (
        <div class="account-form">
          {wouldLose && (
            <Problem>
              {text(
                "केही परिवर्तन अझै पठाइएको छैन। अहिले साइन आउट गरे हराउँछ।",
                "Some changes have not been sent yet. Signing out now loses them.",
              )}
            </Problem>
          )}
          {problem && <Problem>{problem}</Problem>}
          <button type="button" class="account-leave press" aria-disabled={isBusy} data-busy={isBusy} onClick={leave}>
            {wouldLose ? text("तैपनि साइन आउट", "Sign out anyway") : text("साइन आउट", "Sign out")}
          </button>
          <button type="button" class="quiet-button theme-delete" onClick={() => setDeleting(true)}>
            {text("खाता मेटाउनुहोस्", "Delete account")}
          </button>
          <p class="account-note">
            {text(
              "साइन आउट गर्दा यो उपकरणबाट खाताका थिम हट्छन्, अरू सेटिङ रहन्छन्।",
              "Signing out takes your own themes off this device. Your other settings stay.",
            )}
          </p>
        </div>
      )}
    </>
  );
}

export function AccountPanel() {
  const { value } = account;
  return value ? <SignedIn of={value} /> : <SignedOut />;
}
