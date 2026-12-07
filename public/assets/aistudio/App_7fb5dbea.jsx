import { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';
import {
  Check,
  Lock,
  Mail,
  Shield,
  Sparkles,
  User,
} from 'lucide-react';
import ShaderMeshCanvas from './components/ShaderMeshCanvas';
import TiltGlassCard from './components/TiltGlassCard';
import ThemeToggle from './components/ThemeToggle';
import AnimatedInput from './components/AnimatedInput';
import PasswordStrengthMeter, {
  evaluatePassword,
} from './components/PasswordStrengthMeter';
import SocialAuthButtons from './components/SocialAuthButtons';
import SubmitMorphButton from './components/SubmitMorphButton';
import ForgotPasswordView from './components/ForgotPasswordView';
import AuthSuccessOverlay from './components/AuthSuccessOverlay';

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const cardVariants = {
  enter: (direction) => ({
    opacity: 0,
    rotateY: direction > 0 ? 12 : -12,
    x: direction > 0 ? 28 : -28,
    scale: 0.97,
  }),
  center: {
    opacity: 1,
    rotateY: 0,
    x: 0,
    scale: 1,
    transition: {
      duration: 0.38,
      ease: [0.22, 1, 0.36, 1],
    },
  },
  exit: (direction) => ({
    opacity: 0,
    rotateY: direction > 0 ? -12 : 12,
    x: direction > 0 ? -28 : 28,
    scale: 0.97,
    transition: {
      duration: 0.24,
      ease: [0.4, 0, 1, 1],
    },
  }),
};

export default function App() {
  const [isDark, setIsDark] = useState(true);
  const [view, setView] = useState('login'); // 'login' | 'signup' | 'forgot' | 'success'
  const [direction, setDirection] = useState(1);

  // Form fields
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(true);

  // Interaction & validation state
  const [touched, setTouched] = useState({});
  const [shakeKey, setShakeKey] = useState(0);
  const [submitStatus, setSubmitStatus] = useState('idle'); // 'idle' | 'loading' | 'success'
  const [socialLoading, setSocialLoading] = useState(null);
  const [authedUser, setAuthedUser] = useState(null);
  const [lastAuthMode, setLastAuthMode] = useState('login');

  useEffect(() => {
    const root = document.documentElement;
    if (isDark) {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
  }, [isDark]);

  // Validation checks
  const isNameValid = name.trim().length >= 2;
  const isEmailValid = EMAIL_RE.test(email.trim());
  const { score: passwordScore } = evaluatePassword(password);
  const isPasswordValid =
    view === 'login' ? password.length >= 6 : passwordScore >= 3;
  const isConfirmValid =
    confirmPassword.length > 0 && confirmPassword === password;

  const errors = {
    name:
      touched.name && !isNameValid
        ? name.trim() === ''
          ? 'Full name is required'
          : 'Enter at least 2 characters'
        : '',
    email:
      touched.email && !isEmailValid
        ? email.trim() === ''
          ? 'Email address is required'
          : 'Please enter a valid email'
        : '',
    password:
      touched.password && !isPasswordValid
        ? password === ''
          ? 'Password is required'
          : view === 'login'
            ? 'Minimum 6 characters required'
            : 'Include 8+ chars and strong variety'
        : '',
    confirmPassword:
      touched.confirmPassword && !isConfirmValid
        ? confirmPassword === ''
          ? 'Please confirm your password'
          : 'Passwords do not match'
        : '',
  };

  const switchMode = (nextMode) => {
    if (nextMode === view || submitStatus !== 'idle') return;
    setDirection(nextMode === 'signup' ? 1 : -1);
    setView(nextMode);
    setTouched({});
    setSubmitStatus('idle');
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    if (submitStatus !== 'idle') return;

    if (view === 'login') {
      setTouched({ email: true, password: true });
      if (!isEmailValid || !isPasswordValid) {
        setShakeKey((k) => k + 1);
        return;
      }
    } else if (view === 'signup') {
      setTouched({
        name: true,
        email: true,
        password: true,
        confirmPassword: true,
      });
      if (
        !isNameValid ||
        !isEmailValid ||
        !isPasswordValid ||
        !isConfirmValid
      ) {
        setShakeKey((k) => k + 1);
        return;
      }
    }

    const activeMode = view;
    setLastAuthMode(activeMode);
    setSubmitStatus('loading');

    setTimeout(() => {
      setSubmitStatus('success');
      setTimeout(() => {
        setAuthedUser({
          name: activeMode === 'signup' ? name.trim() : 'Alex Mercer',
          email: email.trim(),
          provider: '',
        });
        setView('success');
        setSubmitStatus('idle');
      }, 800);
    }, 1150);
  };

  const handleSocialLogin = (provider) => {
    if (socialLoading || submitStatus !== 'idle') return;
    setSocialLoading(provider);
    setLastAuthMode(view === 'signup' ? 'signup' : 'login');

    setTimeout(() => {
      setSocialLoading(null);
      setAuthedUser({
        name: 'Alex Mercer',
        email: `alex.mercer@${provider}.oauth`,
        provider: `${provider.charAt(0).toUpperCase() + provider.slice(1)} OAuth`,
      });
      setView('success');
    }, 1050);
  };

  const handleFillDemo = () => {
    if (view === 'signup') {
      setName('Alex Mercer');
      setEmail('alex.mercer@aether.dev');
      setPassword('Obsidian#2026');
      setConfirmPassword('Obsidian#2026');
    } else {
      setEmail('alex.mercer@aether.dev');
      setPassword('Obsidian#2026');
    }
    setTouched({});
  };

  const handleResetDemo = () => {
    setAuthedUser(null);
    setView('login');
    setDirection(-1);
    setTouched({});
    setSubmitStatus('idle');
  };

  return (
    <div className="relative flex min-h-dvh flex-col justify-between overflow-hidden px-4 py-6 sm:px-6">
      {/* Interactive WebGL-inspired canvas mesh & particles */}
      <ShaderMeshCanvas isDark={isDark} />

      {/* Top Navigation Bar */}
      <header className="relative z-20 mx-auto flex w-full max-w-5xl items-center justify-between">
        <motion.div
          initial={{ opacity: 0, x: -14 }}
          animate={{ opacity: 1, x: 0 }}
          transition={{ duration: 0.5 }}
          className="flex items-center gap-2.5"
        >
          <div className="relative flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-indigo-500 via-violet-500 to-cyan-400 text-white shadow-lg shadow-indigo-500/30">
            <Shield size={18} strokeWidth={2.2} />
          </div>
          <div>
            <span
              className={`font-display text-base font-bold tracking-tight ${
                isDark ? 'text-white' : 'text-slate-900'
              }`}
            >
              Aether<span className="text-cyan-400">ID</span>
            </span>
            <p
              className={`font-mono-tech text-[10px] tracking-widest uppercase ${
                isDark ? 'text-slate-400' : 'text-slate-500'
              }`}
            >
              Zero-Trust Portal
            </p>
          </div>
        </motion.div>

        <motion.div
          initial={{ opacity: 0, x: 14 }}
          animate={{ opacity: 1, x: 0 }}
          transition={{ duration: 0.5 }}
          className="flex items-center gap-3"
        >
          <div
            className={`hidden items-center gap-1.5 rounded-full border px-3 py-1.5 text-[11px] font-medium backdrop-blur-md sm:inline-flex ${
              isDark
                ? 'border-white/10 bg-white/[0.04] text-slate-300'
                : 'border-slate-900/10 bg-white/70 text-slate-600'
            }`}
          >
            <span className="h-2 w-2 animate-pulse rounded-full bg-emerald-400" />
            <span>E2E Encrypted</span>
          </div>
          <ThemeToggle isDark={isDark} onToggle={() => setIsDark((d) => !d)} />
        </motion.div>
      </header>

      {/* Hero Centered 3D Tilt Glass Card */}
      <main className="relative z-20 mx-auto my-auto flex w-full max-w-5xl flex-col items-center justify-center py-6">
        <TiltGlassCard isDark={isDark}>
          <AnimatePresence mode="wait" custom={direction}>
            {view === 'success' && authedUser ? (
              <AuthSuccessOverlay
                key="success-view"
                user={authedUser}
                mode={lastAuthMode}
                onReset={handleResetDemo}
                isDark={isDark}
              />
            ) : view === 'forgot' ? (
              <ForgotPasswordView
                key="forgot-view"
                initialEmail={email}
                onBack={() => {
                  setDirection(-1);
                  setView('login');
                }}
                isDark={isDark}
              />
            ) : (
              <motion.div
                key={view}
                custom={direction}
                variants={cardVariants}
                initial="enter"
                animate="center"
                exit="exit"
                style={{ transformStyle: 'preserve-3d' }}
                className="space-y-5"
              >
                {/* Segmented Pill Mode Switcher */}
                <div
                  className={`relative grid grid-cols-2 rounded-2xl border p-1 ${
                    isDark
                      ? 'border-white/10 bg-slate-950/65'
                      : 'border-slate-900/10 bg-slate-200/60'
                  }`}
                >
                  {[
                    { id: 'login', label: 'Sign In' },
                    { id: 'signup', label: 'Create Account' },
                  ].map((tab) => {
                    const active = view === tab.id;
                    return (
                      <button
                        key={tab.id}
                        type="button"
                        onClick={() => switchMode(tab.id)}
                        className={`relative z-10 rounded-xl py-2.5 text-xs font-semibold tracking-wide transition-colors duration-200 ${
                          active
                            ? 'text-white'
                            : isDark
                              ? 'text-slate-400 hover:text-slate-200'
                              : 'text-slate-600 hover:text-slate-900'
                        }`}
                      >
                        {active && (
                          <motion.span
                            layoutId="activeAuthTab"
                            transition={{
                              type: 'spring',
                              stiffness: 380,
                              damping: 30,
                            }}
                            className="absolute inset-0 -z-10 rounded-xl bg-gradient-to-r from-indigo-600 to-cyan-500 shadow-md shadow-indigo-500/25"
                          />
                        )}
                        {tab.label}
                      </button>
                    );
                  })}
                </div>

                {/* Title & Demo Quick Fill */}
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h1
                      className={`font-display text-2xl font-bold tracking-tight ${
                        isDark ? 'text-white' : 'text-slate-900'
                      }`}
                    >
                      {view === 'login' ? 'Welcome back' : 'Create your ID'}
                    </h1>
                    <p
                      className={`mt-1 text-xs sm:text-sm ${
                        isDark ? 'text-slate-400' : 'text-slate-600'
                      }`}
                    >
                      {view === 'login'
                        ? 'Sign in to access your encrypted workspace.'
                        : 'Set up your obsidian passkey in seconds.'}
                    </p>
                  </div>

                  <motion.button
                    type="button"
                    onClick={handleFillDemo}
                    whileHover={{ scale: 1.04 }}
                    whileTap={{ scale: 0.95 }}
                    title="Auto-fill sample credentials"
                    className={`inline-flex shrink-0 items-center gap-1 rounded-full border px-2.5 py-1 text-[11px] font-medium transition-colors ${
                      isDark
                        ? 'border-cyan-400/25 bg-cyan-400/10 text-cyan-300 hover:bg-cyan-400/20'
                        : 'border-indigo-500/25 bg-indigo-500/10 text-indigo-600 hover:bg-indigo-500/15'
                    }`}
                  >
                    <Sparkles size={11} />
                    Demo
                  </motion.button>
                </div>

                {/* Main Auth Form */}
                <form onSubmit={handleSubmit} className="space-y-3.5" noValidate>
                  {view === 'signup' && (
                    <AnimatedInput
                      label="Full name"
                      type="text"
                      value={name}
                      onChange={(e) => setName(e.target.value)}
                      onBlur={() =>
                        setTouched((t) => ({ ...t, name: true }))
                      }
                      icon={User}
                      error={errors.name}
                      isValid={isNameValid}
                      autoComplete="name"
                      placeholder="Alex Mercer"
                      isDark={isDark}
                      shakeKey={shakeKey}
                    />
                  )}

                  <AnimatedInput
                    label="Email address"
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    onBlur={() => setTouched((t) => ({ ...t, email: true }))}
                    icon={Mail}
                    error={errors.email}
                    isValid={isEmailValid}
                    autoComplete="email"
                    placeholder="alex@aether.dev"
                    isDark={isDark}
                    shakeKey={shakeKey}
                  />

                  <div>
                    <AnimatedInput
                      label="Password"
                      type="password"
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      onBlur={() =>
                        setTouched((t) => ({ ...t, password: true }))
                      }
                      icon={Lock}
                      error={errors.password}
                      isValid={isPasswordValid}
                      autoComplete={
                        view === 'login' ? 'current-password' : 'new-password'
                      }
                      placeholder="••••••••••••"
                      isDark={isDark}
                      showPasswordToggle
                      shakeKey={shakeKey}
                    />

                    <AnimatePresence>
                      {view === 'signup' && password.length > 0 && (
                        <PasswordStrengthMeter
                          password={password}
                          isDark={isDark}
                        />
                      )}
                    </AnimatePresence>
                  </div>

                  {view === 'signup' && (
                    <AnimatedInput
                      label="Confirm password"
                      type="password"
                      value={confirmPassword}
                      onChange={(e) => setConfirmPassword(e.target.value)}
                      onBlur={() =>
                        setTouched((t) => ({ ...t, confirmPassword: true }))
                      }
                      icon={Lock}
                      error={errors.confirmPassword}
                      isValid={isConfirmValid}
                      autoComplete="new-password"
                      placeholder="••••••••••••"
                      isDark={isDark}
                      showPasswordToggle
                      shakeKey={shakeKey}
                    />
                  )}

                  {/* Remember me & Forgot Password row */}
                  {view === 'login' && (
                    <div className="flex items-center justify-between pt-0.5 text-xs">
                      <button
                        type="button"
                        onClick={() => setRememberMe((r) => !r)}
                        className="group flex items-center gap-2 select-none"
                      >
                        <span
                          className={`flex h-4.5 w-4.5 items-center justify-center rounded-md border transition-colors duration-200 ${
                            rememberMe
                              ? 'border-cyan-400 bg-gradient-to-br from-indigo-500 to-cyan-500 text-white'
                              : isDark
                                ? 'border-white/20 bg-white/5 group-hover:border-white/35'
                                : 'border-slate-900/20 bg-white group-hover:border-slate-900/35'
                          }`}
                        >
                          <AnimatePresence>
                            {rememberMe && (
                              <motion.span
                                initial={{ scale: 0 }}
                                animate={{ scale: 1 }}
                                exit={{ scale: 0 }}
                                transition={{
                                  type: 'spring',
                                  stiffness: 450,
                                  damping: 22,
                                }}
                              >
                                <Check size={11} strokeWidth={3} />
                              </motion.span>
                            )}
                          </AnimatePresence>
                        </span>
                        <span
                          className={
                            isDark ? 'text-slate-300' : 'text-slate-600'
                          }
                        >
                          Keep me signed in
                        </span>
                      </button>

                      <button
                        type="button"
                        onClick={() => {
                          setDirection(1);
                          setView('forgot');
                        }}
                        className={`font-medium transition-colors ${
                          isDark
                            ? 'text-cyan-400 hover:text-cyan-300'
                            : 'text-indigo-600 hover:text-indigo-500'
                        }`}
                      >
                        Forgot password?
                      </button>
                    </div>
                  )}

                  <div className="pt-1">
                    <SubmitMorphButton
                      status={submitStatus}
                      disabled={Boolean(socialLoading)}
                      idleLabel={
                        view === 'login' ? 'Sign In Securely' : 'Create Account'
                      }
                      loadingLabel={
                        view === 'login'
                          ? 'Authenticating...'
                          : 'Encrypting profile...'
                      }
                      successLabel={
                        view === 'login' ? 'Access Granted' : 'Profile Created'
                      }
                    />
                  </div>
                </form>

                {/* Divider */}
                <div className="relative flex items-center py-0.5">
                  <div
                    className={`h-px flex-1 ${
                      isDark ? 'bg-white/10' : 'bg-slate-900/10'
                    }`}
                  />
                  <span
                    className={`px-3 text-[11px] font-medium tracking-wider uppercase ${
                      isDark ? 'text-slate-500' : 'text-slate-400'
                    }`}
                  >
                    or continue with
                  </span>
                  <div
                    className={`h-px flex-1 ${
                      isDark ? 'bg-white/10' : 'bg-slate-900/10'
                    }`}
                  />
                </div>

                {/* Social Auth */}
                <SocialAuthButtons
                  onProviderClick={handleSocialLogin}
                  activeProvider={socialLoading}
                  disabled={submitStatus !== 'idle' || Boolean(socialLoading)}
                  isDark={isDark}
                />
              </motion.div>
            )}
          </AnimatePresence>
        </TiltGlassCard>
      </main>

      {/* Footer */}
      <footer
        className={`relative z-20 mx-auto flex w-full max-w-5xl flex-wrap items-center justify-between gap-2 text-[11px] ${
          isDark ? 'text-slate-500' : 'text-slate-500'
        }`}
      >
        <span>AetherID Authentication System</span>
        <span className="font-mono-tech">TLS 1.3 · WebAuthn Ready</span>
      </footer>
    </div>
  );
}
