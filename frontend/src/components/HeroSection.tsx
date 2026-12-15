import { useRef } from 'react';
import { ArrowRight, ShieldCheck } from 'lucide-react';
import { motion, useMotionValue, useScroll, useSpring, useTransform } from 'motion/react';

interface HeroSectionProps {
  isAdmin?: boolean;
  onActionNotice: (target: string) => void;
}

export function HeroSection({ isAdmin = false, onActionNotice }: HeroSectionProps) {
  const heroSectionRef = useRef<HTMLElement>(null);
  const stageRef = useRef<HTMLDivElement>(null);

  const { scrollYProgress } = useScroll({
    target: heroSectionRef,
    offset: ['start start', 'end start']
  });
  const smoothScroll = useSpring(scrollYProgress, { stiffness: 140, damping: 24, restDelta: 0.001 });

  // AirPods Pro-inspired scroll zoom & spatial exit depth
  const heroArtScale = useTransform(smoothScroll, [0, 0.85], [1, 1.18]);
  const heroArtY = useTransform(smoothScroll, [0, 0.85], [0, -26]);
  const heroAuraScale = useTransform(smoothScroll, [0, 0.85], [1, 1.28]);
  const heroCopyY = useTransform(smoothScroll, [0, 0.75], [0, -24]);
  const heroCopyOpacity = useTransform(smoothScroll, [0, 0.65], [1, 0.14]);

  const mouseX = useMotionValue(0);
  const mouseY = useMotionValue(0);
  const rotateX = useSpring(useTransform(mouseY, [-0.5, 0.5], [5, -5]), { stiffness: 180, damping: 24 });
  const rotateY = useSpring(useTransform(mouseX, [-0.5, 0.5], [-6, 6]), { stiffness: 180, damping: 24 });

  const handleMouseMove = (e: React.MouseEvent<HTMLDivElement>) => {
    const rect = stageRef.current?.getBoundingClientRect();
    if (!rect) return;
    mouseX.set((e.clientX - rect.left) / rect.width - 0.5);
    mouseY.set((e.clientY - rect.top) / rect.height - 0.5);
  };

  const handleMouseLeave = () => {
    mouseX.set(0);
    mouseY.set(0);
  };

  return (
    <section ref={heroSectionRef} id="top" className="hero">
      <div className="container">
        <div
          ref={stageRef}
          className="hero-banner"
          onMouseMove={handleMouseMove}
          onMouseLeave={handleMouseLeave}
        >
          <div className="hero-glow" aria-hidden="true" />
          <div className="hero-glow hero-glow-secondary" aria-hidden="true" />

          <div className="hero-grid">
            <motion.div
              className="hero-copy"
              style={{ y: heroCopyY, opacity: heroCopyOpacity }}
            >
              <h1 className="hero-title">
                <span className="reveal-mask">
                  <motion.span
                    className="reveal-line"
                    initial={{ y: '110%' }}
                    animate={{ y: '0%' }}
                    transition={{ duration: 0.6, delay: 0.04, ease: [0.16, 1, 0.3, 1] }}
                  >
                    Next-Gen Electronics
                  </motion.span>
                </span>
              </h1>

              <motion.p
                className="hero-subtitle"
                initial={{ opacity: 0, y: 14 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ duration: 0.5, delay: 0.16, ease: [0.22, 1, 0.36, 1] }}
              >
                Mechanical keyboards, planar audio, and desk hardware backed by live stock and instant EGP checkout.
              </motion.p>

              <motion.div
                className="hero-ctas"
                initial={{ opacity: 0, y: 16 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ duration: 0.5, delay: 0.24, ease: [0.22, 1, 0.36, 1] }}
              >
                <motion.a
                  href="#catalog"
                  className="btn-primary"
                  whileHover={{ y: -2, scale: 1.02 }}
                  whileTap={{ scale: 0.97 }}
                >
                  <span>Shop Now</span>
                  <ArrowRight size={17} aria-hidden="true" />
                </motion.a>

                {isAdmin && (
                  <motion.button
                    type="button"
                    className="btn-secondary hero-secondary-btn"
                    whileHover={{ y: -2 }}
                    whileTap={{ scale: 0.97 }}
                    onClick={() => onActionNotice('admin')}
                  >
                    <ShieldCheck size={17} aria-hidden="true" />
                    <span>Manage Store</span>
                  </motion.button>
                )}
              </motion.div>
            </motion.div>

            <motion.div
              className="hero-art-stage"
              style={{ perspective: 900, scale: heroArtScale, y: heroArtY }}
              initial={{ opacity: 0, scale: 0.94 }}
              animate={{ opacity: 1, scale: 1 }}
              transition={{ duration: 0.65, delay: 0.1, ease: [0.22, 1, 0.36, 1] }}
            >
              <motion.div
                className="hero-art-aura"
                style={{ scale: heroAuraScale }}
                aria-hidden="true"
              />
              <span className="hero-acoustic-ring" aria-hidden="true" />
              <span className="hero-acoustic-ring hero-acoustic-ring--outer" aria-hidden="true" />
              <motion.div
                className="hero-art-wrap"
                style={{ rotateX, rotateY, transformStyle: 'preserve-3d' }}
                animate={{ y: [0, -7, 0] }}
                transition={{ duration: 6, repeat: Infinity, ease: 'easeInOut' }}
              >
                <img
                  src="/images/products/headphones.jpg"
                  alt="Flagship planar studio headphones"
                  className="hero-art-img"
                />
              </motion.div>
            </motion.div>
          </div>
        </div>
      </div>
    </section>
  );
}
