/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        navy: {
          950: '#070E1E',
          900: '#0B162C',
          800: '#132242',
          700: '#1D325D',
        },
        brand: {
          50: '#EEF4FF',
          100: '#DCE7FF',
          200: '#B9CEFF',
          300: '#8AB0FF',
          400: '#5889FB',
          500: '#2E66F5',
          600: '#2150D6',
          700: '#1B3FB0',
        },
        accent: {
          500: '#6D4AFF',
          600: '#5736E5',
        },
      },
      fontFamily: {
        sans: ['"Plus Jakarta Sans"', 'Inter', 'system-ui', '-apple-system', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'SFMono-Regular', 'monospace'],
      },
      boxShadow: {
        card: '0 1px 2px rgba(11, 22, 44, 0.04), 0 8px 24px -12px rgba(11, 22, 44, 0.08)',
        elevated: '0 20px 45px -20px rgba(11, 22, 44, 0.22)',
      },
    },
  },
  plugins: [],
};
