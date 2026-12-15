import { useEffect, useState } from 'react';
import {
  CheckCircle2,
  LogIn,
  MailWarning,
  Minus,
  Plus,
  ShieldCheck,
  ShoppingBag,
  Trash2,
  X
} from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { formatPrice, Product } from '../api/catalog';
import { ApiError } from '../api/client';
import { Cart, checkoutOrder, Order, ShippingAddress } from '../api/orders';
import { useAuth } from '../context/AuthContext';

export interface GuestCartItem {
  product: Product;
  quantity: number;
}

interface CartDrawerProps {
  open: boolean;
  onClose: () => void;
  remoteCart: Cart | null;
  guestItems: GuestCartItem[];
  loading: boolean;
  onUpdateRemoteQty: (productId: string, qty: number) => Promise<void>;
  onRemoveRemote: (productId: string) => Promise<void>;
  onUpdateGuestQty: (productId: string, qty: number) => void;
  onRemoveGuest: (productId: string) => void;
  onClearCart: () => Promise<void>;
  onOpenAuth: (tab: 'login' | 'register') => void;
  onResendVerification: () => Promise<void>;
  onOrderConfirmed: (order: Order) => void;
}

export function CartDrawer({
  open,
  onClose,
  remoteCart,
  guestItems,
  loading,
  onUpdateRemoteQty,
  onRemoveRemote,
  onUpdateGuestQty,
  onRemoveGuest,
  onClearCart,
  onOpenAuth,
  onResendVerification,
  onOrderConfirmed
}: CartDrawerProps) {
  const { user, token, needsTokenRefreshAfterVerify } = useAuth();

  const [address, setAddress] = useState<ShippingAddress>({
    fullName: '',
    phone: '',
    street: '',
    city: 'Cairo',
    governorate: 'Cairo',
    notes: ''
  });
  const [idempotencyKey, setIdempotencyKey] = useState(() => crypto.randomUUID());
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [confirmedOrder, setConfirmedOrder] = useState<Order | null>(null);

  useEffect(() => {
    if (!user) return;
    setAddress((prev) => ({
      ...prev,
      fullName: prev.fullName || user.fullName || '',
      phone: prev.phone || user.phone || ''
    }));
  }, [user]);

  useEffect(() => {
    if (!open) {
      setErrorMsg(null);
    }
  }, [open]);

  const itemsCount = token
    ? remoteCart?.totalItems ?? 0
    : guestItems.reduce((sum, item) => sum + item.quantity, 0);

  const subtotal = token
    ? remoteCart?.subtotal ?? 0
    : guestItems.reduce((sum, item) => sum + item.product.priceAmount * item.quantity, 0);

  const currency = token ? remoteCart?.currency ?? 'EGP' : 'EGP';
  const canCheckout = Boolean(token && user?.emailVerified && !needsTokenRefreshAfterVerify);

  const handleAddressChange = (field: keyof ShippingAddress, value: string) => {
    setAddress((prev) => ({ ...prev, [field]: value }));
    setIdempotencyKey(crypto.randomUUID());
  };

  const handleCheckout = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token) {
      onOpenAuth('login');
      return;
    }
    setSubmitting(true);
    setErrorMsg(null);
    try {
      const order = await checkoutOrder(token, idempotencyKey, address);
      setConfirmedOrder(order);
      setIdempotencyKey(crypto.randomUUID());
      onOrderConfirmed(order);
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.code === 'EMAIL_NOT_VERIFIED') {
          setErrorMsg('Verify your email and refresh sign-in before placing an order.');
        } else {
          const detail = err.details ? Object.values(err.details)[0] : null;
          setErrorMsg(detail || err.message);
        }
      } else {
        setErrorMsg('Checkout failed. Please try again.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AnimatePresence>
      {open && (
        <motion.div
          className="drawer-backdrop"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          onClick={onClose}
        >
          <motion.aside
            className="drawer-panel"
            role="dialog"
            aria-modal="true"
            aria-label="Shopping cart and checkout"
            initial={{ x: '100%' }}
            animate={{ x: 0 }}
            exit={{ x: '100%' }}
            transition={{ type: 'spring', stiffness: 340, damping: 32 }}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="drawer-header">
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem' }}>
                <ShoppingBag size={19} />
                <h2 style={{ margin: 0, fontFamily: 'var(--font-display)', fontSize: '1.2rem' }}>
                  Cart ({itemsCount})
                </h2>
              </div>
              <button type="button" className="modal-close" onClick={onClose} aria-label="Close cart">
                <X size={16} />
              </button>
            </div>

            <div className="drawer-body">
              {confirmedOrder ? (
                <motion.div
                  className="checkout-success-card"
                  initial={{ opacity: 0, scale: 0.96 }}
                  animate={{ opacity: 1, scale: 1 }}
                >
                  <CheckCircle2 size={42} color="var(--success)" />
                  <h3>Order Confirmed!</h3>
                  <p>
                    Order <strong className="tabular-nums">{confirmedOrder.orderNumber}</strong> is{' '}
                    <strong>{confirmedOrder.status}</strong> for{' '}
                    <strong className="tabular-nums">
                      {formatPrice(confirmedOrder.totalAmount, confirmedOrder.currency)}
                    </strong>
                    .
                  </p>
                  <button
                    type="button"
                    className="btn-primary"
                    onClick={() => {
                      setConfirmedOrder(null);
                      onClose();
                    }}
                  >
                    Done
                  </button>
                </motion.div>
              ) : itemsCount === 0 ? (
                <div className="drawer-empty">
                  <ShoppingBag size={36} color="var(--text-muted)" />
                  <h3>Your cart is empty</h3>
                  <p>Add products from the catalog to check out with atomic stock locking.</p>
                </div>
              ) : (
                <>
                  <div className="drawer-items">
                    {token
                      ? remoteCart?.items.map((item) => (
                          <div key={item.productId} className="drawer-item">
                            <div className="drawer-item-info">
                              <strong>{item.productName}</strong>
                              <span className="tabular-nums">
                                {formatPrice(item.unitPrice, item.currency)} × {item.quantity} ={' '}
                                <strong>{formatPrice(item.lineTotal, item.currency)}</strong>
                              </span>
                            </div>
                            <div className="qty-controls">
                              <button
                                type="button"
                                className="qty-btn"
                                disabled={loading || item.quantity <= 1}
                                onClick={() => onUpdateRemoteQty(item.productId, item.quantity - 1)}
                                aria-label={`Decrease quantity for ${item.productName}`}
                              >
                                <Minus size={14} />
                              </button>
                              <span className="tabular-nums">{item.quantity}</span>
                              <button
                                type="button"
                                className="qty-btn"
                                disabled={loading}
                                onClick={() => onUpdateRemoteQty(item.productId, item.quantity + 1)}
                                aria-label={`Increase quantity for ${item.productName}`}
                              >
                                <Plus size={14} />
                              </button>
                              <button
                                type="button"
                                className="qty-btn danger"
                                disabled={loading}
                                onClick={() => onRemoveRemote(item.productId)}
                                aria-label={`Remove ${item.productName}`}
                              >
                                <Trash2 size={14} />
                              </button>
                            </div>
                          </div>
                        ))
                      : guestItems.map((item) => (
                          <div key={item.product.id} className="drawer-item">
                            <div className="drawer-item-info">
                              <strong>{item.product.name}</strong>
                              <span className="tabular-nums">
                                {formatPrice(item.product.priceAmount, item.product.currency)} ×{' '}
                                {item.quantity}
                              </span>
                            </div>
                            <div className="qty-controls">
                              <button
                                type="button"
                                className="qty-btn"
                                disabled={item.quantity <= 1}
                                onClick={() => onUpdateGuestQty(item.product.id, item.quantity - 1)}
                                aria-label={`Decrease quantity for ${item.product.name}`}
                              >
                                <Minus size={14} />
                              </button>
                              <span className="tabular-nums">{item.quantity}</span>
                              <button
                                type="button"
                                className="qty-btn"
                                onClick={() => onUpdateGuestQty(item.product.id, item.quantity + 1)}
                                aria-label={`Increase quantity for ${item.product.name}`}
                              >
                                <Plus size={14} />
                              </button>
                              <button
                                type="button"
                                className="qty-btn danger"
                                onClick={() => onRemoveGuest(item.product.id)}
                                aria-label={`Remove ${item.product.name}`}
                              >
                                <Trash2 size={14} />
                              </button>
                            </div>
                          </div>
                        ))}
                  </div>

                  <div className="drawer-subtotal">
                    <div>
                      <span>Subtotal</span>
                      <strong className="tabular-nums">{formatPrice(subtotal, currency)}</strong>
                    </div>
                    <button type="button" className="btn-link" onClick={onClearCart}>
                      Clear cart
                    </button>
                  </div>

                  {!token ? (
                    <div className="alert-banner info">
                      <LogIn size={16} />
                      <span>Sign in to sync your cart with order-service and complete checkout.</span>
                      <button
                        type="button"
                        className="btn-primary"
                        style={{ marginInlineStart: 'auto', height: '34px', paddingInline: '0.9rem' }}
                        onClick={() => onOpenAuth('login')}
                      >
                        Sign in
                      </button>
                    </div>
                  ) : !canCheckout ? (
                    <div className="alert-banner warning">
                      <MailWarning size={16} />
                      <span>
                        {needsTokenRefreshAfterVerify
                          ? 'Email verified! Sign in once to refresh your session for checkout.'
                          : 'Please click the verification link sent to your email before checkout.'}
                      </span>
                      <button
                        type="button"
                        className="btn-secondary"
                        style={{ marginInlineStart: 'auto', height: '34px', paddingInline: '0.85rem' }}
                        onClick={() =>
                          needsTokenRefreshAfterVerify
                            ? onOpenAuth('login')
                            : void onResendVerification()
                        }
                      >
                        {needsTokenRefreshAfterVerify ? 'Sign in again' : 'Resend link'}
                      </button>
                    </div>
                  ) : null}

                  {errorMsg && (
                    <div className="alert-banner error" role="alert">
                      <span>{errorMsg}</span>
                    </div>
                  )}

                  {token && (
                    <form className="checkout-form" onSubmit={handleCheckout}>
                      <h3 style={{ margin: '0.25rem 0', fontFamily: 'var(--font-display)', fontSize: '1rem' }}>
                        Cash-on-Delivery Shipping
                      </h3>

                      <div className="form-row-2">
                        <label className="form-field">
                          <span>Recipient name</span>
                          <input
                            type="text"
                            required
                            value={address.fullName}
                            onChange={(e) => handleAddressChange('fullName', e.target.value)}
                            placeholder="Sara Ali"
                          />
                        </label>
                        <label className="form-field">
                          <span>Phone</span>
                          <input
                            type="tel"
                            required
                            value={address.phone}
                            onChange={(e) => handleAddressChange('phone', e.target.value)}
                            placeholder="01012345678"
                          />
                        </label>
                      </div>

                      <label className="form-field">
                        <span>Street address</span>
                        <input
                          type="text"
                          required
                          value={address.street}
                          onChange={(e) => handleAddressChange('street', e.target.value)}
                          placeholder="10 Nile Corniche, Maadi"
                        />
                      </label>

                      <div className="form-row-2">
                        <label className="form-field">
                          <span>City</span>
                          <input
                            type="text"
                            required
                            value={address.city}
                            onChange={(e) => handleAddressChange('city', e.target.value)}
                          />
                        </label>
                        <label className="form-field">
                          <span>Governorate</span>
                          <input
                            type="text"
                            value={address.governorate ?? ''}
                            onChange={(e) => handleAddressChange('governorate', e.target.value)}
                          />
                        </label>
                      </div>

                      <button
                        type="submit"
                        className="btn-primary"
                        style={{ width: '100%', justifyContent: 'center', marginTop: '0.35rem' }}
                        disabled={submitting || !canCheckout}
                      >
                        <ShieldCheck size={17} aria-hidden="true" />
                        <span>
                          {submitting
                            ? 'Reserving & Confirming...'
                            : `Place COD Order · ${formatPrice(subtotal, currency)}`}
                        </span>
                      </button>
                    </form>
                  )}
                </>
              )}
            </div>
          </motion.aside>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
