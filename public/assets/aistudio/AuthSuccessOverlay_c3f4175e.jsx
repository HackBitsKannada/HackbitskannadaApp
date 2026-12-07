import { motion } from 'framer-motion';
import { LogOut, ShieldCheck } from 'lucide-react';

/**
 * Post-authentication celebration view with animated SVG ring and session badge.
 */
export default function AuthSuccessOverlay({ user, mode, onReset, isDark }) {
  return (
    <motion.div
      key="auth-success"
      initial={{ opacity: 0, scale: 0.92, y: 12 }}
      animate={{ opacity: 1, scale: 1, y: 0 }}
      exit={{ opacity: 0, scale: 0.94, y: -12 }}
      transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
      className="space-y-6 py-4 text-center"
    >
      {/* Animated glowing emblem */}
      <div className="relative mx-auto flex h-24 w-24 items-center justify-center">
        <motion.span
          animate={{ scale: [1, 1.18, 1], opacity: [0.45, 0.15, 0.45] }}
          transition={{ duration: 2.8, repeat: Infinity, ease: 'easeInOut' }}
          className="absolute inset-0 rounded-full bg-emerald-500/25 blur-md"
        />
        <svg viewBox="0 0 80 80" className="h-24 w-24 -rotate-90">
          <circle
            cx="40"
            cy="40"
            r="35"
            fill="none"
            stroke="currentColor"
            strokeOpacity="0.15"
            strokeWidth="3"
            className="text-emerald-400"
          />
          <motion.circle
            cx="40"
            cy="40"
            r="35"
            fill="none"
            stroke="url(#successGrad)"
            strokeWidth="3.5"
            strokeLinecap="round"
            initial={{ pathLength: 0 }}
            animate={{ pathLength: 1 }}
            transition={{ duration: 0.85, ease: [0.22, 1, 0.36, 1] }}
          />
          <defs>
            <linearGradient id="successGrad" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0%" stopColor="#34d399" />
              <stop offset="100%" stopColor="#22d3ee" />
            </linearGradient>
          </defs>
        </svg>

        <motion.div
          initial={{ scale: 0 }}
          animate={{ scale: 1 }}
          transition={{ delay: 0.25, type: 'spring', stiffness: 360, damping: 20 }}
          className="absolute flex h-14 w-14 items-center justify-center rounded-full bg-gradient-to-br from-emerald-500 to-teal-500 text-white shadow-lg shadow-emerald-500/35"
        >
          <ShieldCheck size={28} />
        </motion.div>
      </div>

      <div className="space-y-2">
        <motion.div
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.2 }}
          className="inline-flex items-center gap-1.5 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-3 py-1 text-[11px] font-semibold tracking-wider text-emerald-400 uppercase"
        >
          <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
          Session Verified
        </motion.div>

        <motion.h2
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.28 }}
          className={`font-display text-2xl font-bold tracking-tight ${
            isDark ? 'text-white' : 'text-slate-900'
          }`}
        >
          {mode === 'signup' ? 'Account Created' : 'Welcome Back'}
          {user.name ? `, ${user.name.split(' ')[0]}` : ''}
        </motion.h2>

        <motion.p
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.34 }}
          className={`text-sm ${isDark ? 'text-slate-400' : 'text-slate-600'}`}
        >
          Authenticated via{' '}
          <span className={isDark ? 'text-cyan-300' : 'text-indigo-600'}>
            {user.provider || user.email}
          </span>
        </motion.p>
      </div>

      {/* Session telemetry pill */}
      <motion.div
        initial={{ opacity: 0, y: 10 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.42 }}
        className={`rounded-2xl border p-3.5 text-left font-mono-tech text-xs ${
          isDark
            ? 'border-white/10 bg-slate-950/60 text-slate-300'
            : 'border-slate-900/10 bg-slate-900/[0.03] text-slate-700'
        }`}
      >
        <div className="flex items-center justify-between">
          <span className="text-slate-400">TOKEN_STATUS</span>
          <span className="text-emerald-400">ACTIVE_TLS_1.3</span>
        </div>
        <div className="mt-1.5 flex items-center justify-between">
          <span className="text-slate-400">IDENTITY</span>
          <span className="truncate pl-4">{user.email}</span>
        </div>
      </motion.div>

      <motion.button
        type="button"
        onClick={onReset}
        whileHover={{ scale: 1.02 }}
        whileTap={{ scale: 0.97 }}
        className={`inline-flex w-full items-center justify-center gap-2 rounded-2xl border py-3 text-sm font-semibold transition-colors ${
          isDark
            ? 'border-white/15 bg-white/[0.05] text-slate-200 hover:bg-white/[0.1]'
            : 'border-slate-900/12 bg-slate-900/[0.04] text-slate-800 hover:bg-slate-900/[0.08]'
        }`}
      >
        <LogOut size={16} />
        Sign Out &amp; Replay Demo
      </motion.button>
    </motion.div>
  );
}
