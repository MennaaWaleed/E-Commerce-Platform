import { useEffect, useMemo, useRef, useState } from 'react';
import { Headphones, Keyboard, Layers, Monitor, ShieldCheck, Zap } from 'lucide-react';
import { AnimatePresence, motion, useMotionValueEvent, useScroll, useSpring, useTransform } from 'motion/react';
import { Product } from '../api/catalog';

type ShowcaseCategory = 'keyboards' | 'audio' | 'workspace';

interface LaunchShowcaseProps {
  products: Product[];
}

interface ShowcaseConfig {
  id: ShowcaseCategory;
  label: string;
  caption: string;
  badgeLabel: string;
  badgeValue: string;
  fallbackImage: string;
  fallbackTitle: string;
  matchCategory: string;
  preferredSku: string;
}

const SHOWCASE_MODES: ShowcaseConfig[] = [
  {
    id: 'keyboards',
    label: 'Keyboards',
    caption: 'CNC gasket-mounted typing precision with hot-swap tactile switches.',
    badgeLabel: 'BUILD',
    badgeValue: 'CNC Gasket 75%',
    fallbackImage: '/images/products/keyboard.jpg',
    fallbackTitle: 'Kinetic 75% Gasket Keyboard',
    matchCategory: 'Keyboards',
    preferredSku: 'KBD-75-PRO'
  },
  {
    id: 'audio',
    label: 'Studio Audio',
    caption: 'Open-back 50mm planar drivers engineered for studio clarity and spatial depth.',
    badgeLabel: 'DRIVERS',
    badgeValue: '50mm Planar',
    fallbackImage: '/images/products/headphones.jpg',
    fallbackTitle: 'Studio Reference Headphones',
    matchCategory: 'Audio',
    preferredSku: 'AUD-MON-50'
  },
  {
    id: 'workspace',
    label: 'Desk Tech',
    caption: 'Glare-free workspace illumination and milled USB-C essentials for focus.',
    badgeLabel: 'FINISH',
    badgeValue: 'Milled Aluminum',
    fallbackImage: '/images/products/lightbar.jpg',
    fallbackTitle: 'Asymmetric Monitor Light Bar',
    matchCategory: 'Workspace',
    preferredSku: 'WRK-LMP-01'
  }
];

export function LaunchShowcase({ products }: LaunchShowcaseProps) {
  const sectionRef = useRef<HTMLElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const scrollRatioRef = useRef(0);

  const [activeCategory, setActiveCategory] = useState<ShowcaseCategory>('keyboards');
  const activeCategoryRef = useRef<ShowcaseCategory>('keyboards');
  activeCategoryRef.current = activeCategory;

  const { scrollYProgress } = useScroll({
    target: sectionRef,
    offset: ['start start', 'end end']
  });

  const smooth = useSpring(scrollYProgress, { stiffness: 120, damping: 24, restDelta: 0.001 });

  useMotionValueEvent(smooth, 'change', (latest) => {
    scrollRatioRef.current = latest;
  });

  // Apple-style scroll-scrubbed camera zoom & framing beats
  const imageScale = useTransform(smooth, [0, 0.34, 0.68, 1], [0.89, 1.1, 1.16, 1.0]);
  const imageRotate = useTransform(smooth, [0, 0.35, 0.72, 1], [-3.5, 1.2, -1.5, 0]);
  const imageY = useTransform(smooth, [0, 0.5, 1], [24, -6, 0]);
  const glowScale = useTransform(smooth, [0, 0.48, 1], [0.84, 1.3, 1.02]);
  const glowOpacity = useTransform(smooth, [0, 0.35, 0.85, 1], [0.36, 0.95, 0.8, 0.45]);

  const ch1Opacity = useTransform(smooth, [0, 0.12, 0.3, 0.4], [1, 1, 1, 0.2]);
  const ch1X = useTransform(smooth, [0, 0.36], [0, -14]);

  const ch2Opacity = useTransform(smooth, [0.24, 0.38, 0.62, 0.74], [0.2, 1, 1, 0.2]);
  const ch2X = useTransform(smooth, [0.24, 0.5, 0.74], [20, 0, -12]);

  const ch3Opacity = useTransform(smooth, [0.58, 0.74, 1], [0.2, 1, 1]);
  const ch3X = useTransform(smooth, [0.58, 0.86], [20, 0]);

  const pillLeftX = useTransform(smooth, [0.08, 0.5, 0.92], [-24, 0, -12]);
  const pillRightX = useTransform(smooth, [0.08, 0.5, 0.92], [24, 0, 12]);

  // Real-time 60fps canvas field reacting to active hardware category & scroll depth
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    let rafId = 0;
    let phase = 0;

    const resize = () => {
      const host = canvas.parentElement ?? canvas;
      const rect = host.getBoundingClientRect();
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.max(1, Math.floor(rect.width * dpr));
      canvas.height = Math.max(1, Math.floor(rect.height * dpr));
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };

    resize();
    const observer = typeof ResizeObserver !== 'undefined' ? new ResizeObserver(resize) : null;
    if (observer && canvas.parentElement) {
      observer.observe(canvas.parentElement);
    }
    window.addEventListener('resize', resize);

    const drawFrame = () => {
      const width = canvas.clientWidth;
      const height = canvas.clientHeight;
      if (width === 0 || height === 0) return;

      ctx.clearRect(0, 0, width, height);
      const cx = width / 2;
      const cy = height / 2;
      const baseR = Math.min(width, height) * 0.28;
      const progress = scrollRatioRef.current;
      const mode = activeCategoryRef.current;

      const rings = mode === 'workspace' ? 6 : mode === 'keyboards' ? 4 : 5;
      const speed = mode === 'keyboards' ? 0.02 : mode === 'audio' ? 0.026 : 0.018;
      phase += reducedMotion ? 0 : speed * (1 + progress * 0.8);

      for (let i = 0; i < rings; i++) {
        const offset = (i / rings + phase * 0.14) % 1;
        const radius = baseR + offset * Math.min(width, height) * 0.22;
        const alpha = (1 - offset) * (mode === 'keyboards' ? 0.5 : 0.48);

        ctx.beginPath();
        const segments = mode === 'keyboards' ? 6 : 96;
        for (let s = 0; s <= segments; s++) {
          const theta = (s / segments) * Math.PI * 2 + (mode === 'keyboards' ? phase * 0.35 : 0);
          const waveAmp =
            mode === 'keyboards'
              ? Math.cos(theta * 3) * (3 + progress * 4)
              : mode === 'audio'
              ? Math.sin(theta * 5 + phase * 2.2) * (4.5 + progress * 5.5)
              : Math.sin(theta * 2 - phase * 1.6) * (5 + progress * 5);
          const r = radius + waveAmp;
          const px = cx + Math.cos(theta) * r;
          const py = cy + Math.sin(theta) * r;
          if (s === 0) ctx.moveTo(px, py);
          else ctx.lineTo(px, py);
        }
        ctx.closePath();
        ctx.strokeStyle =
          i % 2 === 0
            ? `rgba(251, 191, 36, ${alpha.toFixed(3)})`
            : `rgba(249, 115, 22, ${(alpha * 0.88).toFixed(3)})`;
        ctx.lineWidth = i === 0 ? 1.8 : 1.25;
        ctx.stroke();
      }
    };

    const tick = () => {
      drawFrame();
      if (!reducedMotion) {
        rafId = window.requestAnimationFrame(tick);
      }
    };

    tick();

    return () => {
      observer?.disconnect();
      window.removeEventListener('resize', resize);
      if (rafId) window.cancelAnimationFrame(rafId);
    };
  }, []);

  const activeConfig = SHOWCASE_MODES.find((m) => m.id === activeCategory) ?? SHOWCASE_MODES[0];

  const matchedProduct = useMemo(() => {
    return (
      products.find((p) => p.sku === activeConfig.preferredSku) ??
      products.find((p) => p.categoryName.toLowerCase() === activeConfig.matchCategory.toLowerCase()) ??
      null
    );
  }, [products, activeConfig]);

  const showcaseImage = matchedProduct?.imageUrl || activeConfig.fallbackImage;
  const showcaseTitle = matchedProduct?.name || activeConfig.fallbackTitle;

  const renderModeIcon = (id: ShowcaseCategory) => {
    if (id === 'keyboards') return <Keyboard size={14} aria-hidden="true" />;
    if (id === 'audio') return <Headphones size={14} aria-hidden="true" />;
    return <Monitor size={14} aria-hidden="true" />;
  };

  return (
    <section ref={sectionRef} className="launch-section" aria-label="Electronics hardware showcase">
      <div className="launch-sticky">
        <div className="container launch-grid">
          <div className="launch-story">
            <span className="launch-kicker">ENGINEERED HARDWARE · SCROLL TO EXPLORE</span>
            <h2 className="launch-heading">
              Crafted gear across <span className="hero-title-accent">every setup.</span>
            </h2>

            <div className="audio-mode-panel">
              <div className="audio-mode-tabs" role="tablist" aria-label="Electronics lineup">
                {SHOWCASE_MODES.map((m) => {
                  const active = m.id === activeCategory;
                  return (
                    <button
                      key={m.id}
                      type="button"
                      role="tab"
                      aria-selected={active}
                      className="audio-mode-tab"
                      data-active={active}
                      onClick={() => setActiveCategory(m.id)}
                    >
                      {active && (
                        <motion.span
                          layoutId="hardware-showcase-pill"
                          className="audio-mode-pill-bg"
                          transition={{ type: 'spring', stiffness: 420, damping: 30 }}
                        />
                      )}
                      {renderModeIcon(m.id)}
                      <span>{m.label}</span>
                    </button>
                  );
                })}
              </div>
              <p className="audio-mode-caption">{activeConfig.caption}</p>
            </div>

            <div className="launch-chapters-wrap">
              <div className="launch-track-rail" aria-hidden="true">
                <motion.div className="launch-track-fill" style={{ scaleY: smooth }} />
              </div>

              <div className="launch-chapters">
                <motion.div className="launch-chapter" style={{ opacity: ch1Opacity, x: ch1X }}>
                  <div className="chapter-num">
                    <Layers size={15} aria-hidden="true" />
                    <span>01 · HARDWARE CRAFT</span>
                  </div>
                  <h3>{showcaseTitle}</h3>
                  <p>
                    {matchedProduct?.description ||
                      'Anodized aluminum builds and precision internals tuned for daily reliability.'}
                  </p>
                </motion.div>

                <motion.div className="launch-chapter" style={{ opacity: ch2Opacity, x: ch2X }}>
                  <div className="chapter-num">
                    <ShieldCheck size={15} aria-hidden="true" />
                    <span>02 · ATOMIC INVENTORY</span>
                  </div>
                  <h3>Real-time reservation lock</h3>
                  <p>Pessimistic row locking guarantees the exact unit count shown is yours on checkout.</p>
                </motion.div>

                <motion.div className="launch-chapter" style={{ opacity: ch3Opacity, x: ch3X }}>
                  <div className="chapter-num">
                    <Zap size={15} aria-hidden="true" />
                    <span>03 · INSTANT DISPATCH</span>
                  </div>
                  <h3>Cash on Delivery across Egypt</h3>
                  <p>Confirmed in milliseconds with idempotent checkout and automated order updates.</p>
                </motion.div>
              </div>
            </div>
          </div>

          <div className="launch-stage">
            <canvas ref={canvasRef} className="launch-canvas" aria-hidden="true" />
            <motion.div
              className="launch-aura"
              style={{ scale: glowScale, opacity: glowOpacity }}
              aria-hidden="true"
            />
            <div className="launch-frame-outer">
              <motion.div
                className="launch-frame"
                style={{ scale: imageScale, rotate: imageRotate, y: imageY }}
              >
                <AnimatePresence mode="wait">
                  <motion.img
                    key={showcaseImage}
                    src={showcaseImage}
                    alt={showcaseTitle}
                    initial={{ opacity: 0, scale: 0.96 }}
                    animate={{ opacity: 1, scale: 1 }}
                    exit={{ opacity: 0, scale: 1.03 }}
                    transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
                  />
                </AnimatePresence>

                <motion.div className="spec-pill spec-pill-left" style={{ x: pillLeftX }}>
                  <span className="spec-pill-label">{activeConfig.badgeLabel}</span>
                  <strong>{activeConfig.badgeValue}</strong>
                </motion.div>

                <motion.div className="spec-pill spec-pill-right" style={{ x: pillRightX }}>
                  <span className="spec-pill-label">STOCK</span>
                  <strong>
                    {matchedProduct?.availabilityStatus === 'IN_STOCK'
                      ? `${matchedProduct.availableQty ?? 0} Available`
                      : matchedProduct?.availabilityStatus === 'OUT_OF_STOCK'
                      ? 'Out of Stock'
                      : 'Live Sync'}
                  </strong>
                </motion.div>
              </motion.div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
