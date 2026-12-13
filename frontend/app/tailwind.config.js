/** @type {import('tailwindcss').Config} */

// T-mart pastel palette. Change a colour here and it updates across the whole site.
//   lavender = main brand colour (buttons, links, highlights)
//   blush    = accent (badges, "Buy now", sale tags)
//   mint     = success (free shipping, in stock)
//   peach / butter / sky = soft backgrounds for banners and categories
//   ink      = text and borders (a warm grey with a hint of purple)
module.exports = {
  content: ['./src/**/*.{js,jsx,ts,tsx}'],
  theme: {
    extend: {
      colors: {
        cream: '#fcfaff',
        lavender: {
          50: '#f7f5ff', 100: '#efebff', 200: '#e0d8fe', 300: '#c9bbfc', 400: '#ab95f7',
          500: '#8f72ec', 600: '#7656d6', 700: '#6043b3', 800: '#4a348a', 900: '#362666',
        },
        blush: {
          50: '#fff5f8', 100: '#ffe7ef', 200: '#ffd0df', 300: '#fdb1c8', 400: '#f78dac',
          500: '#ec6b91', 600: '#d24f77', 700: '#ad3b5e',
        },
        mint: {
          50: '#f0fbf6', 100: '#dcf6ea', 200: '#bbecd6', 300: '#8edcbb', 400: '#5cc79d',
          500: '#3aad82', 600: '#2b8d69', 700: '#236f54',
        },
        peach: {
          50: '#fff8f2', 100: '#ffecdc', 200: '#ffd8ba', 300: '#ffbd8f', 400: '#fb9d66', 500: '#ef8146', 600: '#d06630',
        },
        butter: {
          50: '#fffcf0', 100: '#fff6d4', 200: '#ffeca8', 300: '#ffdf77', 400: '#fbcd48', 500: '#e5b22a', 600: '#b98a12', 700: '#8c680e', 800: '#6b500d',
        },
        sky: {
          50: '#f2f9ff', 100: '#e1f1ff', 200: '#c5e4ff', 300: '#9dd1ff',
        },
        ink: {
          50: '#faf9fc', 100: '#f3f1f8', 200: '#e7e4ef', 300: '#d3cee0', 400: '#aaa4bf',
          500: '#837d99', 600: '#635d79', 700: '#4b4660', 800: '#353147', 900: '#252233',
        },
      },
      fontFamily: {
        sans: ['"Nunito Variable"', 'Nunito', 'ui-rounded', 'system-ui', '-apple-system', 'Segoe UI', 'Roboto', 'sans-serif'],
      },
      boxShadow: {
        soft: '0 1px 2px rgba(54, 38, 102, 0.04), 0 4px 16px -4px rgba(54, 38, 102, 0.08)',
        'soft-lg': '0 2px 4px rgba(54, 38, 102, 0.04), 0 16px 40px -12px rgba(54, 38, 102, 0.18)',
        glow: '0 8px 24px -8px rgba(143, 114, 236, 0.55)',
      },
      borderRadius: {
        '4xl': '2rem',
      },
    },
  },
  plugins: [],
};
