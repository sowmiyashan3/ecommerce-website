import React from 'react';

/**
 * If any page throws while rendering, React unmounts the whole app and the
 * screen goes blank. This catches the error and shows a friendly message
 * instead, with a way to recover.
 */
export default class ErrorBoundary extends React.Component {
  constructor(props) {
    super(props);
    this.state = { hasError: false };
  }

  static getDerivedStateFromError() {
    return { hasError: true };
  }

  componentDidCatch(error, info) {
    console.error('Something crashed while rendering:', error, info?.componentStack);
  }

  render() {
    if (!this.state.hasError) {
      return this.props.children;
    }
    return (
      <div className="flex min-h-screen items-center justify-center bg-gradient-to-br from-lavender-50 via-cream to-blush-50 p-6">
        <div className="card max-w-md px-8 py-12 text-center">
          <div className="mx-auto mb-5 flex h-20 w-20 items-center justify-center rounded-3xl bg-blush-100 text-4xl">
            🧁
          </div>
          <h1 className="mb-2 text-2xl font-black text-ink-900">Something went wrong</h1>
          <p className="mb-8 text-ink-500">
            Sorry, this page couldn&apos;t be shown. Please try again in a moment.
          </p>
          <button
            type="button"
            onClick={() => window.location.assign('/')}
            className="btn-primary"
          >
            Back to the home page
          </button>
        </div>
      </div>
    );
  }
}
