import { AnimatePresence, motion } from 'motion/react';

export interface CartFlight {
  id: string;
  imageUrl: string | null;
  name: string;
  startRect: { left: number; top: number; width: number; height: number };
  endRect: { left: number; top: number; width: number; height: number };
}

interface FlyToCartLayerProps {
  flights: CartFlight[];
  onComplete: (id: string) => void;
}

export function FlyToCartLayer({ flights, onComplete }: FlyToCartLayerProps) {
  return (
    <div className="fly-layer" aria-hidden="true">
      <AnimatePresence>
        {flights.map((flight) => {
          const dx = flight.endRect.left + flight.endRect.width / 2 - (flight.startRect.left + flight.startRect.width / 2);
          const dy = flight.endRect.top + flight.endRect.height / 2 - (flight.startRect.top + flight.startRect.height / 2);

          // Quickbeam-style swing left & down before curving rightward to bottom-right dock
          const swingX = flight.startRect.left > 48 ? -26 : -8;
          const midX = dx * 0.42;
          const midY = Math.max(dy * 0.65, 95);

          return (
            <motion.div
              key={flight.id}
              className="fly-clone"
              initial={{
                left: flight.startRect.left,
                top: flight.startRect.top,
                width: flight.startRect.width,
                height: flight.startRect.height,
                borderRadius: 14,
                opacity: 0.96,
                x: 0,
                y: 0,
                scale: 1
              }}
              animate={{
                x: [0, swingX, midX, dx],
                y: [0, 28, midY, dy],
                width: [flight.startRect.width, flight.startRect.width * 0.72, 68, 50],
                height: [flight.startRect.height, flight.startRect.height * 0.72, 68, 50],
                borderRadius: ['14px', '22px', '50%', '50%'],
                opacity: [0.96, 0.95, 0.92, 0.78]
              }}
              transition={{
                duration: 0.82,
                times: [0, 0.24, 0.62, 1],
                ease: [0.22, 1, 0.36, 1]
              }}
              onAnimationComplete={() => onComplete(flight.id)}
            >
              {flight.imageUrl ? (
                <img src={flight.imageUrl} alt="" />
              ) : (
                <div className="fly-clone-fallback">{flight.name.slice(0, 2).toUpperCase()}</div>
              )}
              <div className="fly-clone-shade" />
            </motion.div>
          );
        })}
      </AnimatePresence>
    </div>
  );
}
