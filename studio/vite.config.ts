import { defineConfig } from "vite";

export default defineConfig({
  server: {
    port: 5173,
    fs: {
      // Allow importing the shared docs (../docs/studio.md?raw) in dev.
      allow: [".."],
    },
    proxy: {
      "/api": {
        target: "http://localhost:8000",
        changeOrigin: true,
      },
    },
  },
  build: {
    outDir: "dist",
    emptyOutDir: true,
  },
});
