import { text } from "../state.ts";

/** What went wrong, in words that help. */
export function explain(error: unknown): string {
  const code = typeof error === "object" && error !== null && "code" in error ? String(error.code) : "";
  switch (code) {
    // A wrong password and an unknown address sound the same, so that nobody can find out who has an account.
    case "auth/invalid-credential":
    case "auth/wrong-password":
    case "auth/user-not-found":
      return text("इमेल वा पासवर्ड मिलेन।", "The email or password is not right.");
    case "auth/email-already-in-use":
      return text(
        "यो इमेलको खाता पहिल्यै छ। साइन इन गर्नुहोस्, वा Google बाट खोलेको भए Google थिच्नुहोस्।",
        "This email already has an account. Sign in, or use Google if you signed up with it.",
      );
    // The person closed Google's window: nothing went wrong.
    case "auth/popup-closed-by-user":
    case "auth/cancelled-popup-request":
    case "auth/user-cancelled":
      return "";
    case "auth/popup-blocked":
      return text(
        "ब्राउजरले Google को झ्याल रोक्यो। अनुमति दिएर फेरि थिच्नुहोस्।",
        "The browser blocked Google’s window. Allow it and try again.",
      );
    case "auth/unauthorized-domain":
      return text(
        `Google ले यो ठेगाना (${location.host}) मा काम गर्दैन। इमेलबाट खोल्नुहोस्।`,
        `Google sign-in is not switched on for this address (${location.host}). Use your email instead.`,
      );
    case "auth/user-mismatch":
      return text("यो अर्कै Google खाता हो।", "That is a different Google account.");
    case "auth/invalid-email":
    case "auth/missing-email":
      return text("इमेल ठेगाना फेरि हेर्नुहोस्।", "Check the email address.");
    case "auth/weak-password":
    case "auth/password-does-not-meet-requirements":
      return text("अझ बलियो पासवर्ड राख्नुहोस्।", "Choose a stronger password.");
    case "auth/too-many-requests":
      return text("धेरै पटक भयो। केही बेरपछि फेरि गर्नुहोस्।", "Too many tries. Wait a little and try again.");
    case "auth/network-request-failed":
    case "unavailable":
      return text("इन्टरनेट भेटिएन। जोडिएपछि फेरि गर्नुहोस्।", "There is no internet. Try again when you are connected.");
    default:
      return navigator.onLine
        ? text("यो काम भएन। केही बेरपछि फेरि गर्नुहोस्।", "That did not work. Try again in a little while.")
        : text("इन्टरनेट भेटिएन। जोडिएपछि फेरि गर्नुहोस्।", "There is no internet. Try again when you are connected.");
  }
}
