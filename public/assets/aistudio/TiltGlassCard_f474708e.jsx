import { useRef } from 'react';
import {
  motion,
  useMotionTemplate,
  useMotionValue,
  useReducedMotion,
  useSpring,
  useTransform,
} from 'framer-motion';

/**
 * 3D perspective obsidian glass card with pointer-tracking spring tilt & specular spotlight glare.
 */
export default function TiltGlassCard({ children, isDark }) {
  const cardRef = useRef(null);
  const prefersReducedMotion = useReducedMotion();

  const mouseX = useMotionValue(0.5);
  const mouseY = useMotionValue(0.5);
  const spotlightX = useMotionValue(50);
  const spotlightY = useMotionValue(50);
  const glareOpacity = useMotionValue(0);

  const springConfig = { stiffness: 210, damping: 24, mass: 0.7 };
  const smoothX = useSpring(mouseX, springConfig);
  const smoothY = useSpring(mouseY, springConfig);
  const smoothGlare = useSpring(glareOpacity, { stiffness: 180, damping: 26 });

  const rotateX = useTransform(smoothY, [0, 1], [6.5, -6.5]);
  const rotateY = useTransform(smoothX, [0, 1], [-6.5, 6.5]);

  const glareBgDark = useMotionTemplate`radial-gradient(460px circle at ${spotlightX}% ${spotlightY}%, rgba(165, 180, 252, 0.16), rgba(34, 211, 238, 0.06) 38%, transparent 72%)`;
  const glareBgLight = useMotionTemplate`radial-gradient(460px circle at ${spotlightX}% ${spotlightY}%, rgba(255, 255, 255, 0.7), rgba(99, 102, 241, 0.08) 42%, transparent 72%)`;

  const handlePointerMove = (e) => {
    if (prefersReducedMotion || !cardRef.current) return;
    if (e.pointerType === 'touch') return;

    const rect = cardRef.current.getBoundingClientRect();
    const px = Math.min(Math.max((e.clientX - rect.left) / rect.width, 0), 1);
    const py = Math.min(Math.max((e.clientY - rect.top) / rect.height, 0), 1);

    mouseX.set(px);
    mouseY.set(py);
    spotlightX.set(px * 100);
    spotlightY.set(py * 100);
    glareOpacity.set(1);
  };

  const handlePointerLeave = () => {
    mouseX.set(0.5);
    mouseY.set(0.5);
    glareOpacity.set(0);
  };

  return (
    <div style={{ perspective: 1300 }} className="w-full max-w-[440px]">
      <motion.div
        ref={cardRef}
        onPointerMove={handlePointerMove}
        onPointerLeave={handlePointerLeave}
        initial={{ opacity: 0, y: 26, scale: 0.96 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        transition={{ duration: 0.65, ease: [0.22, 1, 0.36, 1] }}
        style={
          prefersReducedMotion
            ? undefined
            : {
                rotateX,
                rotateY,
                transformStyle: 'preserve-3d',
              }
        }
        className="border-beam relative rounded-3xl transition-shadow duration-500"
      >
        {/* Obsidian / Pearl glass shell */}
        <div
          className={`relative overflow-hidden rounded-3xl border backdrop-blur-2xl transition-colors duration-500 ${
            isDark
              ? 'border-white/[0.1] bg-[#0b101d]/75 shadow-[0_28px_80px_-20px_rgba(0,0,0,0.85),inset_0_1px_0_0_rgba(255,255,255,0.12)]'
              : 'border-slate-900/[0.08] bg-white/75 shadow-[0_28px_70px_-20px_rgba(30,41,59,0.2),inset_0_1px_0_0_rgba(255,255,255,0.9)]'
          }`}
        >
          {/* Dynamic specular glare layer */}
          <motion.div
            aria-hidden="true"
            style={{
              opacity: smoothGlare,
              background: isDark ? glareBgDark : glareBgLight,
            }}
            className="pointer-events-none absolute inset-0 z-10 rounded-3xl"
          />

          {/* Top subtle obsidian highlight strip */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-x-10 top-0 h-px bg-gradient-to-r from-transparent via-cyan-400/50 to-transparent"
          />

          <div className="relative z-20 p-6 sm:p-8">{children}</div>
        </div>
      </motion.div>
    </div>
  );
}
