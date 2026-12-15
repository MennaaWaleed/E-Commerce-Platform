import { useCallback, useEffect, useState } from 'react';
import {
  Archive,
  ArrowLeft,
  Boxes,
  Check,
  FolderPlus,
  PackagePlus,
  Pencil,
  RefreshCw,
  ShieldAlert,
  Truck
} from 'lucide-react';
import { motion } from 'motion/react';
import {
  createAdminCategory,
  createAdminProduct,
  fetchAdminCategories,
  fetchAdminInventory,
  fetchAdminOrders,
  fetchAdminProducts,
  setAdminStock,
  StockItem,
  updateAdminOrderStatus,
  updateAdminProduct,
  updateAdminProductStatus
} from '../api/admin';
import { Category, formatPrice, Product } from '../api/catalog';
import { ApiError } from '../api/client';
import { Order, OrderStatus } from '../api/orders';
import { useAuth } from '../context/AuthContext';

type AdminTab = 'catalog' | 'inventory' | 'orders';

interface AdminDashboardProps {
  onBackToStore: () => void;
  onCatalogMutated: () => void;
  onNotice: (message: string) => void;
}

export function AdminDashboard({
  onBackToStore,
  onCatalogMutated,
  onNotice
}: AdminDashboardProps) {
  const { token, user } = useAuth();
  const [tab, setTab] = useState<AdminTab>('catalog');

  const [categories, setCategories] = useState<Category[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [stockMap, setStockMap] = useState<Record<string, StockItem>>({});
  const [stockInputs, setStockInputs] = useState<Record<string, string>>({});
  const [orders, setOrders] = useState<Order[]>([]);
  const [orderFilter, setOrderFilter] = useState<OrderStatus | ''>('');
  const [loading, setLoading] = useState(false);

  // Category creation form
  const [newCategoryName, setNewCategoryName] = useState('');

  // Product create/edit form
  const [editingProductId, setEditingProductId] = useState<string | null>(null);
  const [prodCategoryId, setProdCategoryId] = useState('');
  const [prodSku, setProdSku] = useState('');
  const [prodName, setProdName] = useState('');
  const [prodPrice, setProdPrice] = useState('');
  const [prodImageUrl, setProdImageUrl] = useState('');
  const [prodDesc, setProdDesc] = useState('');
  const [saving, setSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadAll = useCallback(async () => {
    if (!token || user?.role !== 'ADMIN') return;
    setLoading(true);
    setErrorMsg(null);
    try {
      const [cats, prods, inv, ords] = await Promise.all([
        fetchAdminCategories(token),
        fetchAdminProducts(token, 0, 50),
        fetchAdminInventory(token, 0, 100),
        fetchAdminOrders(token, orderFilter, 0, 30)
      ]);
      setCategories(cats);
      setProducts(prods.items);
      if (!prodCategoryId && cats.length > 0) {
        setProdCategoryId(cats[0].id);
      }
      const nextStockMap: Record<string, StockItem> = {};
      const nextInputs: Record<string, string> = {};
      for (const s of inv.items) {
        nextStockMap[s.productId] = s;
        nextInputs[s.productId] = String(s.availableQty);
      }
      for (const p of prods.items) {
        if (!(p.id in nextInputs)) {
          nextInputs[p.id] = '0';
        }
      }
      setStockMap(nextStockMap);
      setStockInputs(nextInputs);
      setOrders(ords.items);
    } catch (err) {
      setErrorMsg(err instanceof ApiError ? err.message : 'Failed to load admin data.');
    } finally {
      setLoading(false);
    }
  }, [token, user?.role, orderFilter, prodCategoryId]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const resetProductForm = () => {
    setEditingProductId(null);
    setProdSku('');
    setProdName('');
    setProdPrice('');
    setProdImageUrl('');
    setProdDesc('');
  };

  const handleCreateCategory = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token || !newCategoryName.trim()) return;
    setSaving(true);
    setErrorMsg(null);
    try {
      const created = await createAdminCategory(token, { name: newCategoryName.trim(), active: true });
      setNewCategoryName('');
      onNotice(`Category "${created.name}" created.`);
      onCatalogMutated();
      await loadAll();
    } catch (err) {
      setErrorMsg(err instanceof ApiError ? err.message : 'Unable to create category.');
    } finally {
      setSaving(false);
    }
  };

  const handleSaveProduct = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token) return;
    setSaving(true);
    setErrorMsg(null);
    try {
      const payload = {
        categoryId: prodCategoryId,
        sku: prodSku.trim(),
        name: prodName.trim(),
        priceAmount: Number(prodPrice),
        currency: 'EGP',
        imageUrl: prodImageUrl.trim() || undefined,
        description: prodDesc.trim() || undefined,
        active: true
      };
      if (editingProductId) {
        const updated = await updateAdminProduct(token, editingProductId, payload);
        onNotice(`Updated "${updated.name}".`);
      } else {
        const created = await createAdminProduct(token, payload);
        onNotice(`Created "${created.name}".`);
      }
      resetProductForm();
      onCatalogMutated();
      await loadAll();
    } catch (err) {
      setErrorMsg(err instanceof ApiError ? err.message : 'Unable to save product.');
    } finally {
      setSaving(false);
    }
  };

  const handleToggleProductStatus = async (product: Product) => {
    if (!token) return;
    try {
      const updated = await updateAdminProductStatus(token, product.id, !product.active);
      setProducts((prev) => prev.map((p) => (p.id === product.id ? updated : p)));
      onNotice(`${updated.name} is now ${updated.active ? 'active' : 'archived'}.`);
      onCatalogMutated();
    } catch (err) {
      onNotice(err instanceof ApiError ? err.message : 'Status update failed.');
    }
  };

  const handleSetStock = async (productId: string) => {
    if (!token) return;
    const parsed = Number(stockInputs[productId]);
    if (Number.isNaN(parsed)) {
      setErrorMsg('Enter a valid integer quantity.');
      return;
    }
    setErrorMsg(null);
    try {
      const saved = await setAdminStock(token, productId, parsed);
      setStockMap((prev) => ({ ...prev, [productId]: saved }));
      onNotice(`Stock updated to ${saved.availableQty}.`);
      onCatalogMutated();
    } catch (err) {
      setErrorMsg(err instanceof ApiError ? err.message : 'Unable to update stock.');
    }
  };

  const handleOrderTransition = async (orderId: string, nextStatus: OrderStatus) => {
    if (!token) return;
    setErrorMsg(null);
    try {
      const updated = await updateAdminOrderStatus(
        token,
        orderId,
        nextStatus,
        nextStatus === 'CANCELLED' ? 'Cancelled by admin' : undefined
      );
      setOrders((prev) => prev.map((o) => (o.id === orderId ? updated : o)));
      onNotice(`Order ${updated.orderNumber} moved to ${updated.status}.`);
      if (nextStatus === 'CANCELLED') {
        onCatalogMutated();
      }
    } catch (err) {
      setErrorMsg(err instanceof ApiError ? err.message : 'Order transition failed.');
    }
  };

  if (!token || user?.role !== 'ADMIN') {
    return (
      <section className="page-section">
        <div className="container">
          <div className="state-panel">
            <ShieldAlert size={38} color="var(--danger)" style={{ marginInline: 'auto' }} />
            <h3>Admin access required</h3>
            <p>Sign in with an ADMIN account to manage catalog, stock levels, and orders.</p>
            <button type="button" className="btn-primary" onClick={onBackToStore}>
              Back to Storefront
            </button>
          </div>
        </div>
      </section>
    );
  }

  return (
    <section className="page-section">
      <div className="container">
        <div className="page-header-row">
          <div>
            <button type="button" className="btn-link" onClick={onBackToStore}>
              <ArrowLeft size={15} />
              <span>Back to Storefront</span>
            </button>
            <h1 className="page-title">Admin Operations</h1>
            <p className="page-subtitle">
              Manage categories, products, atomic inventory quantities, and order states.
            </p>
          </div>
          <button type="button" className="btn-ghost" onClick={loadAll} disabled={loading}>
            <RefreshCw size={15} />
            <span>Sync All</span>
          </button>
        </div>

        <div className="admin-tabs-row">
          <div className="category-pills" role="tablist" aria-label="Admin sections">
            {(
              [
                { id: 'catalog', label: 'Products & Categories', icon: PackagePlus },
                { id: 'inventory', label: 'Inventory Stock', icon: Boxes },
                { id: 'orders', label: 'Order Fulfillment', icon: Truck }
              ] as const
            ).map((item) => {
              const active = tab === item.id;
              const Icon = item.icon;
              return (
                <button
                  key={item.id}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  data-active={active}
                  className="category-pill"
                  onClick={() => setTab(item.id)}
                  style={{ display: 'inline-flex', alignItems: 'center', gap: '0.45rem' }}
                >
                  {active && (
                    <motion.span
                      layoutId="admin-tab-indicator"
                      className="category-pill-bg"
                      transition={{ type: 'spring', stiffness: 420, damping: 32 }}
                    />
                  )}
                  <Icon size={15} aria-hidden="true" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </div>
        </div>

        {errorMsg && (
          <div className="alert-banner error" role="alert" style={{ marginBlockEnd: '1.25rem' }}>
            <ShieldAlert size={16} />
            <span>{errorMsg}</span>
          </div>
        )}

        {tab === 'catalog' && (
          <div className="admin-grid">
            <div className="admin-panel">
              <h3>Add Category</h3>
              <form className="inline-form" onSubmit={handleCreateCategory}>
                <input
                  type="text"
                  required
                  value={newCategoryName}
                  onChange={(e) => setNewCategoryName(e.target.value)}
                  placeholder="e.g. Deskmats"
                />
                <button type="submit" className="btn-secondary" disabled={saving}>
                  <FolderPlus size={15} />
                  <span>Add</span>
                </button>
              </form>

              <hr className="panel-divider" />

              <h3>{editingProductId ? 'Edit Product' : 'Create Product'}</h3>
              <form className="auth-form" onSubmit={handleSaveProduct}>
                <label className="form-field">
                  <span>Category</span>
                  <select
                    value={prodCategoryId}
                    onChange={(e) => setProdCategoryId(e.target.value)}
                    required
                  >
                    {categories.map((cat) => (
                      <option key={cat.id} value={cat.id}>
                        {cat.name} {!cat.active ? '(Inactive)' : ''}
                      </option>
                    ))}
                  </select>
                </label>

                <div className="form-row-2">
                  <label className="form-field">
                    <span>SKU</span>
                    <input
                      type="text"
                      required
                      value={prodSku}
                      onChange={(e) => setProdSku(e.target.value)}
                      placeholder="DESK-MAT-01"
                    />
                  </label>
                  <label className="form-field">
                    <span>Price (EGP)</span>
                    <input
                      type="number"
                      step="0.01"
                      required
                      value={prodPrice}
                      onChange={(e) => setProdPrice(e.target.value)}
                      placeholder="650.00"
                    />
                  </label>
                </div>

                <label className="form-field">
                  <span>Product name</span>
                  <input
                    type="text"
                    required
                    value={prodName}
                    onChange={(e) => setProdName(e.target.value)}
                    placeholder="Merino Wool Deskpad"
                  />
                </label>

                <label className="form-field">
                  <span>Photo URL (optional)</span>
                  <input
                    type="text"
                    value={prodImageUrl}
                    onChange={(e) => setProdImageUrl(e.target.value)}
                    placeholder="/images/products/keyboard.jpg"
                  />
                </label>

                <label className="form-field">
                  <span>Description</span>
                  <input
                    type="text"
                    value={prodDesc}
                    onChange={(e) => setProdDesc(e.target.value)}
                    placeholder="Short product summary"
                  />
                </label>

                <div style={{ display: 'flex', gap: '0.6rem' }}>
                  <button type="submit" className="btn-primary" disabled={saving}>
                    <Check size={15} />
                    <span>{editingProductId ? 'Update Product' : 'Create Product'}</span>
                  </button>
                  {editingProductId && (
                    <button type="button" className="btn-ghost" onClick={resetProductForm}>
                      Cancel
                    </button>
                  )}
                </div>
              </form>
            </div>

            <div className="admin-panel">
              <h3>Catalog ({products.length})</h3>
              <div className="admin-table-list">
                {products.map((p) => (
                  <div key={p.id} className="admin-row">
                    <div>
                      <strong>{p.name}</strong>
                      <div className="admin-row-meta">
                        <span>{p.sku}</span> · <span>{p.categoryName}</span> ·{' '}
                        <span className="tabular-nums">{formatPrice(p.priceAmount, p.currency)}</span> ·{' '}
                        <span style={{ color: p.active ? 'var(--success)' : 'var(--warning)' }}>
                          {p.active ? 'Active' : 'Archived'}
                        </span>
                      </div>
                    </div>
                    <div style={{ display: 'flex', gap: '0.45rem' }}>
                      <button
                        type="button"
                        className="qty-btn"
                        title="Edit product"
                        onClick={() => {
                          setEditingProductId(p.id);
                          setProdCategoryId(p.categoryId);
                          setProdSku(p.sku);
                          setProdName(p.name);
                          setProdPrice(String(p.priceAmount));
                          setProdImageUrl(p.imageUrl ?? '');
                          setProdDesc(p.description ?? '');
                        }}
                      >
                        <Pencil size={14} />
                      </button>
                      <button
                        type="button"
                        className="btn-ghost"
                        style={{ height: '32px', paddingInline: '0.75rem', fontSize: '0.8rem' }}
                        onClick={() => handleToggleProductStatus(p)}
                      >
                        <Archive size={13} />
                        <span>{p.active ? 'Archive' : 'Activate'}</span>
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}

        {tab === 'inventory' && (
          <div className="admin-panel">
            <h3>Stock Control (Atomic Inventory DB)</h3>
            <div className="admin-table-list">
              {products.map((p) => {
                const stock = stockMap[p.id];
                return (
                  <div key={p.id} className="admin-row">
                    <div>
                      <strong>{p.name}</strong>
                      <div className="admin-row-meta">
                        <span>{p.sku}</span> · Current:{' '}
                        <strong className="tabular-nums">
                          {stock ? stock.availableQty : 0} units
                        </strong>
                      </div>
                    </div>
                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                      <input
                        type="number"
                        className="stock-qty-input tabular-nums"
                        value={stockInputs[p.id] ?? '0'}
                        onChange={(e) =>
                          setStockInputs((prev) => ({ ...prev, [p.id]: e.target.value }))
                        }
                        aria-label={`Stock quantity for ${p.name}`}
                      />
                      <button
                        type="button"
                        className="btn-primary"
                        style={{ height: '36px', paddingInline: '0.95rem', fontSize: '0.84rem' }}
                        onClick={() => handleSetStock(p.id)}
                      >
                        Save Qty
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {tab === 'orders' && (
          <div className="admin-panel">
            <div className="page-header-row" style={{ marginBlockEnd: '1rem' }}>
              <h3 style={{ margin: 0 }}>Customer Orders ({orders.length})</h3>
              <select
                className="sort-select"
                value={orderFilter}
                onChange={(e) => setOrderFilter(e.target.value as OrderStatus | '')}
                aria-label="Filter orders by status"
              >
                <option value="">All statuses</option>
                <option value="CONFIRMED">CONFIRMED</option>
                <option value="PROCESSING">PROCESSING</option>
                <option value="SHIPPED">SHIPPED</option>
                <option value="DELIVERED">DELIVERED</option>
                <option value="CANCELLED">CANCELLED</option>
              </select>
            </div>

            <div className="admin-table-list">
              {orders.length === 0 ? (
                <p style={{ color: 'var(--text-secondary)' }}>No orders found for this filter.</p>
              ) : (
                orders.map((order) => (
                  <div key={order.id} className="admin-row">
                    <div>
                      <strong className="tabular-nums">{order.orderNumber}</strong>{' '}
                      <span className={`order-status-badge status-${order.status.toLowerCase()}`}>
                        {order.status}
                      </span>
                      <div className="admin-row-meta">
                        <span>{order.shippingAddress.fullName}</span> ({order.shippingAddress.city}) ·{' '}
                        <strong className="tabular-nums">
                          {formatPrice(order.totalAmount, order.currency)}
                        </strong>
                      </div>
                    </div>

                    <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.45rem' }}>
                      {order.status === 'CONFIRMED' && (
                        <>
                          <button
                            type="button"
                            className="btn-primary"
                            style={{ height: '32px', paddingInline: '0.8rem', fontSize: '0.8rem' }}
                            onClick={() => handleOrderTransition(order.id, 'PROCESSING')}
                          >
                            Process
                          </button>
                          <button
                            type="button"
                            className="btn-danger-outline"
                            onClick={() => handleOrderTransition(order.id, 'CANCELLED')}
                          >
                            Cancel
                          </button>
                        </>
                      )}
                      {order.status === 'PROCESSING' && (
                        <>
                          <button
                            type="button"
                            className="btn-primary"
                            style={{ height: '32px', paddingInline: '0.8rem', fontSize: '0.8rem' }}
                            onClick={() => handleOrderTransition(order.id, 'SHIPPED')}
                          >
                            Ship
                          </button>
                          <button
                            type="button"
                            className="btn-danger-outline"
                            onClick={() => handleOrderTransition(order.id, 'CANCELLED')}
                          >
                            Cancel
                          </button>
                        </>
                      )}
                      {order.status === 'SHIPPED' && (
                        <button
                          type="button"
                          className="btn-primary"
                          style={{ height: '32px', paddingInline: '0.8rem', fontSize: '0.8rem' }}
                          onClick={() => handleOrderTransition(order.id, 'DELIVERED')}
                        >
                          Mark Delivered
                        </button>
                      )}
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>
        )}
      </div>
    </section>
  );
}
