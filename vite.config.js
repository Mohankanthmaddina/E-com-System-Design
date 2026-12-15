import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

// Replace this with your actual e-commerce backend URL (no trailing slash)
const BACKEND_URL = 'https://buildersmartenterprices.in'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    proxy: {
      '^/api/(auth|chat|location|profile)(/|\\?|$)': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
      },
      '/api': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        rewrite: (path) => path.replace(/^\/api/, ''),
      },
      '/admin': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/login': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/register': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/registration-verification': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/forgot-password': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/reset-password': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/resend-otp-submit': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
      },
      // Data-only endpoints that conflict with frontend routes
      '/cart': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/products': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/categories': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/orders': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/user': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
      },
      '/addresses': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
      },
      '/payment': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
        bypass: (req) => {
          if (req.headers.accept?.includes('text/html')) {
            return '/index.html';
          }
        }
      },
      '/buynow': {
        target: BACKEND_URL,
        changeOrigin: true,
        secure: true,
      }
    }
  }
})