import { AlertCircle, PackageOpen, RefreshCw } from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { Category, Product } from '../api/catalog';
import { ProductCard } from './ProductCard';

interface CatalogSectionProps {
  categories: Category[];
  products: Product[];
  totalElements: number;
  selectedCategory: string;
  onSelectCategory: (slug: string) => void;
  sort: string;
  onSortChange: (sort: string) => void;
  loading: boolean;
  error: string | null;
  onRetry: () => void;
  onResetFilters: () => void;
  addedProductIds: Set<string>;
  isAdmin?: boolean;
  onAddProduct: (product: Product, sourceEl?: HTMLElement | null) => void;
  onQuickView: (product: Product) => void;
  onOpenAdmin?: () => void;
}

export function CatalogSection({
  categories,
  products,
  totalElements,
  selectedCategory,
  onSelectCategory,
  sort,
  onSortChange,
  loading,
  error,
  onRetry,
  onResetFilters,
  addedProductIds,
  isAdmin = false,
  onAddProduct,
  onQuickView,
  onOpenAdmin
}: CatalogSectionProps) {
  const pillOptions = [{ slug: '', name: 'All Products' }, ...categories.map((c) => ({ slug: c.slug, name: c.name }))];

  return (
    <section id="catalog" className="catalog-section">
      <div className="container">
        <div className="catalog-heading-row">
          <div>
            <h2 className="catalog-title">Featured Products</h2>
            <p className="catalog-subtitle">
              Real-time stock synced directly with Inventory Service.
            </p>
          </div>
        </div>

        <div className="catalog-toolbar">
          <div className="category-pills" role="tablist" aria-label="Product categories">
            {pillOptions.map((cat) => {
              const active = selectedCategory === cat.slug;
              return (
                <button
                  key={cat.slug || 'all'}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  data-active={active}
                  className="category-pill"
                  onClick={() => onSelectCategory(cat.slug)}
                >
                  {active && (
                    <motion.span
                      layoutId="category-pill-indicator"
                      className="category-pill-bg"
                      transition={{ type: 'spring', stiffness: 420, damping: 32 }}
                    />
                  )}
                  <span>{cat.name}</span>
                </button>
              );
            })}
          </div>

          <div className="sort-controls">
            <span className="results-count tabular-nums">
              {loading ? 'Updating...' : `${totalElements} item${totalElements === 1 ? '' : 's'}`}
            </span>
            <select
              className="sort-select"
              value={sort}
              onChange={(e) => onSortChange(e.target.value)}
              aria-label="Sort products"
            >
              <option value="newest">Sort: Newest</option>
              <option value="price_asc">Price: Low to High</option>
              <option value="price_desc">Price: High to Low</option>
            </select>
          </div>
        </div>

        {error && (
          <motion.div
            className="state-panel"
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
          >
            <AlertCircle size={34} color="var(--danger)" style={{ marginInline: 'auto' }} />
            <h3>Couldn&apos;t reach the catalog API</h3>
            <p>{error}</p>
            <button type="button" className="btn-primary" onClick={onRetry}>
              <RefreshCw size={16} aria-hidden="true" />
              <span>Retry</span>
            </button>
          </motion.div>
        )}

        {!error && loading && (
          <div className="product-grid" aria-busy="true" aria-label="Loading products">
            {Array.from({ length: 6 }).map((_, idx) => (
              <div key={idx} className="skeleton-card" />
            ))}
          </div>
        )}

        {!error && !loading && products.length === 0 && (
          <motion.div
            className="state-panel"
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
          >
            <PackageOpen size={38} color="var(--text-muted)" style={{ marginInline: 'auto' }} />
            <h3>No products match this view</h3>
            <p>Try clearing your search or switching back to all categories.</p>
            <button type="button" className="btn-secondary" onClick={onResetFilters}>
              Reset filters
            </button>
          </motion.div>
        )}

        {!error && !loading && products.length > 0 && (
          <motion.div layout className="product-grid">
            <AnimatePresence mode="popLayout">
              {products.map((product, index) => (
                <ProductCard
                  key={product.id}
                  product={product}
                  index={index}
                  justAdded={addedProductIds.has(product.id)}
                  isAdmin={isAdmin}
                  onAdd={onAddProduct}
                  onQuickView={onQuickView}
                  onOpenAdmin={onOpenAdmin}
                />
              ))}
            </AnimatePresence>
          </motion.div>
        )}
      </div>
    </section>
  );
}
