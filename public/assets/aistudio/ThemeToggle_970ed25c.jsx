import { motion } from 'framer-motion';
import { Moon, Sun } from 'lucide-react';

/**
 * Animated pill toggle that morphs between Obsidian Dark and Pearl Light themes.
 */
export default function ThemeToggle({ isDark, onToggle }) {
  return (
    <motion.button
      type="button"
      onClick={onToggle}
      whileHover={{ scale: 1.03 }}
      whileTap={{ scale: 0.96 }}
      aria-label={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
      className={`group relative flex h-10 w-[76px] items-center rounded-full border p-1 backdrop-blur-xl transition-colors duration-300 focus:outline-none focus-visible:ring-2 focus-visible:ring-cyan-400 ${
        isDark
          ? 'border-white/15 bg-slate-900/75 shadow-lg shadow-black/40'
          : 'border-slate-900/10 bg-white/80 shadow-lg shadow-slate-900/10'
      }`}
    >
      {/* Background celestial icons */}
      <span className="flex w-full items-center justify-between px-1.5 text-slate-400">
        <Sun
          size={14}
          className={`transition-opacity duration-300 ${
            isDark ? 'opacity-45' : 'opacity-0'
          }`}
        />
        <Moon
          size={14}
          className={`transition-opacity duration-300 ${
            isDark ? 'opacity-0' : 'opacity-45'
          }`}
        />
      </span>

      {/* Spring sliding thumb */}
      <motion.span
        layout
        transition={{ type: 'spring', stiffness: 420, damping: 28 }}
        className={`absolute flex h-8 w-8 items-center justify-center rounded-full shadow-md ${
          isDark
            ? 'right-1 bg-gradient-to-br from-indigo-500 to-cyan-500 text-white shadow-indigo-500/40'
            : 'left-1 bg-gradient-to-br from-amber-400 to-orange-500 text-white shadow-amber-500/35'
        }`}
      >
        <motion.span
          key={isDark ? 'moon' : 'sun'}
          initial={{ rotate: -90, scale: 0.5, opacity: 0 }}
          animate={{ rotate: 0, scale: 1, opacity: 1 }}
          exit={{ rotate: 90, scale: 0.5, opacity: 0 }}
          transition={{ duration: 0.25 }}
        >
          {isDark ? <Moon size={15} /> : <Sun size={15} />}
        </motion.span>
      </motion.span>
    </motion.button>
  );
}
