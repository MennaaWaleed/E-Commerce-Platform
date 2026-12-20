import { CollectionPreview } from './components/CollectionPreview';
import { useCallback, useEffect, useRef, useState } from 'react';
import { CheckCircle2 } from 'lucide-react';
import { AnimatePresence, MotionConfig, motion, useScroll, useSpring } from 'motion/react';
import { Category, fetchCategories, fetchProducts, Product } from './api/catalog';
import { ApiError } from './api/client';
import {
  addCartItem,
  Cart,
  clearRemoteCart,
  fetchCart,
  Order,
  removeCartItem,
  updateCartItem
} from './api/orders';
import { AdminDashboard } from './components/AdminDashboard';
import { AuthModal, AuthTab } from './components/AuthModal';
import { CartDrawer, GuestCartItem } from './components/CartDrawer';
import { CatalogSection } from './components/CatalogSection';
import { CartFlight, FlyToCartLayer } from './components/FlyToCartLayer';
import { HeroSection } from './components/HeroSection';
import { LaunchShowcase } from './components/LaunchShowcase';
import { AppView, Navbar, ThemeMode } from './components/Navbar';
import { OrdersView } from './components/OrdersView';
import { ProductQuickView } from './components/ProductQuickView';
import { RecentlyViewed, useRecentViews } from './components/RecentlyViewed';
import { QuickCartDock } from './components/QuickCartDock';
import { useAuth } from './context/AuthContext';

export function App() {
  const { token, user, verifyToken, resendVerification } = useAuth();
  const isAdmin = user?.role === 'ADMIN';

  const [activeView, setActiveView] = useState<AppView>('storefront');
  const [categories, setCategories] = useState<Category[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [showcaseProducts, setShowcaseProducts] = useState<Product[]>([]);

  const [searchQuery, setSearchQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState('');
  const [sort, setSort] = useState('newest');

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadTick, setReloadTick] = useState(0);
  const [ordersTick, setOrdersTick] = useState(0);

  const [remoteCart, setRemoteCart] = useState<Cart | null>(null);
  const [guestItems, setGuestItems] = useState<GuestCartItem[]>([]);
  const [cartLoading, setCartLoading] = useState(false);
  const [cartOpen, setCartOpen] = useState(false);

  const [authOpen, setAuthOpen] = useState(false);
  const [authTab, setAuthTab] = useState<AuthTab>('login');
  const [justVerifiedEmail, setJustVerifiedEmail] = useState<string | null>(null);

  const [addedIds, setAddedIds] = useState<Set<string>>(new Set());
  const [quickViewProduct, setQuickViewProduct] = useState<Product | null>(null);
  const recent = useRecentViews(user?.id ?? 'guest');
  const openProduct = (product: Product) => {
    if (!isAdmin) recent.record(product.id);
    setQuickViewProduct(product);
  };
  const [toastMessage, setToastMessage] = useState<string | null>(null);
  const [flights, setFlights] = useState<CartFlight[]>([]);
  const [mergePulse, setMergePulse] = useState(0);
  const [lastAddedMeta, setLastAddedMeta] = useState<{ imageUrl: string | null; name: string } | null>(null);
  const [theme, setTheme] = useState<ThemeMode>(() => {
    const attr = document.documentElement.getAttribute('data-theme');
    if (attr === 'dark' || attr === 'light') return attr;
    return 'dark';
  });

  const guestItemsRef = useRef<GuestCartItem[]>([]);
  guestItemsRef.current = guestItems;

  const { scrollYProgress } = useScroll();
  const scrollScaleX = useSpring(scrollYProgress, { stiffness: 220, damping: 30, restDelta: 0.001 });

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme);
    try {
      localStorage.setItem('kinetic-theme', theme);
    } catch {
      // Ignore storage errors.
    }
  }, [theme]);

  const showToast = useCallback((message: string) => {
    setToastMessage(message);
  }, []);

  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const urlToken = params.get('token');
    if (!urlToken) return;

    window.history.replaceState({}, document.title, window.location.pathname);
    verifyToken(urlToken)
      .then((verified) => {
        setJustVerifiedEmail(verified.email);
        setAuthTab('login');
        setAuthOpen(true);
        showToast(`Email verified for ${verified.email}!`);
      })
      .catch((err) => {
        showToast(
          err instanceof ApiError
            ? err.message
            : 'Verification link is invalid or expired.'
        );
      });
  }, [verifyToken, showToast]);

  useEffect(() => {
    if (!toastMessage) return;
    const timer = window.setTimeout(() => setToastMessage(null), 2800);
    return () => window.clearTimeout(timer);
  }, [toastMessage]);

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedQuery(searchQuery), 220);
    return () => window.clearTimeout(timer);
  }, [searchQuery]);

  // Admin accounts operate the store and cannot access customer cart/orders.
  useEffect(() => {
    if (!isAdmin) return;
    setCartOpen(false);
    setRemoteCart(null);
    if (activeView === 'orders') {
      setActiveView('admin');
    }
  }, [isAdmin, activeView]);

  // Sync cart on login & merge any guest staged items (customers only)
  useEffect(() => {
    if (!token || isAdmin) {
      setRemoteCart(null);
      return;
    }
    let cancelled = false;
    const syncAndMerge = async () => {
      setCartLoading(true);
      try {
        const pendingGuest = guestItemsRef.current;
        if (pendingGuest.length > 0) {
          for (const g of pendingGuest) {
            try {
              await addCartItem(token, g.product.id, g.quantity);
            } catch {
              // Skip items that exceed stock or became inactive.
            }
          }
          if (!cancelled) setGuestItems([]);
        }
        const latestCart = await fetchCart(token);
        if (!cancelled) setRemoteCart(latestCart);
      } catch {
        // Ignore transient fetch errors here.
      } finally {
        if (!cancelled) setCartLoading(false);
      }
    };
    syncAndMerge();
    return () => {
      cancelled = true;
    };
  }, [token, isAdmin]);

  useEffect(() => {
    const controller = new AbortController();
    fetchCategories(controller.signal)
      .then(setCategories)
      .catch(() => {
        // Product fetch reports API connectivity issues.
      });
    return () => controller.abort();
  }, [reloadTick]);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError(null);

    fetchProducts(
      { q: debouncedQuery, categorySlug: selectedCategory, sort, page: 0, size: 12 },
      controller.signal
    )
      .then((res) => {
        setProducts(res.items);
        setTotalElements(res.totalElements);
        if (!selectedCategory && !debouncedQuery) setShowcaseProducts(res.items);
      })
      .catch((err: unknown) => {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        setError(err instanceof Error ? err.message : 'Unable to load storefront catalog.');
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      });

    return () => controller.abort();
  }, [debouncedQuery, selectedCategory, sort, reloadTick]);

  const markJustAdded = (productId: string) => {
    setAddedIds((prev) => new Set(prev).add(productId));
    window.setTimeout(() => {
      setAddedIds((prev) => {
        const next = new Set(prev);
        next.delete(productId);
        return next;
      });
    }, 1300);
  };

  const triggerCartFlight = (product: Product, sourceEl?: HTMLElement | null) => {
    setLastAddedMeta({ imageUrl: product.imageUrl ?? null, name: product.name });
    if (!sourceEl || window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      setMergePulse((n) => n + 1);
      return;
    }

    const src = sourceEl.getBoundingClientRect();
    if (src.width === 0 || src.height === 0) return;

    const dockEl = document.querySelector<HTMLElement>('[data-cart-dock-target="true"]');
    const endRect = dockEl
      ? dockEl.getBoundingClientRect()
      : {
          left: window.innerWidth - 74,
          top: window.innerHeight - 137,
          width: 50,
          height: 50
        };

    const id = `${product.id}-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
    setFlights((prev) => [
      ...prev,
      {
        id,
        imageUrl: product.imageUrl ?? null,
        name: product.name,
        startRect: { left: src.left, top: src.top, width: src.width, height: src.height },
        endRect: { left: endRect.left, top: endRect.top, width: endRect.width, height: endRect.height }
      }
    ]);
  };

  const handleAddProduct = async (product: Product, sourceEl?: HTMLElement | null) => {
    if (isAdmin) {
      showToast('Admin accounts manage the store and cannot place customer orders.');
      return;
    }
    triggerCartFlight(product, sourceEl);
    if (!token) {
      setGuestItems((prev) => {
        const existing = prev.find((i) => i.product.id === product.id);
        if (existing) {
          return prev.map((i) =>
            i.product.id === product.id ? { ...i, quantity: i.quantity + 1 } : i
          );
        }
        return [...prev, { product, quantity: 1 }];
      });
      markJustAdded(product.id);
      showToast(`Staged "${product.name}" in guest cart`);
      return;
    }

    setCartLoading(true);
    try {
      const updated = await addCartItem(token, product.id, 1);
      setRemoteCart(updated);
      markJustAdded(product.id);
      showToast(`Added "${product.name}" to cart`);
    } catch (err) {
      showToast(err instanceof ApiError ? err.message : 'Unable to add item to cart');
    } finally {
      setCartLoading(false);
    }
  };

  const handleUpdateRemoteQty = async (productId: string, qty: number) => {
    if (!token) return;
    setCartLoading(true);
    try {
      setRemoteCart(await updateCartItem(token, productId, qty));
    } catch (err) {
      showToast(err instanceof ApiError ? err.message : 'Unable to update quantity');
    } finally {
      setCartLoading(false);
    }
  };

  const handleRemoveRemote = async (productId: string) => {
    if (!token) return;
    setCartLoading(true);
    try {
      setRemoteCart(await removeCartItem(token, productId));
    } catch (err) {
      showToast(err instanceof ApiError ? err.message : 'Unable to remove item');
    } finally {
      setCartLoading(false);
    }
  };

  const handleClearCart = async () => {
    if (!token) {
      setGuestItems([]);
      return;
    }
    setCartLoading(true);
    try {
      setRemoteCart(await clearRemoteCart(token));
    } finally {
      setCartLoading(false);
    }
  };

  const handleResendVerification = async () => {
    if (!user?.email) return;
    try {
      const msg = await resendVerification(user.email);
      showToast(msg);
    } catch (err) {
      showToast(err instanceof ApiError ? err.message : 'Unable to resend verification email.');
    }
  };

  const handleOrderConfirmed = (order: Order) => {
    setRemoteCart((prev) => (prev ? { ...prev, items: [], totalItems: 0, subtotal: 0 } : null));
    setReloadTick((n) => n + 1);
    setOrdersTick((n) => n + 1);
    showToast(`Order ${order.orderNumber} confirmed!`);
  };

  const handleResetFilters = () => {
    setSearchQuery('');
    setDebouncedQuery('');
    setSelectedCategory('');
    setSort('newest');
  };

  const openCatalog = (category: string | null, query = '') => {
    setActiveView('storefront');
    setSelectedCategory(categories.find(c => c.name === category)?.slug ?? category?.toLowerCase() ?? '');
    setSearchQuery(query);
    if (!query) setDebouncedQuery('');
    requestAnimationFrame(() => document.getElementById('catalog')?.scrollIntoView());
  };
  const browseAll = () => openCatalog(null);

  const cartCount = token
    ? remoteCart?.totalItems ?? 0
    : guestItems.reduce((sum, item) => sum + item.quantity, 0);

  const cartSubtotal = token
    ? remoteCart?.subtotal ?? 0
    : guestItems.reduce((sum, item) => sum + item.product.priceAmount * item.quantity, 0);

  const dockFallbackProduct =
    lastAddedMeta ??
    (token
      ? (() => {
          const lastItem = remoteCart?.items?.[remoteCart.items.length - 1];
          if (!lastItem) return null;
          const match = products.find((p) => p.id === lastItem.productId);
          return { imageUrl: match?.imageUrl ?? null, name: lastItem.productName };
        })()
      : (() => {
          const lastGuest = guestItems[guestItems.length - 1];
          return lastGuest
            ? { imageUrl: lastGuest.product.imageUrl ?? null, name: lastGuest.product.name }
            : null;
        })());

  return (
    <MotionConfig reducedMotion="user">
      <motion.div className="scroll-progress-bar" style={{ scaleX: scrollScaleX }} aria-hidden="true" />

      <Navbar
        activeView={activeView}
        onNavigate={(view) => {
          setActiveView(view);
          window.scrollTo({ top: 0 });
        }}
        searchQuery={searchQuery}
        onBrowse={openCatalog}
        onSearchChange={query => openCatalog(null, query)}
        cartCount={cartCount}
        theme={theme}
        onToggleTheme={() => setTheme((t) => (t === 'dark' ? 'light' : 'dark'))}
        onOpenCart={() => setCartOpen(true)}
        onOpenAuth={(tab) => {
          setAuthTab(tab);
          setAuthOpen(true);
        }}
        onResendVerification={handleResendVerification}
      />

      <main>
        {activeView === 'storefront' && (
          <>
            <HeroSection products={showcaseProducts} onQuickView={openProduct} onBrowse={browseAll} />
            <CollectionPreview products={showcaseProducts} onQuickView={openProduct} onBrowse={browseAll} />

            <LaunchShowcase products={showcaseProducts.length > 0 ? showcaseProducts : products} />

            <CatalogSection
              categories={categories}
              products={products}
              totalElements={totalElements}
              selectedCategory={selectedCategory}
              onSelectCategory={setSelectedCategory}
              sort={sort}
              onSortChange={setSort}
              loading={loading}
              error={error}
              onRetry={() => setReloadTick((n) => n + 1)}
              onResetFilters={handleResetFilters}
              addedProductIds={addedIds}
              isAdmin={isAdmin}
              onAddProduct={handleAddProduct}
              onQuickView={openProduct}
              onOpenAdmin={() => setActiveView('admin')}
            />
            {!isAdmin && recent.ids.length > 0 && (
              <RecentlyViewed ids={recent.ids} products={products} loading={loading}
                onOpen={openProduct} onClear={recent.clear} />
            )}
          </>
        )}

        {activeView === 'orders' && (
          <OrdersView
            onBackToStore={() => setActiveView('storefront')}
            onOpenAuth={() => {
              setAuthTab('login');
              setAuthOpen(true);
            }}
            onNotice={(msg) => {
              showToast(msg);
              setReloadTick((n) => n + 1);
            }}
            refreshSignal={ordersTick}
          />
        )}

        {activeView === 'admin' && (
          <AdminDashboard
            onBackToStore={() => setActiveView('storefront')}
            onCatalogMutated={() => setReloadTick((n) => n + 1)}
            onNotice={showToast}
          />
        )}
      </main>

      <ProductQuickView
        product={quickViewProduct}
        justAdded={quickViewProduct ? addedIds.has(quickViewProduct.id) : false}
        isAdmin={isAdmin}
        onClose={() => setQuickViewProduct(null)}
        onAdd={handleAddProduct}
        onOpenAdmin={() => setActiveView('admin')}
      />

      <CartDrawer
        open={cartOpen}
        onClose={() => setCartOpen(false)}
        remoteCart={remoteCart}
        guestItems={guestItems}
        loading={cartLoading}
        onUpdateRemoteQty={handleUpdateRemoteQty}
        onRemoveRemote={handleRemoveRemote}
        onUpdateGuestQty={(id, qty) =>
          setGuestItems((prev) =>
            prev.map((i) => (i.product.id === id ? { ...i, quantity: qty } : i))
          )
        }
        onRemoveGuest={(id) =>
          setGuestItems((prev) => prev.filter((i) => i.product.id !== id))
        }
        onClearCart={handleClearCart}
        onOpenAuth={(tab) => {
          setCartOpen(false);
          setAuthTab(tab);
          setAuthOpen(true);
        }}
        onResendVerification={handleResendVerification}
        onOrderConfirmed={handleOrderConfirmed}
      />

      <AuthModal
        open={authOpen}
        initialTab={authTab}
        justVerifiedEmail={justVerifiedEmail}
        onClose={() => {
          setAuthOpen(false);
          setJustVerifiedEmail(null);
        }}
        onSuccessNotice={showToast}
      />

      <FlyToCartLayer
        flights={flights}
        onComplete={(id) => {
          setFlights((prev) => prev.filter((f) => f.id !== id));
          setMergePulse((n) => n + 1);
        }}
      />

      <QuickCartDock
        visible={!isAdmin && !cartOpen && !authOpen && (cartCount > 0 || flights.length > 0)}
        count={cartCount}
        subtotal={cartSubtotal}
        currency={remoteCart?.currency ?? 'EGP'}
        lastProduct={dockFallbackProduct}
        mergePulse={mergePulse}
        onOpenCart={() => setCartOpen(true)}
      />

      <AnimatePresence>
        {toastMessage && (
          <motion.div
            className="toast-banner"
            role="status"
            aria-live="polite"
            initial={{ opacity: 0, y: 18, scale: 0.95 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 12, scale: 0.96 }}
            transition={{ duration: 0.2 }}
          >
            <CheckCircle2 size={17} color="#58e1a8" aria-hidden="true" />
            <span>{toastMessage}</span>
          </motion.div>
        )}
      </AnimatePresence>
    </MotionConfig>
  );
}

export default App;
