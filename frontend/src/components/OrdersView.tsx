import { useCallback, useEffect, useState } from 'react';
import { ArrowLeft, Ban, PackageCheck, RefreshCw } from 'lucide-react';
import { motion } from 'motion/react';
import { formatPrice } from '../api/catalog';
import { ApiError } from '../api/client';
import { cancelMyOrder, fetchMyOrders, Order } from '../api/orders';
import { useAuth } from '../context/AuthContext';

interface OrdersViewProps {
  onBackToStore: () => void;
  onOpenAuth: () => void;
  onNotice: (message: string) => void;
  refreshSignal: number;
}

export function OrdersView({
  onBackToStore,
  onOpenAuth,
  onNotice,
  refreshSignal
}: OrdersViewProps) {
  const { token } = useAuth();
  const [orders, setOrders] = useState<Order[]>([]);
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [cancellingId, setCancellingId] = useState<string | null>(null);

  const loadOrders = useCallback(() => {
    if (!token) return;
    setLoading(true);
    setErrorMsg(null);
    fetchMyOrders(token)
      .then((res) => setOrders(res.items))
      .catch((err) => {
        setErrorMsg(err instanceof ApiError ? err.message : 'Unable to load your orders.');
      })
      .finally(() => setLoading(false));
  }, [token]);

  useEffect(() => {
    loadOrders();
  }, [loadOrders, refreshSignal]);

  const handleCancel = async (orderId: string) => {
    if (!token) return;
    setCancellingId(orderId);
    try {
      const updated = await cancelMyOrder(token, orderId, 'Cancelled by customer via storefront');
      setOrders((prev) => prev.map((o) => (o.id === orderId ? updated : o)));
      onNotice(`Order ${updated.orderNumber} cancelled & stock restoration triggered.`);
    } catch (err) {
      onNotice(err instanceof ApiError ? err.message : 'Unable to cancel order.');
    } finally {
      setCancellingId(null);
    }
  };

  return (
    <section className="page-section">
      <div className="container">
        <div className="page-header-row">
          <div>
            <button type="button" className="btn-link" onClick={onBackToStore}>
              <ArrowLeft size={15} />
              <span>Back to Storefront</span>
            </button>
            <h1 className="page-title">My Orders</h1>
            <p className="page-subtitle">
              Track live order fulfillment and cancel eligible orders before shipping.
            </p>
          </div>
          {token && (
            <button type="button" className="btn-ghost" onClick={loadOrders} disabled={loading}>
              <RefreshCw size={15} />
              <span>Refresh</span>
            </button>
          )}
        </div>

        {!token ? (
          <div className="state-panel">
            <PackageCheck size={38} color="var(--accent)" style={{ marginInline: 'auto' }} />
            <h3>Sign in to view your orders</h3>
            <p>Your confirmed orders, shipping details, and cancellation controls live here.</p>
            <button type="button" className="btn-primary" onClick={onOpenAuth}>
              Sign In
            </button>
          </div>
        ) : errorMsg ? (
          <div className="state-panel">
            <h3>Couldn&apos;t load orders</h3>
            <p>{errorMsg}</p>
            <button type="button" className="btn-primary" onClick={loadOrders}>
              Retry
            </button>
          </div>
        ) : loading ? (
          <div className="orders-list">
            {Array.from({ length: 2 }).map((_, i) => (
              <div key={i} className="skeleton-card" style={{ height: '180px' }} />
            ))}
          </div>
        ) : orders.length === 0 ? (
          <div className="state-panel">
            <PackageCheck size={38} color="var(--text-muted)" style={{ marginInline: 'auto' }} />
            <h3>No orders placed yet</h3>
            <p>Explore the catalog and place your first Cash-on-Delivery order.</p>
            <button type="button" className="btn-primary" onClick={onBackToStore}>
              Browse Catalog
            </button>
          </div>
        ) : (
          <div className="orders-list">
            {orders.map((order) => {
              const cancellable = order.status === 'CONFIRMED' || order.status === 'PROCESSING';
              return (
                <motion.article
                  key={order.id}
                  className="order-card"
                  initial={{ opacity: 0, y: 14 }}
                  animate={{ opacity: 1, y: 0 }}
                >
                  <div className="order-card-top">
                    <div>
                      <span className="order-number tabular-nums">{order.orderNumber}</span>
                      <span className="order-date">
                        {new Date(order.createdAt).toLocaleString()}
                      </span>
                    </div>
                    <span className={`order-status-badge status-${order.status.toLowerCase()}`}>
                      {order.status}
                    </span>
                  </div>

                  <div className="order-items-grid">
                    {order.items.map((item) => (
                      <div key={item.id} className="order-item-row">
                        <span>
                          {item.productName} × {item.quantity}
                        </span>
                        <span className="tabular-nums">
                          {formatPrice(item.lineTotal, order.currency)}
                        </span>
                      </div>
                    ))}
                  </div>

                  <div className="order-card-footer">
                    <div className="order-address">
                      <strong>{order.shippingAddress.fullName}</strong> ·{' '}
                      {order.shippingAddress.street}, {order.shippingAddress.city} (
                      {order.shippingAddress.phone})
                    </div>

                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.85rem' }}>
                      <strong className="tabular-nums" style={{ fontSize: '1.08rem' }}>
                        {formatPrice(order.totalAmount, order.currency)}
                      </strong>
                      {cancellable && (
                        <button
                          type="button"
                          className="btn-danger-outline"
                          disabled={cancellingId === order.id}
                          onClick={() => handleCancel(order.id)}
                        >
                          <Ban size={14} />
                          <span>{cancellingId === order.id ? 'Cancelling...' : 'Cancel Order'}</span>
                        </button>
                      )}
                    </div>
                  </div>
                </motion.article>
              );
            })}
          </div>
        )}
      </div>
    </section>
  );
}
