import React from 'react';

const tints = {
  lavender: 'bg-lavender-100 text-lavender-600',
  blush: 'bg-blush-100 text-blush-600',
  mint: 'bg-mint-100 text-mint-600',
  peach: 'bg-peach-100 text-peach-600',
  butter: 'bg-butter-100 text-butter-700',
};

/**
 * A friendly "nothing here" / "something went wrong" panel.
 * <EmptyState icon={Search} title="No products found" message="..." action={<button/>} />
 */
const EmptyState = ({ icon: Icon, title, message, action, tint = 'lavender', className = '' }) => (
  <div className={`card flex flex-col items-center px-6 py-14 text-center ${className}`}>
    {Icon && (
      <div className="relative mb-5">
        <div className="absolute inset-0 scale-150 rounded-full bg-gradient-to-br from-lavender-100 via-blush-100 to-peach-100 opacity-60 blur-2xl" />
        <div className={`relative flex h-20 w-20 items-center justify-center rounded-3xl ${tints[tint] || tints.lavender}`}>
          <Icon size={36} strokeWidth={1.75} />
        </div>
      </div>
    )}
    <h3 className="mb-2 text-xl font-extrabold text-ink-900">{title}</h3>
    {message && <p className="mb-6 max-w-md text-ink-500">{message}</p>}
    {action}
  </div>
);

export const LoadingState = ({ label = 'Loading…' }) => (
  <div className="flex flex-col items-center justify-center gap-4 py-24 text-ink-500" role="status">
    <div className="spinner" />
    <span className="text-sm font-semibold">{label}</span>
  </div>
);

export default EmptyState;
