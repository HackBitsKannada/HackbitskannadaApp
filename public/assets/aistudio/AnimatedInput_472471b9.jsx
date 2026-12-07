import { useId, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';
import { AlertCircle, Check, Eye, EyeOff } from 'lucide-react';

/**
 * Floating-label obsidian glass input with real-time validation, shake error, and password reveal.
 */
export default function AnimatedInput({
  label,
  type = 'text',
  value,
  onChange,
  onBlur,
  icon: Icon,
  error,
  isValid,
  autoComplete,
  placeholder = '',
  isDark,
  showPasswordToggle = false,
  shakeKey = 0,
}) {
  const id = useId();
  const [focused, setFocused] = useState(false);
  const [revealed, setRevealed] = useState(false);

  const isPassword = type === 'password';
  const inputType = isPassword && revealed ? 'text' : type;
  const hasValue = value.length > 0;
  const isFloating = focused || hasValue;

  const borderClass = error
    ? 'border-rose-500/80 ring-2 ring-rose-500/20'
    : focused
      ? isDark
        ? 'border-cyan-400/75 ring-2 ring-cyan-400/20'
        : 'border-indigo-500/75 ring-2 ring-indigo-500/15'
      : isValid
        ? 'border-emerald-500/50'
        : isDark
          ? 'border-white/12 hover:border-white/25'
          : 'border-slate-900/12 hover:border-slate-900/25';

  return (
    <div className="space-y-1.5">
      <motion.div
        key={shakeKey}
        animate={
          error && shakeKey > 0
            ? { x: [0, -7, 7, -5, 5, -2, 2, 0] }
            : { x: 0 }
        }
        transition={{ duration: 0.4 }}
        className={`group relative flex items-center rounded-2xl border transition-all duration-300 ${borderClass} ${
          isDark
            ? 'bg-slate-950/55 shadow-[inset_0_2px_6px_rgba(0,0,0,0.45)]'
            : 'bg-white/75 shadow-[inset_0_1px_4px_rgba(15,23,42,0.06)]'
        }`}
      >
        {/* Subtle focus glow halo */}
        <AnimatePresence>
          {focused && !error && (
            <motion.span
              aria-hidden="true"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.2 }}
              className="pointer-events-none absolute -inset-px rounded-2xl bg-gradient-to-r from-indigo-500/15 via-cyan-400/15 to-purple-500/15 blur-[2px]"
            />
          )}
        </AnimatePresence>

        {/* Leading icon */}
        {Icon && (
          <div className="relative z-10 flex items-center pl-4">
            <motion.div
              animate={{
                scale: focused ? 1.08 : 1,
              }}
              transition={{ type: 'spring', stiffness: 360, damping: 22 }}
              className={`transition-colors duration-200 ${
                error
                  ? 'text-rose-400'
                  : focused
                    ? isDark
                      ? 'text-cyan-400'
                      : 'text-indigo-600'
                    : isDark
                      ? 'text-slate-400'
                      : 'text-slate-500'
              }`}
            >
              <Icon size={17} strokeWidth={1.9} />
            </motion.div>
          </div>
        )}

        {/* Input & floating label */}
        <div className="relative z-10 flex-1">
          <label
            htmlFor={id}
            className={`pointer-events-none absolute left-3 origin-left transition-all duration-200 ease-out ${
              isFloating
                ? 'top-2 text-[11px] font-medium tracking-wide'
                : 'top-1/2 -translate-y-1/2 text-sm'
            } ${
              error
                ? 'text-rose-400'
                : focused
                  ? isDark
                    ? 'text-cyan-300'
                    : 'text-indigo-600'
                  : isDark
                    ? 'text-slate-400'
                    : 'text-slate-500'
            }`}
          >
            {label}
          </label>

          <input
            id={id}
            type={inputType}
            value={value}
            onChange={onChange}
            onFocus={() => setFocused(true)}
            onBlur={(e) => {
              setFocused(false);
              onBlur?.(e);
            }}
            autoComplete={autoComplete}
            placeholder={focused ? placeholder : ''}
            className={`w-full bg-transparent px-3 pt-6 pb-2 text-sm font-medium outline-none placeholder:text-slate-500/50 ${
              isDark ? 'text-slate-100' : 'text-slate-900'
            }`}
          />
        </div>

        {/* Trailing status + password visibility toggle */}
        <div className="relative z-10 flex items-center gap-1.5 pr-3">
          <AnimatePresence mode="wait">
            {isValid && !error && (
              <motion.span
                key="valid"
                initial={{ scale: 0, opacity: 0 }}
                animate={{ scale: 1, opacity: 1 }}
                exit={{ scale: 0, opacity: 0 }}
                transition={{ type: 'spring', stiffness: 450, damping: 24 }}
                className="flex h-5 w-5 items-center justify-center rounded-full bg-emerald-500/15 text-emerald-400"
                title="Looks good"
              >
                <Check size={12} strokeWidth={2.6} />
              </motion.span>
            )}
          </AnimatePresence>

          {showPasswordToggle && isPassword && (
            <motion.button
              type="button"
              onClick={() => setRevealed((prev) => !prev)}
              whileTap={{ scale: 0.88 }}
              aria-label={revealed ? 'Hide password' : 'Show password'}
              className={`flex h-8 w-8 items-center justify-center rounded-xl transition-colors ${
                isDark
                  ? 'text-slate-400 hover:bg-white/10 hover:text-slate-200'
                  : 'text-slate-500 hover:bg-slate-900/5 hover:text-slate-800'
              }`}
            >
              <AnimatePresence mode="wait" initial={false}>
                <motion.span
                  key={revealed ? 'hide' : 'show'}
                  initial={{ scale: 0.6, opacity: 0, rotate: -15 }}
                  animate={{ scale: 1, opacity: 1, rotate: 0 }}
                  exit={{ scale: 0.6, opacity: 0, rotate: 15 }}
                  transition={{ duration: 0.16 }}
                >
                  {revealed ? <EyeOff size={16} /> : <Eye size={16} />}
                </motion.span>
              </AnimatePresence>
            </motion.button>
          )}
        </div>
      </motion.div>

      {/* Animated inline validation error */}
      <AnimatePresence initial={false}>
        {error && (
          <motion.p
            initial={{ opacity: 0, y: -4, height: 0 }}
            animate={{ opacity: 1, y: 0, height: 'auto' }}
            exit={{ opacity: 0, y: -4, height: 0 }}
            transition={{ duration: 0.2 }}
            className="flex items-center gap-1.5 overflow-hidden pl-1 text-xs font-medium text-rose-400"
          >
            <AlertCircle size={12} className="shrink-0" />
            <span>{error}</span>
          </motion.p>
        )}
      </AnimatePresence>
    </div>
  );
}
