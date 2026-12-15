import { ShoppingBag } from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { formatPrice } from '../api/catalog';

interface QuickCartDockProps {
  visible: boolean;
  count: number;
  subtotal: number;
  currency: string;
  lastProduct: { imageUrl: string | null; name: string } | null;
  mergePulse: number;
  onOpenCart: () => void;
}

export function QuickCartDock({
  visible,
  count,
  subtotal,
  currency,
  lastProduct,
  mergePulse,
  onOpenCart
}: QuickCartDockProps) {
  return (
    <AnimatePresence>
      {visible && (
        <motion.div
          className="quick-cart-dock"
          initial={{ x: 84, opacity: 0 }}
          animate={{ x: 0, opacity: 1 }}
          exit={{ x: 84, opacity: 0 }}
          transition={{ type: 'spring', stiffness: 360, damping: 28 }}
        >
          <motion.button
            type="button"
            data-cart-dock-target="true"
            className="dock-thumb-btn"
            key={mergePulse}
            initial={{ scale: mergePulse > 0 ? 1.14 : 0.85 }}
            animate={{ scale: 1 }}
            transition={{ type: 'spring', stiffness: 420, damping: 20 }}
            onClick={onOpenCart}
            aria-label={`Open cart (${count} items, ${formatPrice(subtotal, currency)})`}
            title={lastProduct?.name || 'View staged cart'}
          >
            {lastProduct?.imageUrl ? (
              <img src={lastProduct.imageUrl} alt={lastProduct.name} />
            ) : (
              <span className="dock-thumb-fallback">
                {lastProduct?.name ? lastProduct.name.slice(0, 2).toUpperCase() : 'K'}
              </span>
            )}
            <span className="dock-thumb-price tabular-nums">
              {currency} {Math.round(subtotal).toLocaleString()}
            </span>
            <motion.span
              key={`badge-${count}`}
              className="dock-qty-badge tabular-nums"
              initial={{ scale: 0.4, opacity: 0 }}
              animate={{ scale: 1, opacity: 1 }}
              transition={{ type: 'spring', stiffness: 500, damping: 22 }}
            >
              {count}
            </motion.span>
          </motion.button>

          <motion.button
            type="button"
            className="dock-pay-btn"
            whileHover={{ scale: 1.07 }}
            whileTap={{ scale: 0.94 }}
            onClick={onOpenCart}
            aria-label="Open Cart and Checkout"
          >
            <ShoppingBag size={18} aria-hidden="true" />
            <span>CART</span>
          </motion.button>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
