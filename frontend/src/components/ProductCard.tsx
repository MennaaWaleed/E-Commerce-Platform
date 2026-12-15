import { useRef, useState } from 'react';
import { Check, Eye, Package, Plus, Shield, Star } from 'lucide-react';
import { motion } from 'motion/react';
import { formatPrice, Product } from '../api/catalog';

interface ProductCardProps {
  product: Product;
  index: number;
  justAdded: boolean;
  isAdmin?: boolean;
  onAdd: (product: Product, sourceEl?: HTMLElement | null) => void;
  onQuickView: (product: Product) => void;
  onOpenAdmin?: () => void;
}

export function ProductCard({
  product,
  index,
  justAdded,
  isAdmin = false,
  onAdd,
  onQuickView,
  onOpenAdmin
}: ProductCardProps) {
  const mediaRef = useRef<HTMLDivElement>(null);
  const [detaching, setDetaching] = useState(false);

  const isOutOfStock = product.availabilityStatus === 'OUT_OF_STOCK';

  const stockLabel =
    product.availabilityStatus === 'IN_STOCK'
      ? `In Stock · ${product.availableQty ?? 0}`
      : product.availabilityStatus === 'OUT_OF_STOCK'
      ? 'Out of Stock'
      : 'Stock Syncing';

  const stockClass =
    product.availabilityStatus === 'IN_STOCK'
      ? 'in-stock'
      : product.availabilityStatus === 'OUT_OF_STOCK'
      ? 'out-of-stock'
      : 'unknown';

  const handleAddClick = () => {
    setDetaching(true);
    window.setTimeout(() => setDetaching(false), 420);
    onAdd(product, mediaRef.current);
  };

  return (
    <motion.article
      layout
      className="product-card"
      initial={{ opacity: 0, y: 24 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true, amount: 0.15 }}
      exit={{ opacity: 0, scale: 0.96 }}
      transition={{
        duration: 0.42,
        delay: Math.min(index * 0.05, 0.25),
        ease: [0.22, 1, 0.36, 1]
      }}
      whileHover={{ y: -6 }}
    >
      <div className="product-media-frame">
        <div
          ref={mediaRef}
          className="product-media"
          data-detaching={detaching}
          onClick={() => onQuickView(product)}
          role="button"
          tabIndex={0}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault();
              onQuickView(product);
            }
          }}
          aria-label={`View details for ${product.name}`}
        >
          {product.imageUrl ? (
            <img className="product-media-img" src={product.imageUrl} alt={product.name} loading="lazy" />
          ) : (
            <div className="product-media-placeholder">
              <Package size={38} strokeWidth={1.5} aria-hidden="true" />
            </div>
          )}
          <span className={`stock-badge ${stockClass}`}>{stockLabel}</span>
          <span className="quick-view-chip" aria-hidden="true">
            <Eye size={13} />
            <span>Quick View</span>
          </span>
        </div>
      </div>

      <div className="product-body">
        <span className="product-category">{product.categoryName}</span>
        <h3 className="product-name" onClick={() => onQuickView(product)}>
          {product.name}
        </h3>
        <div className="product-meta-row" data-status={stockClass}>
          <Star size={12} fill="currentColor" aria-hidden="true" />
          <span>
            {product.availabilityStatus === 'IN_STOCK'
              ? `Ready to ship · ${product.availableQty ?? 0} available`
              : product.availabilityStatus === 'OUT_OF_STOCK'
              ? 'Currently sold out'
              : 'Live stock syncing'}
          </span>
        </div>
        {product.description && <p className="product-desc">{product.description}</p>}

        <div className="product-footer">
          <span className="product-price tabular-nums">
            {formatPrice(product.priceAmount, product.currency)}
          </span>

          {isAdmin ? (
            <button
              type="button"
              className="btn-admin-preview"
              onClick={onOpenAdmin}
            >
              <Shield size={14} aria-hidden="true" />
              <span>Manage in Admin</span>
            </button>
          ) : (
            <motion.button
              type="button"
              className="btn-add"
              data-added={justAdded}
              disabled={isOutOfStock}
              whileTap={isOutOfStock ? undefined : { scale: 0.94 }}
              onClick={handleAddClick}
            >
              {justAdded ? (
                <>
                  <Check size={15} aria-hidden="true" />
                  <span>Added</span>
                </>
              ) : (
                <>
                  <Plus size={15} aria-hidden="true" />
                  <span>{isOutOfStock ? 'Sold Out' : 'Add to Cart'}</span>
                </>
              )}
            </motion.button>
          )}
        </div>
      </div>
    </motion.article>
  );
}
