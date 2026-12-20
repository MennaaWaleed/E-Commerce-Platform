import { ArrowUpRight } from 'lucide-react';
import type { Product } from '../api/catalog';
import './collection-preview.css';

interface CollectionPreviewProps {
  products: Product[];
  onQuickView: (product: Product) => void;
  onBrowse: () => void;
}

// Left to right in the campaign photograph.
const campaignSkus = ['AUD-MON-50', 'KBD-PAD-01', 'AUD-DAC-X2'];
const amount = new Intl.NumberFormat('en-EG', { maximumFractionDigits: 2 });

export function CollectionPreview({ products, onQuickView, onBrowse }: CollectionPreviewProps) {
  const available = products.filter((product) => product.active);
  const featured = campaignSkus.flatMap((sku) => available.filter((product) => product.sku === sku));
  const others = available.filter((product) => !campaignSkus.includes(product.sku) && product.imageUrl);
  const picks = [...featured, ...others].slice(0, 3);
  if (!picks.length) return null;

  return (
    <section className="collection-preview" aria-labelledby="collection-title">
      <div className="collection-heading">
        <h2 id="collection-title">Shop the collection</h2>
        <button type="button" onClick={onBrowse}>
          View all <ArrowUpRight size="1.2em" aria-hidden="true" />
        </button>
      </div>
      <div className="collection-picks">
        {picks.map((product) => {
          const panel = campaignSkus.indexOf(product.sku);
          return (
            <button
              key={product.id}
              className="collection-pick"
              type="button"
              aria-haspopup="dialog"
              onClick={() => onQuickView(product)}
            >
              <span className="collection-frame">
                {panel >= 0 ? (
                  <span className="collection-photo" style={{ backgroundPosition: `${panel * 50}% center` }} />
                ) : (
                  <img src={product.imageUrl!} alt="" />
                )}
              </span>
              <span className="collection-caption">
                <strong>{product.name}</strong>
                <span className="tabular-nums">{product.currency} {amount.format(product.priceAmount)}</span>
              </span>
            </button>
          );
        })}
      </div>
    </section>
  );
}
