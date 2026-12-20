import { useState } from 'react';
import { ArrowLeft, ArrowRight, ArrowUpRight } from 'lucide-react';
import { motion, useReducedMotion } from 'motion/react';
import type { Product } from '../api/catalog';
import './campaign.css';

const campaigns = [
  { sku: 'KBD-75-PRO', title: 'Kinetic 75%', subtitle: 'Gasket-mounted mechanical keyboard', label: 'keyboard' },
  { sku: 'AUD-MON-50', title: 'Studio Reference', subtitle: 'Over-ear headphones', label: 'headphones' },
  { sku: 'AUD-DAC-X2', title: 'Desktop audio', subtitle: 'USB-C DAC & Amp', label: 'DAC' }
];

interface Props {
  products: Product[];
  onQuickView: (product: Product) => void;
  onBrowse: () => void;
}

export function HeroSection({ products, onQuickView, onBrowse }: Props) {
  const [index, setIndex] = useState(0);
  const reduced = useReducedMotion();
  const slides = campaigns.flatMap(campaign => {
    const product = products.find(p => p.active && p.sku === campaign.sku);
    return product ? [{ ...campaign, product }] : [];
  });
  const current = index % (slides.length || 1);
  const slide = slides[current];
  const keyboard = !slide || slide.sku === campaigns[0].sku;
  const step = (delta: number) => setIndex((current + slides.length + delta) % slides.length);

  return (
    <section id="top" className="campaign" aria-label="Featured equipment" aria-roledescription="carousel">
      <motion.img key={slide?.sku ?? 'desk'} className={keyboard ? 'campaign-desk' : 'campaign-studio'}
        src={keyboard ? '/images/products/desk.png' : slide.product.imageUrl || '/images/products/' + (slide.label === 'DAC' ? 'dac.jpg' : 'headphones.jpg')}
        alt="" fetchPriority="high" initial={reduced ? false : { scale: 1.045, opacity: .65 }}
        animate={{ scale: 1, opacity: 1 }} transition={{ duration: .75, ease: 'easeOut' }} />
      <div className="campaign-copy" aria-live="polite" aria-atomic="true">
        <motion.div key={slide?.sku} initial={reduced ? false : { y: 14, opacity: 0 }}
          animate={{ y: 0, opacity: 1 }} transition={{ duration: .38 }}>
          <span>{slide?.sku ?? 'KINETIC'}</span>
          <h1>{slide?.title ?? 'Desk equipment'}</h1>
          <p>{slide?.subtitle ?? 'Keyboards, audio and workspace'}</p>
          {slide && <p className="tabular-nums">{slide.product.currency} {slide.product.priceAmount.toLocaleString('en-EG')}</p>}
        </motion.div>
        <button className="campaign-link" onClick={() => slide ? onQuickView(slide.product) : onBrowse()}>
          {slide ? 'View ' + slide.label : 'Shop all'} <ArrowUpRight size="1.1em" />
        </button>
      </div>
      {slides.length > 1 && <div className="campaign-controls">
        <button aria-label="Previous product" onClick={() => step(-1)}><ArrowLeft /></button>
        <span>0{current + 1} / 0{slides.length}</span>
        <button aria-label="Next product" onClick={() => step(1)}><ArrowRight /></button>
      </div>}
    </section>
  );
}
