import { useRef } from 'react';
import { Check, Package, Plus, Shield, Star, X } from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { formatPrice, Product } from '../api/catalog';

interface ProductQuickViewProps {
  product: Product | null;
  justAdded: boolean;
  isAdmin?: boolean;
  onClose: () => void;
  onAdd: (product: Product, sourceEl?: HTMLElement | null) => void;
  onOpenAdmin?: () => void;
}

export function ProductQuickView({
  product,
  justAdded,
  isAdmin = false,
  onClose,
  onAdd,
  onOpenAdmin
}: ProductQuickViewProps) {
  const mediaRef = useRef<HTMLDivElement>(null);
  const stockClass =
    product?.availabilityStatus === 'IN_STOCK'
      ? 'in-stock'
      : product?.availabilityStatus === 'OUT_OF_STOCK'
      ? 'out-of-stock'
      : 'unknown';

  const stockLabel =
    product?.availabilityStatus === 'IN_STOCK'
      ? `In Stock · ${product.availableQty ?? 0}`
      : product?.availabilityStatus === 'OUT_OF_STOCK'
      ? 'Out of Stock'
      : 'Stock Syncing';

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
            <button
              type="button"
              className="modal-close quickview-close"
              onClick={onClose}
              aria-label="Close product preview"
            >
              <X size={16} />
            </button>

            <div className="modal-grid">
              <div className="quickview-media-wrap">
                <div ref={mediaRef} className="quickview-media">
                  {product.imageUrl ? (
                    <img src={product.imageUrl} alt={product.name} />
                  ) : (
                    <div className="product-media-placeholder">
                      <Package size={48} strokeWidth={1.4} />
                    </div>
                  )}
                  <span className={`stock-badge ${stockClass}`}>{stockLabel}</span>
                </div>
              </div>

              <div className="modal-body">
                <span className="product-category" style={{ paddingInlineEnd: '2.5rem' }}>
                  {product.categoryName}
                </span>
                <h2 id="quick-view-title" style={{ margin: 0, fontFamily: 'var(--font-display)' }}>
                  {product.name}
                </h2>
                <div className="quickview-sub-meta">
                  <span className="quickview-sku">SKU: {product.sku}</span>
                  <span className="product-meta-row" data-status={stockClass} style={{ margin: 0 }}>
                    <Star size={12} fill="currentColor" aria-hidden="true" />
                    <span>
                      {product.availabilityStatus === 'IN_STOCK'
                        ? `Ready to ship · ${product.availableQty ?? 0} available`
                        : product.availabilityStatus === 'OUT_OF_STOCK'
                        ? 'Currently sold out'
                        : 'Live stock syncing'}
                    </span>
                  </span>
                </div>
                <p style={{ margin: '0.25rem 0', fontSize: '0.92rem', color: 'var(--text-secondary)', lineHeight: 1.55 }}>
                  {product.description || 'Authoritative catalog item synced with live inventory service.'}
                </p>

                <div
                  className="tabular-nums"
                  style={{ fontFamily: 'var(--font-display)', fontSize: '1.5rem', fontWeight: 700, marginTop: 'auto', paddingTop: '0.75rem' }}
                >
                  {formatPrice(product.priceAmount, product.currency)}
                </div>

                {isAdmin ? (
                  <button
                    type="button"
                    className="btn-secondary"
                    style={{ justifyContent: 'center', marginTop: '0.5rem' }}
                    onClick={() => {
                      onClose();
                      onOpenAdmin?.();
                    }}
                  >
                    <Shield size={16} aria-hidden="true" />
                    <span>Manage in Admin Operations</span>
                  </button>
                ) : (
                  <button
                    type="button"
                    className="btn-primary"
                    style={{ justifyContent: 'center', marginTop: '0.5rem' }}
                    disabled={product.availabilityStatus === 'OUT_OF_STOCK'}
                    onClick={() => onAdd(product, mediaRef.current)}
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
                )}
              </div>
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
