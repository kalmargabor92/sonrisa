import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Same-origin proxy (ADR-005: no CORS). The delivery log lives in notification-service, everything else in alerting-service.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api/admin/deliveries': 'http://localhost:8081',
      '/api': 'http://localhost:8080',
      '/unsubscribe': 'http://localhost:8080',
    },
  },
})
