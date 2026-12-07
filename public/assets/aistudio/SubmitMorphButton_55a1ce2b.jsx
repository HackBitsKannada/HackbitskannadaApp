import { AnimatePresence, motion } from 'framer-motion';
import { ArrowRight } from 'lucide-react';

/**
 * Multi-state morphing action button: idle -> loading spinner -> animated SVG checkmark.
 */
export default function SubmitMorphButton({
  status = 'idle', // 'idle' | 'loading' | 'success'
  idleLabel,
  loadingLabel,
  successLabel,
  disabled = false,
}) {
  const isSuccess = status === 'success';
  const isLoading = status === 'loading';

  return (
    <motion.button
      type="submit"
      disabled={disabled || isLoading || isSuccess}
      whileHover={status === 'idle' ? { scale: 1.015, y: -1 } : undefined}
      whileTap={status === 'idle' ? { scale: 0.985 } : undefined}
      className={`btn-sheen relative flex h-12 w-full items-center justify-center overflow-hidden rounded-2xl font-semibold text-sm text-white shadow-lg transition-all duration-300 focus:outline-none focus-visible:ring-2 focus-visible:ring-cyan-400 ${
        isSuccess
          ? 'bg-gradient-to-r from-emerald-500 to-teal-500 shadow-emerald-500/35'
          : 'bg-gradient-to-r from-indigo-600 via-violet-600 to-cyan-500 shadow-indigo-600/30 hover:shadow-cyan-500/30'
      }`}
    >
      <AnimatePresence mode="wait" initial={false}>
        {status === 'idle' && (
          <motion.span
            key="idle"
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -8 }}
            transition={{ duration: 0.18 }}
            className="flex items-center gap-2"
          >
            <span>{idleLabel}</span>
            <ArrowRight
              size={16}
              className="transition-transform duration-200 group-hover:translate-x-0.5"
            />
          </motion.span>
        )}

        {status === 'loading' && (
          <motion.span
            key="loading"
            initial={{ opacity: 0, scale: 0.85 }}
            animate={{ opacity: 1, scale: 1 }}
            exit={{ opacity: 0, scale: 0.85 }}
            transition={{ duration: 0.2 }}
            className="flex items-center gap-2.5"
          >
            <svg
              className="h-5 w-5 animate-spin text-white"
              viewBox="0 0 24 24"
              fill="none"
              aria-hidden="true"
            >
              <circle
                cx="12"
                cy="12"
                r="9"
                stroke="currentColor"
                strokeOpacity="0.25"
                strokeWidth="2.5"
              />
              <path
                d="M21 12a9 9 0 0 0-9-9"
                stroke="currentColor"
                strokeWidth="2.5"
                strokeLinecap="round"
              />
            </svg>
            <span className="tracking-wide">{loadingLabel}</span>
          </motion.span>
        )}

        {status === 'success' && (
          <motion.span
            key="success"
            initial={{ opacity: 0, scale: 0.8 }}
            animate={{ opacity: 1, scale: 1 }}
            exit={{ opacity: 0 }}
            transition={{ type: 'spring', stiffness: 400, damping: 24 }}
            className="flex items-center gap-2"
          >
            <svg
              viewBox="0 0 24 24"
              className="h-5 w-5 text-white"
              fill="none"
              aria-hidden="true"
            >
              <motion.path
                d="M5 13l4.5 4.5L19 7"
                stroke="currentColor"
                strokeWidth="2.6"
                strokeLinecap="round"
                strokeLinejoin="round"
                initial={{ pathLength: 0 }}
                animate={{ pathLength: 1 }}
                transition={{ duration: 0.38, ease: 'easeOut' }}
              />
            </svg>
            <span>{successLabel}</span>
          </motion.span>
        )}
      </AnimatePresence>
    </motion.button>
  );
}
