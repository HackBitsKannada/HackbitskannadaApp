import { motion } from 'framer-motion';
import { Check } from 'lucide-react';

export function evaluatePassword(password) {
  const checks = [
    { id: 'len', label: '8+ chars', passed: password.length >= 8 },
    { id: 'upper', label: 'Uppercase', passed: /[A-Z]/.test(password) },
    { id: 'num', label: 'Number', passed: /[0-9]/.test(password) },
    { id: 'sym', label: 'Symbol', passed: /[^A-Za-z0-9]/.test(password) },
  ];

  const score = checks.filter((c) => c.passed).length;
  return { checks, score };
}

const LEVELS = [
  { label: 'Weak', barColor: 'bg-rose-500', textColor: 'text-rose-400' },
  { label: 'Fair', barColor: 'bg-amber-500', textColor: 'text-amber-400' },
  { label: 'Strong', barColor: 'bg-cyan-400', textColor: 'text-cyan-400' },
  { label: 'Fortress', barColor: 'bg-emerald-400', textColor: 'text-emerald-400' },
];

/**
 * Animated 4-segment password strength indicator + rule pills.
 */
export default function PasswordStrengthMeter({ password, isDark }) {
  if (!password) return null;

  const { checks, score } = evaluatePassword(password);
  const levelIdx = Math.max(0, score - 1);
  const level = LEVELS[levelIdx];

  return (
    <motion.div
      initial={{ opacity: 0, y: -6, height: 0 }}
      animate={{ opacity: 1, y: 0, height: 'auto' }}
      exit={{ opacity: 0, y: -6, height: 0 }}
      transition={{ duration: 0.25 }}
      className="space-y-2 overflow-hidden pt-1"
    >
      <div className="flex items-center justify-between text-xs">
        <span className={isDark ? 'text-slate-400' : 'text-slate-500'}>
          Password strength
        </span>
        <motion.span
          key={level.label}
          initial={{ opacity: 0, y: 3 }}
          animate={{ opacity: 1, y: 0 }}
          className={`font-mono-tech text-[11px] font-semibold tracking-wide uppercase ${level.textColor}`}
        >
          {level.label}
        </motion.span>
      </div>

      {/* 4 animated bars */}
      <div className="grid grid-cols-4 gap-1.5">
        {[0, 1, 2, 3].map((idx) => {
          const active = idx < score;
          return (
            <div
              key={idx}
              className={`h-1.5 overflow-hidden rounded-full ${
                isDark ? 'bg-white/10' : 'bg-slate-900/10'
              }`}
            >
              <motion.div
                initial={false}
                animate={{
                  scaleX: active ? 1 : 0,
                  opacity: active ? 1 : 0,
                }}
                transition={{ type: 'spring', stiffness: 320, damping: 26 }}
                style={{ transformOrigin: 'left' }}
                className={`h-full w-full rounded-full ${level.barColor}`}
              />
            </div>
          );
        })}
      </div>

      {/* Criteria badges */}
      <div className="flex flex-wrap gap-1.5 pt-0.5">
        {checks.map((item) => (
          <motion.span
            key={item.id}
            animate={{
              scale: item.passed ? [1, 1.06, 1] : 1,
            }}
            transition={{ duration: 0.2 }}
            className={`inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-[10px] font-medium transition-colors duration-200 ${
              item.passed
                ? 'border-emerald-500/35 bg-emerald-500/12 text-emerald-400'
                : isDark
                  ? 'border-white/10 bg-white/[0.03] text-slate-400'
                  : 'border-slate-900/10 bg-slate-900/[0.03] text-slate-500'
            }`}
          >
            <Check
              size={10}
              strokeWidth={2.5}
              className={item.passed ? 'opacity-100' : 'opacity-30'}
            />
            {item.label}
          </motion.span>
        ))}
      </div>
    </motion.div>
  );
}
