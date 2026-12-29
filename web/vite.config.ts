import { VitePWA } from "vite-plugin-pwa";
import { defineConfig } from "vitest/config";

export default defineConfig({
  // Works from any folder of any site: GitHub Pages serves it from /patro/, and the release has it as a zip.
  base: "./",
  build: { target: "baseline-widely-available", assetsInlineLimit: 0 },
  plugins: [
    VitePWA({
      registerType: "autoUpdate",
      manifest: {
        name: "Patro",
        short_name: "Patro",
        description: "A Nepali calendar with both dates, the tithi and the sun right now.",
        lang: "ne",
        display: "standalone",
        background_color: "#0d1636",
        theme_color: "#0d1636",
        icons: [
          { src: "icon.svg", sizes: "any", type: "image/svg+xml" },
          { src: "icon-192.png", sizes: "192x192", type: "image/png" },
          { src: "icon-512.png", sizes: "512x512", type: "image/png" },
          { src: "icon-maskable-512.png", sizes: "512x512", type: "image/png", purpose: "maskable" },
        ],
      },
      workbox: {
        // The whole app and its first font are saved on the first visit, the other fonts when they are first shown.
        globPatterns: ["**/*.{js,css,html,svg,png}", "**/anek-*.woff2"],
        // Only people with an account need Firebase, which is larger than the app.
        globIgnores: ["**/firebase-*.js"],
        runtimeCaching: [
          {
            urlPattern: ({ request }) => request.destination === "font",
            handler: "CacheFirst",
            options: { cacheName: "fonts", expiration: { maxEntries: 32 } },
          },
          {
            urlPattern: /\/firebase-[^/]+\.js$/,
            handler: "CacheFirst",
            options: { cacheName: "account", expiration: { maxEntries: 2 } },
          },
        ],
      },
    }),
  ],
  test: { include: ["src/**/*.test.ts"] },
});
