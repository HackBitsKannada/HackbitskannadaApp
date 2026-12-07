import { motion } from 'framer-motion';
import { Loader2 } from 'lucide-react';

const PROVIDERS = [
  {
    id: 'google',
    label: 'Google',
    icon: () => (
      <svg viewBox="0 0 24 24" className="h-4 w-4" aria-hidden="true">
        <path
          fill="#EA4335"
          d="M12 10.2v3.9h5.4c-.2 1.3-1.5 3.7-5.4 3.7-3.3 0-6-2.7-6-6s2.7-6 6-6c1.9 0 3.1.8 3.8 1.5l2.6-2.5C16.7 3.2 14.5 2.2 12 2.2 6.6 2.2 2.2 6.6 2.2 12s4.4 9.8 9.8 9.8c5.7 0 9.4-4 9.4-9.6 0-.6-.1-1.2-.2-2H12z"
        />
        <path
          fill="#4285F4"
          d="M21.4 12.2c0-.6-.1-1.2-.2-2H12v3.9h5.4c-.3 1.4-1.1 2.5-2.2 3.2l3.4 2.6c2-1.8 2.8-4.5 2.8-7.7z"
        />
        <path
          fill="#FBBC05"
          d="M6 14.3c-.2-.7-.4-1.5-.4-2.3s.1-1.6.4-2.3L2.6 7.1C1.9 8.6 1.5 10.2 1.5 12s.4 3.4 1.1 4.9L6 14.3z"
        />
        <path
          fill="#34A853"
          d="M12 21.8c2.7 0 5-.9 6.6-2.4l-3.4-2.6c-.9.6-2 .9-3.2.9-2.5 0-4.6-1.7-5.4-4l-3.5 2.6c1.7 3.4 5.1 5.5 8.9 5.5z"
        />
      </svg>
    ),
  },
  {
    id: 'github',
    label: 'GitHub',
    icon: ({ isDark }) => (
      <svg
        viewBox="0 0 24 24"
        className={`h-4 w-4 ${isDark ? 'fill-white' : 'fill-slate-900'}`}
        aria-hidden="true"
      >
        <path d="M12 .5C5.65.5.5 5.65.5 12c0 5.08 3.29 9.39 7.86 10.91.58.11.79-.25.79-.56 0-.28-.01-1.02-.02-2-3.2.69-3.88-1.54-3.88-1.54-.52-1.33-1.28-1.68-1.28-1.68-1.05-.72.08-.7.08-.7 1.16.08 1.77 1.19 1.77 1.19 1.03 1.76 2.7 1.25 3.36.96.1-.75.4-1.25.73-1.54-2.55-.29-5.23-1.28-5.23-5.68 0-1.25.45-2.28 1.19-3.08-.12-.29-.52-1.46.11-3.04 0 0 .97-.31 3.17 1.18a11 11 0 0 1 5.78 0c2.2-1.49 3.17-1.18 3.17-1.18.63 1.58.23 2.75.11 3.04.74.8 1.19 1.83 1.19 3.08 0 4.41-2.69 5.39-5.25 5.67.41.36.78 1.06.78 2.14 0 1.54-.01 2.79-.01 3.17 0 .31.21.68.8.56A11.5 11.5 0 0 0 23.5 12C23.5 5.65 18.35.5 12 .5Z" />
      </svg>
    ),
  },
  {
    id: 'apple',
    label: 'Apple',
    icon: ({ isDark }) => (
      <svg
        viewBox="0 0 24 24"
        className={`h-4 w-4 ${isDark ? 'fill-white' : 'fill-slate-900'}`}
        aria-hidden="true"
      >
        <path d="M16.37 12.63c-.02-2.16 1.76-3.2 1.84-3.25-1-1.47-2.57-1.67-3.12-1.7-1.31-.13-2.58.78-3.25.78-.67 0-1.7-.76-2.8-.74-1.43.02-2.76.84-3.5 2.12-1.5 2.6-.38 6.44 1.07 8.54.71 1.03 1.56 2.18 2.67 2.14 1.08-.04 1.49-.7 2.79-.7 1.3 0 1.67.7 2.8.68 1.16-.02 1.89-1.05 2.59-2.08.82-1.2 1.16-2.36 1.18-2.42-.03-.01-2.25-.86-2.27-3.37ZM14.23 6.32c.59-.72.99-1.71.88-2.7-.85.03-1.88.57-2.49 1.28-.54.63-1.02 1.64-.89 2.61.95.07 1.91-.48 2.5-1.19Z" />
      </svg>
    ),
  },
];

/**
 * Staggered OAuth social buttons with sheen sweep and per-provider loading state.
 */
export default function SocialAuthButtons({
  onProviderClick,
  activeProvider,
  disabled,
  isDark,
}) {
  return (
    <div className="grid grid-cols-3 gap-2.5">
      {PROVIDERS.map((provider, idx) => {
        const Icon = provider.icon;
        const isLoading = activeProvider === provider.id;

        return (
          <motion.button
            key={provider.id}
            type="button"
            disabled={disabled}
            onClick={() => onProviderClick(provider.id)}
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.08 * idx, duration: 0.35 }}
            whileHover={{ y: -2, scale: 1.02 }}
            whileTap={{ scale: 0.96 }}
            className={`btn-sheen relative flex h-11 items-center justify-center gap-2 overflow-hidden rounded-xl border text-xs font-semibold transition-colors duration-200 disabled:cursor-not-allowed disabled:opacity-60 ${
              isDark
                ? 'border-white/12 bg-white/[0.04] text-slate-200 hover:border-white/25 hover:bg-white/[0.08]'
                : 'border-slate-900/10 bg-white/80 text-slate-700 hover:border-slate-900/20 hover:bg-white'
            }`}
          >
            {isLoading ? (
              <Loader2 size={16} className="animate-spin text-cyan-400" />
            ) : (
              <Icon isDark={isDark} />
            )}
            <span className="hidden sm:inline">{provider.label}</span>
          </motion.button>
        );
      })}
    </div>
  );
}
