import { useRef } from 'react';
import { ArrowRight, Layers, ShieldCheck, Zap } from 'lucide-react';
import { motion, useScroll, useSpring, useTransform } from 'motion/react';
import { formatPrice, Product } from '../api/catalog';

interface LaunchShowcaseProps {
  product: Product | null;
  onQuickView: (product: Product) => void;
  onAdd: (product: Product) => void;
}

export function LaunchShowcase({ product, onQuickView, onAdd }: LaunchShowcaseProps) {
  const sectionRef = useRef<HTMLElement>(null);
  const { scrollYProgress } = useScroll({
    target: sectionRef,
    offset: ['start start', 'end end']
  });

  const smooth = useSpring(scrollYProgress, { stiffness: 120, damping: 24, restDelta: 0.001 });

  // Scroll-scrubbed centerpiece transforms
  const imageScale = useTransform(smooth, [0, 0.45, 0.85, 1], [0.86, 1.08, 1.02, 0.95]);
  const imageRotate = useTransform(smooth, [0, 0.5, 1], [-4, 0, 3]);
  const imageY = useTransform(smooth, [0, 0.5, 1], [24, 0, -18]);
  const glowScale = useTransform(smooth, [0, 0.5, 1], [0.8, 1.25, 0.95]);
  const glowOpacity = useTransform(smooth, [0, 0.4, 0.85, 1], [0.35, 0.9, 0.75, 0.4]);

  // 3 scroll-scrubbed story chapters
  const ch1Opacity = useTransform(smooth, [0, 0.12, 0.3, 0.4], [1, 1, 1, 0.18]);
  const ch1X = useTransform(smooth, [0, 0.35], [0, -16]);

  const ch2Opacity = useTransform(smooth, [0.25, 0.4, 0.62, 0.74], [0.18, 1, 1, 0.18]);
  const ch2X = useTransform(smooth, [0.25, 0.5, 0.75], [22, 0, -14]);

  const ch3Opacity = useTransform(smooth, [0.6, 0.76, 1], [0.18, 1, 1]);
  const ch3X = useTransform(smooth, [0.6, 0.85], [22, 0]);

  // Floating spec callout pills
  const pillLeftX = useTransform(smooth, [0.1, 0.5, 0.9], [-28, 0, -16]);
  const pillRightX = useTransform(smooth, [0.1, 0.5, 0.9], [28, 0, 16]);

  const showcaseImage = product?.imageUrl || '/images/products/headphones.jpg';
  const showcaseTitle = product?.name || 'Studio Reference Headphones';
  const showcasePrice = product ? formatPrice(product.priceAmount, product.currency) : 'EGP 5,400.00';

  return (
    <section ref={sectionRef} className="launch-section" aria-label="Flagship product launch">
      <div className="launch-sticky">
        <div className="container launch-grid">
          <div className="launch-story">
            <span className="launch-kicker">FLAGSHIP LAUNCH FILM · SCROLL TO SCRUB</span>
            <h2 className="launch-heading">
              Silence, tuned to <span className="hero-title-accent">every detail.</span>
            </h2>

            <div className="launch-chapters">
              <motion.div className="launch-chapter" style={{ opacity: ch1Opacity, x: ch1X }}>
                <div className="chapter-num">
                  <Layers size={15} aria-hidden="true" />
                  <span>01 · ACOUSTIC CRAFT</span>
                </div>
                <h3>Open-back 50mm planar architecture</h3>
                <p>Milled gunmetal frame with breathable velour acoustics engineered for zero fatigue.</p>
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

            {product && (
              <div className="launch-actions">
                <motion.button
                  type="button"
                  className="btn-primary"
                  whileHover={{ scale: 1.02 }}
                  whileTap={{ scale: 0.96 }}
                  disabled={product.availabilityStatus === 'OUT_OF_STOCK'}
                  onClick={() => onAdd(product)}
                >
                  <span>Reserve Now · {showcasePrice}</span>
                  <ArrowRight size={16} aria-hidden="true" />
                </motion.button>
                <button
                  type="button"
                  className="btn-secondary"
                  onClick={() => onQuickView(product)}
                >
                  Specs &amp; Quick View
                </button>
              </div>
            )}
          </div>

          <div className="launch-stage">
            <motion.div
              className="launch-aura"
              style={{ scale: glowScale, opacity: glowOpacity }}
              aria-hidden="true"
            />
            <motion.div
              className="launch-frame"
              style={{ scale: imageScale, rotate: imageRotate, y: imageY }}
            >
              <img src={showcaseImage} alt={showcaseTitle} />

              <motion.div className="spec-pill spec-pill-left" style={{ x: pillLeftX }}>
                <span className="spec-pill-label">DRIVERS</span>
                <strong>50mm Planar</strong>
              </motion.div>

              <motion.div className="spec-pill spec-pill-right" style={{ x: pillRightX }}>
                <span className="spec-pill-label">STOCK</span>
                <strong>
                  {product?.availabilityStatus === 'IN_STOCK'
                    ? `${product.availableQty ?? 0} Available`
                    : 'Live Sync'}
                </strong>
              </motion.div>
            </motion.div>
          </div>
        </div>
      </div>
    </section>
  );
}
