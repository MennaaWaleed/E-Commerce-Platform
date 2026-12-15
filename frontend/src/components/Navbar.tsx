import {
  LogOut,
  Moon,
  Package,
  Search,
  Shield,
  ShoppingBag,
  Sparkles,
  Sun,
  User
} from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { useAuth } from '../context/AuthContext';

export type ThemeMode = 'light' | 'dark';
export type AppView = 'storefront' | 'orders' | 'admin';

interface NavbarProps {
  activeView: AppView;
  onNavigate: (view: AppView) => void;
  searchQuery: string;
  onSearchChange: (value: string) => void;
  cartCount: number;
  theme: ThemeMode;
  onToggleTheme: () => void;
  onOpenCart: () => void;
  onOpenAuth: (tab: 'login' | 'register') => void;
  onResendVerification: () => void;
}

export function Navbar({
  activeView,
  onNavigate,
  searchQuery,
  onSearchChange,
  cartCount,
  theme,
  onToggleTheme,
  onOpenCart,
  onOpenAuth,
  onResendVerification
}: NavbarProps) {
  const { user, logout } = useAuth();
  const isDark = theme === 'dark';

  return (
    <motion.header
      className="navbar"
      initial={{ y: -20, opacity: 0 }}
      animate={{ y: 0, opacity: 1 }}
      transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
    >
      <div className="container navbar-inner">
        <a
          href="#top"
          className="brand"
          onClick={(e) => {
            e.preventDefault();
            onNavigate('storefront');
          }}
        >
          <span className="brand-mark" aria-hidden="true">
            <Sparkles size={17} />
          </span>
          <span>KINETIC</span>
        </a>

        {activeView === 'storefront' && (
          <div className="nav-search" role="search">
            <Search size={17} className="nav-search-icon" aria-hidden="true" />
            <input
              type="search"
              value={searchQuery}
              onChange={(e) => onSearchChange(e.target.value)}
              placeholder="Search keyboards, audio, accessories..."
              aria-label="Search products"
            />
          </div>
        )}

        <nav className="nav-actions" aria-label="Primary actions">
          <motion.button
            type="button"
            className="btn-theme"
            whileHover={{ scale: 1.05 }}
            whileTap={{ scale: 0.92 }}
            onClick={onToggleTheme}
            aria-label={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
            aria-pressed={isDark}
            title={isDark ? 'Light mode' : 'Dark mode'}
          >
            <AnimatePresence mode="wait" initial={false}>
              <motion.span
                key={theme}
                initial={{ rotate: -60, scale: 0.6, opacity: 0 }}
                animate={{ rotate: 0, scale: 1, opacity: 1 }}
                exit={{ rotate: 60, scale: 0.6, opacity: 0 }}
                transition={{ duration: 0.2, ease: 'easeOut' }}
                style={{ display: 'inline-grid', placeItems: 'center' }}
              >
                {isDark ? <Sun size={17} aria-hidden="true" /> : <Moon size={17} aria-hidden="true" />}
              </motion.span>
            </AnimatePresence>
          </motion.button>

          <button
            type="button"
            className={`btn-ghost ${activeView === 'orders' ? 'is-active' : ''}`}
            onClick={() => onNavigate('orders')}
          >
            <Package size={15} aria-hidden="true" />
            <span>Orders</span>
          </button>

          {user?.role === 'ADMIN' && (
            <button
              type="button"
              className={`btn-ghost ${activeView === 'admin' ? 'is-active' : ''}`}
              onClick={() => onNavigate('admin')}
            >
              <Shield size={15} aria-hidden="true" />
              <span>Admin</span>
            </button>
          )}

          {user ? (
            <div className="user-pill-group">
              {!user.emailVerified && (
                <button
                  type="button"
                  className="verify-chip"
                  onClick={onResendVerification}
                  title="Resend email verification link"
                >
                  Resend Verify Link
                </button>
              )}
              <span className="user-chip" title={user.email}>
                <User size={14} aria-hidden="true" />
                <span>{user.fullName.split(' ')[0]}</span>
              </span>
              <button
                type="button"
                className="btn-theme"
                onClick={logout}
                aria-label="Sign out"
                title="Sign out"
              >
                <LogOut size={15} aria-hidden="true" />
              </button>
            </div>
          ) : (
            <motion.button
              type="button"
              className="btn-ghost"
              whileHover={{ scale: 1.02 }}
              whileTap={{ scale: 0.97 }}
              onClick={() => onOpenAuth('login')}
            >
              <User size={16} aria-hidden="true" />
              <span>Sign in</span>
            </motion.button>
          )}

          <motion.button
            type="button"
            className="btn-cart"
            whileHover={{ scale: 1.03 }}
            whileTap={{ scale: 0.96 }}
            onClick={onOpenCart}
            aria-label={`Shopping cart with ${cartCount} items`}
          >
            <ShoppingBag size={16} aria-hidden="true" />
            <span>Cart</span>
            <AnimatePresence mode="popLayout">
              <motion.span
                key={cartCount}
                className="cart-badge tabular-nums"
                initial={{ scale: 0.5, opacity: 0 }}
                animate={{ scale: 1, opacity: 1 }}
                exit={{ scale: 0.5, opacity: 0 }}
                transition={{ type: 'spring', stiffness: 450, damping: 22 }}
              >
                {cartCount}
              </motion.span>
            </AnimatePresence>
          </motion.button>
        </nav>
      </div>
    </motion.header>
  );
}
