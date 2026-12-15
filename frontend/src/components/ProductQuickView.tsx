import { Check, Package, Plus, X } from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { formatPrice, Product } from '../api/catalog';

interface ProductQuickViewProps {
  product: Product | null;
  justAdded: boolean;
  onClose: () => void;
  onAdd: (product: Product) => void;
}

export function ProductQuickView({ product, justAdded, onClose, onAdd }: ProductQuickViewProps) {
  return (
    <AnimatePresence>
      {product && (
        <motion.div
          className="modal-backdrop"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          onClick={onClose}
        >
          <motion.div
            className="modal-card"
            role="dialog"
            aria-modal="true"
            aria-labelledby="quick-view-title"
            initial={{ opacity: 0, y: 24, scale: 0.96 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 16, scale: 0.97 }}
            transition={{ type: 'spring', stiffness: 360, damping: 28 }}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="modal-grid">
              <div className="product-media" style={{ cursor: 'default', height: '100%' }}>
                {product.imageUrl ? (
                  <img src={product.imageUrl} alt={product.name} />
                ) : (
                  <div className="product-media-placeholder">
                    <Package size={48} strokeWidth={1.4} />
                  </div>
                )}
              </div>

              <div className="modal-body">
                <button
                  type="button"
                  className="modal-close"
                  onClick={onClose}
                  aria-label="Close product preview"
                >
                  <X size={16} />
                </button>

                <span className="product-category">{product.categoryName}</span>
                <h2 id="quick-view-title" style={{ margin: 0, fontFamily: 'var(--font-display)' }}>
                  {product.name}
                </h2>
                <span style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>SKU: {product.sku}</span>
                <p style={{ margin: '0.25rem 0', fontSize: '0.92rem', color: 'var(--text-secondary)' }}>
                  {product.description || 'Authoritative catalog item synced with live inventory service.'}
                </p>

                <div
                  className="tabular-nums"
                  style={{ fontFamily: 'var(--font-display)', fontSize: '1.45rem', fontWeight: 700, marginTop: 'auto' }}
                >
                  {formatPrice(product.priceAmount, product.currency)}
                </div>

                <button
                  type="button"
                  className="btn-primary"
                  style={{ justifyContent: 'center', marginTop: '0.5rem' }}
                  disabled={product.availabilityStatus === 'OUT_OF_STOCK'}
                  onClick={() => onAdd(product)}
                >
                  {justAdded ? <Check size={17} /> : <Plus size={17} />}
                  <span>
                    {product.availabilityStatus === 'OUT_OF_STOCK'
                      ? 'Out of Stock'
                      : justAdded
                      ? 'Added to Cart'
                      : 'Add to Cart'}
                  </span>
                </button>
              </div>
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
