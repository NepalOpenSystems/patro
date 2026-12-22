# Rules to remember

- One repository holds every native app: Android, iOS, macOS menu bar, and possibly Windows and Linux.
- Every app is native to its platform. No cross-platform UI frameworks.
- This is open source and public. Never commit secrets, private details or personal email addresses.
- Use the latest stable tech, APIs and SDKs. Look versions up, never trust memory.
- Performance matters a lot. Keep startup fast, frames smooth and work off the main thread.
- Animations run on the GPU, driven by live state, with the platform's best renderer. On Android that is Compose graphics plus AGSL shaders.
- Use the latest stable lint, formatter and unit test tools. Nothing merges unless they all pass.
- Never push to `main`. Open a pull request, and merge it once every check passes.
- moon runs every check, for what changed: `moon run :format :lint :test :build`. Each app keeps its own build tool, and standard tools beat custom scripts.
- Manage packages properly: one version catalog, stable releases only, pinned and checksummed tools, automatic update pull requests.
- Use Sonnet subagents wherever they fit, to save tokens.
- Everything works offline. The calendar, tithi, sun and moon are calculated on the device.
- Calendar maths must match `core/test-vectors` on every platform.
- Nepali and English are equal. Every string ships in both.
