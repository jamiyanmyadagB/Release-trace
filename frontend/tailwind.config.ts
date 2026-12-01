import type { Config } from 'tailwindcss';

export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        beige: { 50: '#FBF6EA', 100: '#F2E8D5', 200: '#EBDDC4', 300: '#F6EEDD', 400: '#E8D9BE' },
        navy: { 900: '#14213D', 800: '#1F2F57', 600: '#2A3D66', 400: '#4A5878', 200: '#8A93A8' },
        orchid: { DEFAULT: '#7B3FC4', light: '#B05BD0' },
        rose: { DEFAULT: '#E88DB5' },
        status: { complete: '#2F6B4F', partial: '#A8741A', failed: '#A23B3B', pending: '#4A5878', collecting: '#7B3FC4' },
      },
      fontFamily: {
        sans: ['Inter', 'sans-serif'],
        display: ['Fraunces', 'serif'],
      },
      boxShadow: {
        glass: '0 8px 30px rgba(20, 33, 61, 0.10)',
      },
      borderRadius: {
        glass: '20px',
      },
    },
  },
  plugins: [],
} satisfies Config;