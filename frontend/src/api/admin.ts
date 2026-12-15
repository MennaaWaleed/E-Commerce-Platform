import { apiRequest } from './client';
import { Category, PagedResponse, Product } from './catalog';
import { Order, OrderStatus } from './orders';

export interface CategoryUpsertPayload {
  name: string;
  slug?: string;
  description?: string;
  active?: boolean;
}

export interface ProductUpsertPayload {
  categoryId: string;
  sku: string;
  name: string;
  slug?: string;
  description?: string;
  priceAmount: number;
  currency?: string;
  imageUrl?: string;
  active?: boolean;
}

export interface StockItem {
  productId: string;
  availableQty: number;
  inStock: boolean;
  updatedAt: string;
}

export function fetchAdminCategories(token: string, signal?: AbortSignal): Promise<Category[]> {
  return apiRequest<Category[]>('/admin/categories', { token, signal });
}

export function createAdminCategory(
  token: string,
  payload: CategoryUpsertPayload
): Promise<Category> {
  return apiRequest<Category>('/admin/categories', {
    method: 'POST',
    token,
    body: payload
  });
}

export function fetchAdminProducts(
  token: string,
  page = 0,
  size = 50,
  signal?: AbortSignal
): Promise<PagedResponse<Product>> {
  return apiRequest<PagedResponse<Product>>(`/admin/products?page=${page}&size=${size}`, {
    token,
    signal
  });
}

export function createAdminProduct(
  token: string,
  payload: ProductUpsertPayload
): Promise<Product> {
  return apiRequest<Product>('/admin/products', {
    method: 'POST',
    token,
    body: payload
  });
}

export function updateAdminProduct(
  token: string,
  productId: string,
  payload: ProductUpsertPayload
): Promise<Product> {
  return apiRequest<Product>(`/admin/products/${productId}`, {
    method: 'PUT',
    token,
    body: payload
  });
}

export function updateAdminProductStatus(
  token: string,
  productId: string,
  active: boolean
): Promise<Product> {
  return apiRequest<Product>(`/admin/products/${productId}/status`, {
    method: 'PATCH',
    token,
    body: { active }
  });
}

export function fetchAdminInventory(
  token: string,
  page = 0,
  size = 100,
  signal?: AbortSignal
): Promise<PagedResponse<StockItem>> {
  return apiRequest<PagedResponse<StockItem>>(`/admin/inventory?page=${page}&size=${size}`, {
    token,
    signal
  });
}

export function setAdminStock(
  token: string,
  productId: string,
  availableQty: number
): Promise<StockItem> {
  return apiRequest<StockItem>(`/admin/inventory/${productId}`, {
    method: 'PUT',
    token,
    body: { availableQty }
  });
}

export function fetchAdminOrders(
  token: string,
  status?: OrderStatus | '',
  page = 0,
  size = 30,
  signal?: AbortSignal
): Promise<PagedResponse<Order>> {
  const qs = new URLSearchParams({ page: String(page), size: String(size) });
  if (status) qs.set('status', status);
  return apiRequest<PagedResponse<Order>>(`/admin/orders?${qs.toString()}`, { token, signal });
}

export function updateAdminOrderStatus(
  token: string,
  orderId: string,
  status: OrderStatus,
  reason?: string
): Promise<Order> {
  return apiRequest<Order>(`/admin/orders/${orderId}/status`, {
    method: 'PATCH',
    token,
    body: { status, reason }
  });
}
