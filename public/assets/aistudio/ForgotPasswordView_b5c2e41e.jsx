import { useState } from 'react';
import { motion } from 'framer-motion';
import { ArrowLeft, KeyRound, Mail, Sparkles } from 'lucide-react';
import AnimatedInput from './AnimatedInput';
import SubmitMorphButton from './SubmitMorphButton';

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/**
 * Animated forgot-password recovery flow embedded cleanly inside the glass card.
 */
export default function ForgotPasswordView({ initialEmail = '', onBack, isDark }) {
  const [email, setEmail] = useState(initialEmail);
  const [touched, setTouched] = useState(false);
  const [shakeKey, setShakeKey] = useState(0);
  const [status, setStatus] = useState('idle'); // 'idle' | 'loading' | 'success'
  const [sent, setSent] = useState(false);

  const isEmailValid = EMAIL_RE.test(email.trim());
  const emailError =
    touched && !isEmailValid
      ? email.trim() === ''
        ? 'Email address is required'
        : 'Enter a valid email address'
      : '';

  const handleSubmit = (e) => {
    e.preventDefault();
    setTouched(true);

    if (!isEmailValid) {
      setShakeKey((k) => k + 1);
      return;
    }

    setStatus('loading');
    setTimeout(() => {
      setStatus('success');
      setTimeout(() => {
        setSent(true);
      }, 650);
    }, 1050);
  };

  return (
    <motion.div
      key="forgot-flow"
      initial={{ opacity: 0, x: 24, scale: 0.98 }}
      animate={{ opacity: 1, x: 0, scale: 1 }}
      exit={{ opacity: 0, x: -24, scale: 0.98 }}
      transition={{ duration: 0.32, ease: [0.22, 1, 0.36, 1] }}
      className="space-y-6"
    >
      <button
        type="button"
        onClick={onBack}
        className={`inline-flex items-center gap-1.5 text-xs font-medium transition-colors ${
          isDark
            ? 'text-slate-400 hover:text-cyan-300'
            : 'text-slate-600 hover:text-indigo-600'
        }`}
      >
        <ArrowLeft size={14} />
        Back to Sign In
      </button>

      {!sent ? (
        <>
          <div className="space-y-1.5">
            <div className="inline-flex h-11 w-11 items-center justify-center rounded-2xl bg-gradient-to-br from-indigo-500/20 to-cyan-400/20 text-cyan-400 ring-1 ring-cyan-400/30">
              <KeyRound size={20} />
            </div>
            <h2
              className={`font-display pt-1 text-2xl font-bold tracking-tight ${
                isDark ? 'text-white' : 'text-slate-900'
              }`}
            >
              Reset your password
            </h2>
            <p
              className={`text-sm leading-relaxed ${
                isDark ? 'text-slate-400' : 'text-slate-600'
              }`}
            >
              Enter the email linked to your account and we&apos;ll send an encrypted recovery link.
            </p>
          </div>

          <form onSubmit={handleSubmit} className="space-y-4" noValidate>
            <AnimatedInput
              label="Email address"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              onBlur={() => setTouched(true)}
              icon={Mail}
              error={emailError}
              isValid={isEmailValid}
              autoComplete="email"
              placeholder="alex@company.com"
              isDark={isDark}
              shakeKey={shakeKey}
            />

            <SubmitMorphButton
              status={status}
              idleLabel="Send Recovery Link"
              loadingLabel="Dispatching link..."
              successLabel="Link Dispatched"
            />
          </form>
        </>
      ) : (
        <motion.div
          initial={{ opacity: 0, scale: 0.94 }}
          animate={{ opacity: 1, scale: 1 }}
          className="space-y-5 py-3 text-center"
        >
          <motion.div
            initial={{ scale: 0 }}
            animate={{ scale: 1 }}
            transition={{ type: 'spring', stiffness: 320, damping: 20 }}
            className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-emerald-500/15 text-emerald-400 ring-1 ring-emerald-400/35"
          >
            <Sparkles size={28} />
          </motion.div>

          <div className="space-y-1.5">
            <h3
              className={`font-display text-xl font-bold ${
                isDark ? 'text-white' : 'text-slate-900'
              }`}
            >
              Check your inbox
            </h3>
            <p
              className={`text-sm leading-relaxed ${
                isDark ? 'text-slate-400' : 'text-slate-600'
              }`}
            >
              We sent a one-time recovery link to{' '}
              <span
                className={`font-medium ${
                  isDark ? 'text-cyan-300' : 'text-indigo-600'
                }`}
              >
                {email}
              </span>
              .
            </p>
          </div>

          <button
            type="button"
            onClick={onBack}
            className="w-full rounded-2xl bg-gradient-to-r from-indigo-600 to-cyan-500 py-3 text-sm font-semibold text-white shadow-lg shadow-indigo-500/25 transition hover:opacity-95"
          >
            Return to Sign In
          </button>
        </motion.div>
      )}
    </motion.div>
  );
}
