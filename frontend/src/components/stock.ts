import type { Product } from '../api/catalog';

export function stockPresentation(product?: Pick<Product, 'availabilityStatus' | 'availableQty'>) {
  if (product?.availabilityStatus === 'OUT_OF_STOCK') {
    return { state: 'sold-out', label: 'Out of stock' };
  }
  if (product?.availabilityStatus !== 'IN_STOCK') {
    return { state: 'unknown', label: 'Checking stock' };
  }
  const qty = product.availableQty;
  if (qty !== null && Number.isInteger(qty) && qty > 0 && qty < 5) {
    return { state: 'low', label: `Only ${qty} left` };
  }
  return { state: 'available', label: 'In stock' };
}
