import { apiRequest } from './client';
import { PagedResponse } from './catalog';

export type OrderStatus = 'CONFIRMED' | 'PROCESSING' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED';

export interface CartItem {
  productId: string;
  sku: string;
  productName: string;
  unitPrice: number;
  currency: string;
  quantity: number;
  lineTotal: number;
  active: boolean;
  availableQty: number | null;
  inStock: boolean;
}

export interface Cart {
  cartId: string | null;
  userId: string;
  items: CartItem[];
  totalItems: number;
  subtotal: number;
  currency: string;
}

export interface ShippingAddress {
  fullName: string;
  phone: string;
  street: string;
  city: string;
  governorate?: string;
  notes?: string;
}

export interface OrderItem {
  id: string;
  productId: string;
  productName: string;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
}

export interface Order {
  id: string;
  orderNumber: string;
  userId: string;
  status: OrderStatus;
  totalAmount: number;
  currency: string;
  shippingAddress: ShippingAddress;
  cancelledReason: string | null;
  items: OrderItem[];
  createdAt: string;
  updatedAt: string;
}

export function fetchCart(token: string, signal?: AbortSignal): Promise<Cart> {
  return apiRequest<Cart>('/cart', { token, signal });
}

export function addCartItem(token: string, productId: string, quantity: number): Promise<Cart> {
  return apiRequest<Cart>('/cart/items', {
    method: 'POST',
    token,
    body: { productId, quantity }
  });
}

export function updateCartItem(token: string, productId: string, quantity: number): Promise<Cart> {
  return apiRequest<Cart>(`/cart/items/${productId}`, {
    method: 'PUT',
    token,
    body: { quantity }
  });
}

export function removeCartItem(token: string, productId: string): Promise<Cart> {
  return apiRequest<Cart>(`/cart/items/${productId}`, {
    method: 'DELETE',
    token
  });
}

export function clearRemoteCart(token: string): Promise<Cart> {
  return apiRequest<Cart>('/cart', {
    method: 'DELETE',
    token
  });
}

export function checkoutOrder(
  token: string,
  idempotencyKey: string,
  shippingAddress: ShippingAddress
): Promise<Order> {
  return apiRequest<Order>('/orders/checkout', {
    method: 'POST',
    token,
    headers: { 'Idempotency-Key': idempotencyKey },
    body: { shippingAddress }
  });
}

export function fetchMyOrders(
  token: string,
  page = 0,
  size = 20,
  signal?: AbortSignal
): Promise<PagedResponse<Order>> {
  return apiRequest<PagedResponse<Order>>(`/orders?page=${page}&size=${size}`, { token, signal });
}

export function cancelMyOrder(token: string, orderId: string, reason?: string): Promise<Order> {
  return apiRequest<Order>(`/orders/${orderId}/cancel`, {
    method: 'POST',
    token,
    body: reason ? { reason } : {}
  });
}
