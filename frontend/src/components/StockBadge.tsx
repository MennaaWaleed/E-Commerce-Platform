import type { Product } from '../api/catalog';
import { stockPresentation } from './stock';

export function StockBadge({ product, id }: { product: Product; id?: string }) {
  const { state, label } = stockPresentation(product);
  return <span id={id} className="stock-badge tabular-nums" data-stock={state}>{label}</span>;
}
