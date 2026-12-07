import { useEffect, useRef } from 'react';

const DARK_ORBS = [
  { x: 0.2, y: 0.25, r: 0.44, color: [79, 70, 229], alpha: 0.28, speed: 0.35, phase: 0 },
  { x: 0.82, y: 0.22, r: 0.38, color: [6, 182, 212], alpha: 0.22, speed: 0.28, phase: 2.1 },
  { x: 0.65, y: 0.82, r: 0.46, color: [147, 51, 234], alpha: 0.24, speed: 0.31, phase: 4.2 },
  { x: 0.25, y: 0.8, r: 0.34, color: [59, 130, 246], alpha: 0.16, speed: 0.24, phase: 1.4 },
];

const LIGHT_ORBS = [
  { x: 0.2, y: 0.25, r: 0.45, color: [99, 102, 241], alpha: 0.16, speed: 0.35, phase: 0 },
  { x: 0.82, y: 0.22, r: 0.4, color: [14, 165, 233], alpha: 0.15, speed: 0.28, phase: 2.1 },
  { x: 0.65, y: 0.82, r: 0.46, color: [168, 85, 247], alpha: 0.13, speed: 0.31, phase: 4.2 },
  { x: 0.25, y: 0.8, r: 0.35, color: [56, 189, 248], alpha: 0.12, speed: 0.24, phase: 1.4 },
];

/**
 * Interactive fluid mesh & particle canvas that tracks the pointer and adapts to theme.
 */
export default function ShaderMeshCanvas({ isDark }) {
  const canvasRef = useRef(null);
  const themeRef = useRef(isDark);

  useEffect(() => {
    themeRef.current = isDark;
  }, [isDark]);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;

    const ctx = canvas.getContext('2d', { alpha: true });
    if (!ctx) return;

    const prefersReducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    let width = window.innerWidth;
    let height = window.innerHeight;
    let dpr = Math.min(window.devicePixelRatio || 1, 2);

    const pointer = {
      targetX: width * 0.5,
      targetY: height * 0.45,
      x: width * 0.5,
      y: height * 0.45,
      active: false,
    };

    const particleCount = width < 768 ? 28 : 48;
    const particles = Array.from({ length: particleCount }, (_, idx) => ({
      x: Math.random() * width,
      y: Math.random() * height,
      vx: (Math.random() - 0.5) * 0.35,
      vy: (Math.random() - 0.5) * 0.35,
      size: 1 + Math.random() * 1.8,
      pulse: idx * 0.4,
    }));

    const resize = () => {
      width = window.innerWidth;
      height = window.innerHeight;
      dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.floor(width * dpr);
      canvas.height = Math.floor(height * dpr);
      canvas.style.width = `${width}px`;
      canvas.style.height = `${height}px`;
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };

    resize();

    const handlePointerMove = (e) => {
      pointer.targetX = e.clientX;
      pointer.targetY = e.clientY;
      pointer.active = true;
    };

    const handlePointerLeave = () => {
      pointer.active = false;
      pointer.targetX = width * 0.5;
      pointer.targetY = height * 0.45;
    };

    window.addEventListener('resize', resize);
    window.addEventListener('pointermove', handlePointerMove, { passive: true });
    window.addEventListener('pointerleave', handlePointerLeave);

    let rafId = 0;
    const startTime = performance.now();

    const render = (now) => {
      const elapsed = (now - startTime) * 0.001;
      const dark = themeRef.current;

      // Smooth pointer interpolation
      pointer.x += (pointer.targetX - pointer.x) * 0.06;
      pointer.y += (pointer.targetY - pointer.y) * 0.06;

      ctx.clearRect(0, 0, width, height);

      // Subtle architectural dot/grid texture
      const gridSpacing = 44;
      ctx.fillStyle = dark ? 'rgba(148, 163, 184, 0.07)' : 'rgba(71, 85, 105, 0.06)';
      for (let gx = (width % gridSpacing) * 0.5; gx < width; gx += gridSpacing) {
        for (let gy = (height % gridSpacing) * 0.5; gy < height; gy += gridSpacing) {
          ctx.fillRect(gx, gy, 1.2, 1.2);
        }
      }

      // Fluid animated gradient mesh orbs
      const orbs = dark ? DARK_ORBS : LIGHT_ORBS;
      const minDim = Math.max(width, height);

      ctx.save();
      ctx.globalCompositeOperation = dark ? 'screen' : 'multiply';

      for (const orb of orbs) {
        const t = prefersReducedMotion ? 0 : elapsed * orb.speed + orb.phase;
        const offsetX = Math.sin(t) * width * 0.07;
        const offsetY = Math.cos(t * 0.85) * height * 0.07;
        const pointerShiftX = (pointer.x - width * 0.5) * 0.04;
        const pointerShiftY = (pointer.y - height * 0.5) * 0.04;

        const cx = orb.x * width + offsetX + pointerShiftX;
        const cy = orb.y * height + offsetY + pointerShiftY;
        const radius = orb.r * minDim;

        const grad = ctx.createRadialGradient(cx, cy, 0, cx, cy, radius);
        const [r, g, b] = orb.color;
        grad.addColorStop(0, `rgba(${r}, ${g}, ${b}, ${orb.alpha})`);
        grad.addColorStop(0.5, `rgba(${r}, ${g}, ${b}, ${orb.alpha * 0.4})`);
        grad.addColorStop(1, `rgba(${r}, ${g}, ${b}, 0)`);

        ctx.fillStyle = grad;
        ctx.beginPath();
        ctx.arc(cx, cy, radius, 0, Math.PI * 2);
        ctx.fill();
      }

      // Interactive pointer aura
      const auraRadius = Math.min(width, height) * 0.32;
      const auraGrad = ctx.createRadialGradient(
        pointer.x,
        pointer.y,
        0,
        pointer.x,
        pointer.y,
        auraRadius
      );
      if (dark) {
        auraGrad.addColorStop(0, 'rgba(34, 211, 238, 0.14)');
        auraGrad.addColorStop(0.45, 'rgba(99, 102, 241, 0.07)');
        auraGrad.addColorStop(1, 'rgba(0, 0, 0, 0)');
      } else {
        auraGrad.addColorStop(0, 'rgba(79, 70, 229, 0.09)');
        auraGrad.addColorStop(0.5, 'rgba(14, 165, 233, 0.04)');
        auraGrad.addColorStop(1, 'rgba(255, 255, 255, 0)');
      }
      ctx.fillStyle = auraGrad;
      ctx.beginPath();
      ctx.arc(pointer.x, pointer.y, auraRadius, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();

      // Floating luminous particles + subtle proximity links
      const linkDist = 115;
      for (let i = 0; i < particles.length; i++) {
        const p = particles[i];
        if (!prefersReducedMotion) {
          p.x += p.vx;
          p.y += p.vy;

          // Subtle magnetic drift near cursor
          const dx = pointer.x - p.x;
          const dy = pointer.y - p.y;
          const dist = Math.hypot(dx, dy);
          if (pointer.active && dist < 180 && dist > 1) {
            p.x += (dx / dist) * 0.22;
            p.y += (dy / dist) * 0.22;
          }

          if (p.x < 0) p.x = width;
          if (p.x > width) p.x = 0;
          if (p.y < 0) p.y = height;
          if (p.y > height) p.y = 0;
        }

        const twinkle = 0.35 + 0.45 * Math.sin(elapsed * 1.6 + p.pulse);
        ctx.fillStyle = dark
          ? `rgba(199, 210, 254, ${twinkle * 0.55})`
          : `rgba(79, 70, 229, ${twinkle * 0.28})`;
        ctx.beginPath();
        ctx.arc(p.x, p.y, p.size, 0, Math.PI * 2);
        ctx.fill();

        for (let j = i + 1; j < particles.length; j++) {
          const q = particles[j];
          const d = Math.hypot(p.x - q.x, p.y - q.y);
          if (d < linkDist) {
            const lineAlpha = (1 - d / linkDist) * (dark ? 0.14 : 0.08);
            ctx.strokeStyle = dark
              ? `rgba(129, 140, 248, ${lineAlpha})`
              : `rgba(99, 102, 241, ${lineAlpha})`;
            ctx.lineWidth = 0.8;
            ctx.beginPath();
            ctx.moveTo(p.x, p.y);
            ctx.lineTo(q.x, q.y);
            ctx.stroke();
          }
        }
      }

      if (!prefersReducedMotion) {
        rafId = requestAnimationFrame(render);
      }
    };

    rafId = requestAnimationFrame(render);

    return () => {
      cancelAnimationFrame(rafId);
      window.removeEventListener('resize', resize);
      window.removeEventListener('pointermove', handlePointerMove);
      window.removeEventListener('pointerleave', handlePointerLeave);
    };
  }, []);

  return (
    <>
      <canvas
        ref={canvasRef}
        aria-hidden="true"
        className="pointer-events-none fixed inset-0 z-0"
      />
      <div
        aria-hidden="true"
        className="noise-overlay pointer-events-none fixed inset-0 z-0"
      />
    </>
  );
}
