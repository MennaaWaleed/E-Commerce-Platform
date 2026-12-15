import { motion } from 'motion/react';

const ITEMS = [
  'VOLTA-GRADE LAUNCH MOTION',
  'CNC ANODIZED HARDWARE',
  'PLANAR MAGNETIC AUDIO',
  'ZERO-OVERSELL ATOMIC STOCK',
  'INSTANT EGP CHECKOUT',
  'CASH ON DELIVERY EGYPT'
];

export function KineticMarquee() {
  return (
    <div className="marquee-band" aria-hidden="true">
      <motion.div
        className="marquee-track"
        animate={{ x: ['0%', '-50%'] }}
        transition={{ duration: 24, repeat: Infinity, ease: 'linear' }}
      >
        {[...ITEMS, ...ITEMS].map((label, idx) => (
          <span key={idx} className="marquee-item">
            <span className="marquee-dot" />
            <span>{label}</span>
          </span>
        ))}
      </motion.div>
    </div>
  );
}
