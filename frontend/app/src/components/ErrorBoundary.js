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
      <div className="min-h-screen flex items-center justify-center bg-gray-50 p-6">
        <div className="max-w-md text-center">
          <h1 className="text-2xl font-bold text-gray-900 mb-2">Something went wrong</h1>
          <p className="text-gray-600 mb-6">
            Sorry, this page couldn&apos;t be shown. Please try again in a moment.
          </p>
          <button
            type="button"
            onClick={() => window.location.assign('/')}
            className="px-5 py-2 rounded-lg bg-blue-600 text-white hover:bg-blue-700"
          >
            Back to the home page
          </button>
        </div>
      </div>
    );
  }
}
