export interface Category {
  id: string;
  name: string;
  slug: string;
  description: string | null;
  active: boolean;
}

export type AvailabilityStatus = 'IN_STOCK' | 'OUT_OF_STOCK' | 'UNKNOWN';

export interface Product {
  id: string;
  categoryId: string;
  categoryName: string;
  sku: string;
  name: string;
  slug: string;
  description: string | null;
  priceAmount: number;
  currency: string;
  imageUrl: string | null;
  active: boolean;
  availableQty: number | null;
  inStock: boolean | null;
  availabilityStatus: AvailabilityStatus;
}

export interface PagedResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api/v1';

export async function fetchCategories(signal?: AbortSignal): Promise<Category[]> {
  const res = await fetch(`${API_BASE}/categories`, { signal });
  if (!res.ok) {
    throw new Error(`Failed to load categories (${res.status})`);
  }
  return res.json();
}

export interface ProductQueryParams {
  q?: string;
  categorySlug?: string;
  sort?: string;
  page?: number;
  size?: number;
}

export async function fetchProducts(
  params: ProductQueryParams,
  signal?: AbortSignal
): Promise<PagedResponse<Product>> {
  const search = new URLSearchParams();
  if (params.q && params.q.trim()) search.set('q', params.q.trim());
  if (params.categorySlug) search.set('categorySlug', params.categorySlug);
  if (params.sort) search.set('sort', params.sort);
  search.set('page', String(params.page ?? 0));
  search.set('size', String(params.size ?? 12));

  const res = await fetch(`${API_BASE}/products?${search.toString()}`, { signal });
  if (!res.ok) {
    throw new Error(`Failed to load products (${res.status})`);
  }
  return res.json();
}

export function formatPrice(amount: number, currency = 'EGP'): string {
  return new Intl.NumberFormat('en-EG', {
    style: 'currency',
    currency,
    maximumFractionDigits: 2
  }).format(amount);
}
