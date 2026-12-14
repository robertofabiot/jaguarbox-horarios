import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// `vite build --mode demo` arma la demo sin backend (ver src/demo): con rutas relativas,
// para publicarla en cualquier carpeta, como la de GitHub Pages.
export default defineConfig(({ mode }) => ({
  base: mode === 'demo' ? './' : '/',
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true, // Falla si el puerto está ocupado en lugar de usar otro
  }
}))
