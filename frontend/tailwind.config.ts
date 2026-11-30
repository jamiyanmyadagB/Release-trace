import type { Config } from 'tailwindcss';

// Colours mirror src/styles/tokens.css exactly. Use the CSS variables for
// anything theme-dependent; these Tailwind names are the class-friendly view of
// the same palette so no component invents a colour.
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        beige: {
          base: 'var(--beige-base)',
          from: 'var(--beige-grad-from)',
          to: 'var(--beige-grad-to)',
          soft: 'var(--beige-soft)',
        },
        navy: {
          DEFAULT: 'var(--navy)',
          2: 'var(--navy-2)',
          muted: 'var(--navy-muted)',
        },
        orchid: { DEFAULT: 'var(--orchid)', light: 'var(--orchid-light)' },
        rose: 'var(--rose)',
        status: {
          complete: 'var(--status-complete)',
          partial: 'var(--status-partial)',
          failed: 'var(--status-failed)',
          pending: 'var(--status-pending)',
          collecting: 'var(--status-collecting)',
        },
      },
      fontFamily: {
        sans: ['var(--font-ui)'],
        display: ['var(--font-heading)'],
      },
      fontSize: {
        sm: 'var(--fs-sm)',
        base: 'var(--fs-md)',
        lg: 'var(--fs-lg)',
      },
      spacing: {
        1: 'var(--space-1)',
        2: 'var(--space-2)',
        3: 'var(--space-3)',
        4: 'var(--space-4)',
        6: 'var(--space-6)',
        8: 'var(--space-8)',
      },
      borderRadius: { card: 'var(--card-radius)' },
      boxShadow: { glass: 'var(--glass-shadow)' },
      transitionTimingFunction: { motion: 'cubic-bezier(0.22, 1, 0.36, 1)' },
    },
  },
  plugins: [],
} satisfies Config;
