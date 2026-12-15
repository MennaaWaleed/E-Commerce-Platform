import { useRef } from 'react';
import { ArrowDownRight, PackageCheck, ShieldCheck } from 'lucide-react';
import { motion, useMotionValue, useSpring, useTransform } from 'motion/react';
import { formatPrice, Product } from '../api/catalog';

interface HeroSectionProps {
  featuredProduct: Product | null;
  totalCatalogCount: number;
  onQuickView: (product: Product) => void;
  onActionNotice: (message: string) => void;
}

export function HeroSection({
  featuredProduct,
  totalCatalogCount,
  onQuickView,
  onActionNotice
}: HeroSectionProps) {
  const cardRef = useRef<HTMLDivElement>(null);
  const mouseX = useMotionValue(0);
  const mouseY = useMotionValue(0);
  const rotateX = useSpring(useTransform(mouseY, [-0.5, 0.5], [7, -7]), { stiffness: 220, damping: 24 });
  const rotateY = useSpring(useTransform(mouseX, [-0.5, 0.5], [-8, 8]), { stiffness: 220, damping: 24 });

  const handleMouseMove = (e: React.MouseEvent<HTMLDivElement>) => {
    const rect = cardRef.current?.getBoundingClientRect();
    if (!rect) return;
    mouseX.set((e.clientX - rect.left) / rect.width - 0.5);
    mouseY.set((e.clientY - rect.top) / rect.height - 0.5);
  };

  const handleMouseLeave = () => {
    mouseX.set(0);
    mouseY.set(0);
  };

  return (
    <section id="top" className="hero">
      <div className="hero-glow" aria-hidden="true" />
      <div className="container hero-grid">
        <div>
          <motion.div
            className="hero-eyebrow"
            initial={{ opacity: 0, y: 14 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
          >
            <span className="live-dot" aria-hidden="true" />
            <span>Live Microservices Storefront · EGP Checkout</span>
          </motion.div>

          <h1 className="hero-title">
            <span className="reveal-mask">
              <motion.span
                className="reveal-line"
                initial={{ y: '110%' }}
                animate={{ y: '0%' }}
                transition={{ duration: 0.65, delay: 0.05, ease: [0.16, 1, 0.3, 1] }}
              >
                Precision gear,
              </motion.span>
            </span>
            <span className="reveal-mask">
              <motion.span
                className="reveal-line hero-title-accent"
                initial={{ y: '110%' }}
                animate={{ y: '0%' }}
                transition={{ duration: 0.65, delay: 0.14, ease: [0.16, 1, 0.3, 1] }}
              >
                real-time stock,
              </motion.span>
            </span>
            <span className="reveal-mask">
              <motion.span
                className="reveal-line"
                initial={{ y: '110%' }}
                animate={{ y: '0%' }}
                transition={{ duration: 0.65, delay: 0.23, ease: [0.16, 1, 0.3, 1] }}
              >
                zero guesswork.
              </motion.span>
            </span>
          </h1>

          <motion.p
            className="hero-subtitle"
            initial={{ opacity: 0, y: 18 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.55, delay: 0.32, ease: [0.22, 1, 0.36, 1] }}
          >
            Curated desk tech, studio audio, and everyday essentials backed by atomic inventory locking
            and instant Cash-on-Delivery confirmation.
          </motion.p>

          <motion.div
            className="hero-ctas"
            initial={{ opacity: 0, y: 18 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5, delay: 0.4, ease: [0.22, 1, 0.36, 1] }}
          >
            <motion.a
              href="#catalog"
              className="btn-primary"
              whileHover={{ y: -2, scale: 1.02 }}
              whileTap={{ scale: 0.97 }}
            >
              <span>Explore Collection</span>
              <ArrowDownRight size={18} aria-hidden="true" />
            </motion.a>

            <motion.button
              type="button"
              className="btn-secondary"
              whileHover={{ y: -2 }}
              whileTap={{ scale: 0.97 }}
              onClick={() => onActionNotice('Order tracking & Admin workspace will be connected in the next pages.')}
            >
              <ShieldCheck size={17} aria-hidden="true" />
              <span>Track Orders</span>
            </motion.button>
          </motion.div>

          <motion.div
            className="hero-metrics"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ duration: 0.6, delay: 0.48 }}
          >
            <div>
              <div className="metric-value tabular-nums">{totalCatalogCount}</div>
              <div className="metric-label">Live catalog products</div>
            </div>
            <div>
              <div className="metric-value">0 Oversell</div>
              <div className="metric-label">Atomic DB reservations</div>
            </div>
            <div>
              <div className="metric-value">COD · EGP</div>
              <div className="metric-label">Instant order confirmation</div>
            </div>
          </motion.div>
        </div>

        <motion.div
          style={{ perspective: 1000 }}
          initial={{ opacity: 0, y: 28, scale: 0.96 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          transition={{ duration: 0.7, delay: 0.16, ease: [0.22, 1, 0.36, 1] }}
        >
          <motion.div
            ref={cardRef}
            className="spotlight-card"
            style={{ rotateX, rotateY, transformStyle: 'preserve-3d' }}
            onMouseMove={handleMouseMove}
            onMouseLeave={handleMouseLeave}
          >
            <div className="spotlight-grid-pattern" aria-hidden="true" />
            <div className="spotlight-content">
              <div className="spotlight-header">
                <span>FEATURED DROP</span>
                <span className="spotlight-tag">
                  {featuredProduct?.availabilityStatus === 'IN_STOCK'
                    ? `${featuredProduct.availableQty ?? 0} in stock`
                    : 'Live Gateway Sync'}
                </span>
              </div>

              <div
                className="spotlight-visual"
                role={featuredProduct ? 'button' : undefined}
                tabIndex={featuredProduct ? 0 : undefined}
                onClick={() => featuredProduct && onQuickView(featuredProduct)}
                onKeyDown={(e) => {
                  if (featuredProduct && (e.key === 'Enter' || e.key === ' ')) {
                    e.preventDefault();
                    onQuickView(featuredProduct);
                  }
                }}
                style={{ cursor: featuredProduct ? 'pointer' : 'default' }}
              >
                {featuredProduct?.imageUrl ? (
                  <motion.img
                    src={featuredProduct.imageUrl}
                    alt={featuredProduct.name}
                    whileHover={{ scale: 1.05 }}
                    transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
                  />
                ) : (
                  <motion.div
                    animate={{ y: [0, -6, 0] }}
                    transition={{ duration: 4.5, repeat: Infinity, ease: 'easeInOut' }}
                    style={{ display: 'grid', placeItems: 'center', gap: '0.5rem', color: '#dbe3ff' }}
                  >
                    <PackageCheck size={46} strokeWidth={1.6} />
                    <span style={{ fontSize: '0.82rem', opacity: 0.85 }}>
                      {featuredProduct ? featuredProduct.sku : 'Ready for live catalog'}
                    </span>
                  </motion.div>
                )}
              </div>

              <div className="spotlight-footer">
                <div>
                  <h2 className="spotlight-title">
                    {featuredProduct ? featuredProduct.name : 'Storefront Connected'}
                  </h2>
                  <p className="spotlight-sub">
                    {featuredProduct
                      ? `${featuredProduct.categoryName} · ${featuredProduct.sku}`
                      : 'Fetching products via API Gateway :8080'}
                  </p>
                </div>
                <div className="spotlight-price tabular-nums">
                  {featuredProduct
                    ? formatPrice(featuredProduct.priceAmount, featuredProduct.currency)
                    : 'EGP —'}
                </div>
              </div>
            </div>
          </motion.div>
        </motion.div>
      </div>
    </section>
  );
}
