import type { Config } from 'tailwindcss';

export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        cream: { 50: '#FBF7EE', 100: '#F5EEDD', 200: '#EADFC8', 300: '#DCCDAE' },
        ink: { 900: '#12141C', 800: '#1B1F2B', 600: '#3A4152', 400: '#6B7385' },
        status: { complete: '#2F6B4F', partial: '#A8741A', failed: '#A23B3B', pending: '#6B7385' },
      },
      fontFamily: {
        sans: ['Inter', 'sans-serif'],
        display: ['Fraunces', 'serif'],
      },
      boxShadow: {
        glass: '0 18px 50px rgba(18, 20, 28, 0.08)',
      },
    },
  },
  plugins: [],
} satisfies Config;
