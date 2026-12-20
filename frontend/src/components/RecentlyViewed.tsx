import { useEffect, useState } from 'react';
import { Package } from 'lucide-react';
import { formatPrice, Product } from '../api/catalog';
import { apiRequest } from '../api/client';
import './recently-viewed.css';

const limit = 4;

function readIds(key: string): string[] {
  try {
    const stored: unknown = JSON.parse(sessionStorage.getItem(key) ?? '[]');
    if (!Array.isArray(stored)) return [];
    const ids = stored.filter((id): id is string => typeof id === 'string' && /^[a-f0-9-]{36}$/i.test(id));
    return [...new Set(ids)].slice(0, limit);
  } catch {
    return [];
  }
}

export function useRecentViews(owner: string) {
  const key = 'kinetic-recent:' + owner;
  const [history, setHistory] = useState(() => ({ key, ids: readIds(key) }));
  if (history.key !== key) setHistory({ key, ids: readIds(key) });

  function save(ids: string[]) {
    setHistory({ key, ids });
    try {
      if (ids.length) sessionStorage.setItem(key, JSON.stringify(ids));
      else sessionStorage.removeItem(key);
    } catch {
      // Keep the list usable in memory when browser storage is restricted.
    }
  }

  return {
    ids: history.ids,
    record: (id: string) => save([id, ...history.ids.filter(other => other !== id)].slice(0, limit)),
    clear: () => save([])
  };
}

interface Props {
  ids: string[];
  products: Product[];
  loading: boolean;
  onOpen: (product: Product) => void;
  onClear: () => void;
}

export function RecentlyViewed({ ids, products, loading, onOpen, onClear }: Props) {
  const [extra, setExtra] = useState<Product[] | null>(null);
  useEffect(() => {
    setExtra(null);
    if (loading) return;
    const controller = new AbortController();
    const missing = ids.filter(id => !products.some(p => p.id === id));
    Promise.all(missing.map(id =>
      apiRequest<Product>('/products/' + id, { signal: controller.signal }).catch(() => null)
    )).then(results => {
      if (!controller.signal.aborted) setExtra(results.filter((p): p is Product => !!p?.active));
    });
    return () => controller.abort();
  }, [ids, products, loading]);

  const items = ids.map(id => products.find(p => p.id === id) ?? extra?.find(p => p.id === id))
    .filter((p): p is Product => !!p?.active);

  return (
    <section className="container recent" aria-labelledby="recent-title">
      <div className="catalog-heading-row">
        <h2 className="catalog-title" id="recent-title">Recently viewed</h2>
        <button className="recent-clear" onClick={onClear}>Clear history</button>
      </div>
      {items.length === 0 && <p role="status">{loading || !extra ? 'Loading…' : 'Recent products are unavailable.'}</p>}
      <div className="recent-list">
        {items.map(product => (
          <button key={product.id} className="recent-item" onClick={() => onOpen(product)}>
            <span className="recent-photo">
              {product.imageUrl ? <img src={product.imageUrl} alt="" loading="lazy" /> : <Package aria-hidden />}
            </span>
            <span>{product.name}
              <span className="tabular-nums">{formatPrice(product.priceAmount, product.currency)}</span>
            </span>
          </button>
        ))}
      </div>
    </section>
  );
}
