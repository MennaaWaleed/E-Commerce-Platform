import { useEffect, useRef, useState } from 'react';
import { Menu, Moon, Search, Sun, User, X } from 'lucide-react';
import { motion } from 'motion/react';
import { useAuth } from '../context/AuthContext';
import './navbar-editorial.css';

export type ThemeMode = 'light' | 'dark';
export type AppView = 'storefront' | 'orders' | 'admin';
const sections = [null, 'Keyboards', 'Audio', 'Workspace'] as const;
type Panel = 'sections' | 'account' | 'search';

interface NavbarProps {
  activeView: AppView;
  onNavigate: (view: AppView) => void;
  onBrowse: (category: typeof sections[number]) => void;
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
  activeView, onNavigate, onBrowse, searchQuery, onSearchChange, cartCount,
  theme, onToggleTheme, onOpenCart, onOpenAuth, onResendVerification
}: NavbarProps) {
  const { user, logout } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const [panel, setPanel] = useState<Panel | null>(null);
  const header = useRef<HTMLElement>(null);
  const trigger = useRef<HTMLButtonElement | null>(null);

  useEffect(() => {
    if (!panel) return;
    const dismiss = (event: Event) => {
      if (!header.current?.contains(event.target as Node)) setPanel(null);
    };
    document.addEventListener('pointerdown', dismiss);
    document.addEventListener('focusin', dismiss);
    return () => {
      document.removeEventListener('pointerdown', dismiss);
      document.removeEventListener('focusin', dismiss);
    };
  }, [panel]);

  function disclosure(name: Panel) {
    return {
      'aria-expanded': panel === name,
      'aria-controls': panel === name ? 'store-' + name : undefined,
      onClick: (event: React.MouseEvent<HTMLButtonElement>) => {
        trigger.current = event.currentTarget;
        setPanel(panel === name ? null : name);
      }
    };
  }

  function closePanel() {
    trigger.current?.focus();
    setPanel(null);
  }

  function run(action: () => void) {
    setPanel(null);
    action();
  }

  const links = sections.map(category => (
    <button key={category ?? 'all'} onClick={() => run(() => onBrowse(category))}>
      {category ?? 'Shop all'}
    </button>
  ));

  return (
    <header
      ref={header}
      className="store-bar"
      onKeyDown={event => {
        if (panel && event.key === 'Escape') {
          event.preventDefault();
          closePanel();
        }
      }}
    >
      <button className="store-menu" aria-label="Store sections" {...disclosure('sections')}>
        {panel === 'sections' ? <X size={21} /> : <Menu size={21} />}
      </button>
      {panel === 'sections' && (
        <nav className="store-dropdown store-mobile" id="store-sections" aria-label="Store sections">
          {links}
        </nav>
      )}
      <a
        href="#top"
        className="store-logo"
        onClick={event => {
          event.preventDefault();
          run(() => onNavigate('storefront'));
        }}
      >
        <svg viewBox="0 0 164 23" role="img" aria-label="KINETIC">
          <g fill="currentColor" transform="translate(7 1) skewX(-18)">
            <path d="M0 0h8v8L17 0h8L15 10l8 11h-10L8 13v8H0ZM27 0h8v21h-8ZM37 0h8l9 11V0h7v21h-8L44 10v11h-7ZM63 0h21v5H71v3h12v5H71v3h13v5H63ZM85 0h24v6h-8v15h-8V6h-8ZM110 0h8v21h-8Z" />
            <path d="M146 9h-8c-.6-2.5-2.2-3.5-5-3.5-3.3 0-5.2 1.9-5.2 5s1.9 5 5.2 5c2.8 0 4.4-1 5-3.5h8c-.6 6.5-5.3 9.5-13.3 9.5-8.6 0-13-3.8-13-11s4.4-11 13-11c8 0 12.7 3 13.3 9.5Z" />
            <path fill="#ff6500" d="M150 0h7l-3 21h-7Z" />
          </g>
        </svg>
      </a>
      <nav className="store-sections" aria-label="Store sections">{links}</nav>
      <div className="store-actions">
        {activeView === 'storefront' && (
          <>
            <button aria-label="Search products" {...disclosure('search')}>
              {panel === 'search' ? <X size={20} /> : <Search size={19} />}
            </button>
            {panel === 'search' && (
              <form
                role="search"
                className="store-dropdown store-search"
                id="store-search"
                onSubmit={event => {
                  event.preventDefault();
                  onSearchChange(searchQuery);
                  closePanel();
                }}
              >
                <input
                  type="search" autoFocus value={searchQuery}
                  onChange={event => onSearchChange(event.target.value)}
                  placeholder="Search products" aria-label="Search products"
                />
                <button type="submit">Search</button>
              </form>
            )}
          </>
        )}
        <button
          type="button"
          aria-label="Dark mode"
          aria-pressed={theme === 'dark'}
          title={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'}
          onClick={() => run(onToggleTheme)}
        >
          {theme === 'dark' ? <Sun size={19} aria-hidden="true" /> : <Moon size={19} aria-hidden="true" />}
        </button>
        <button className="store-account" aria-label="Account" {...disclosure('account')}>
          <User aria-hidden="true" size={20} /><span>Account</span>
        </button>
        {panel === 'account' && (
          <div className="store-dropdown" id="store-account">
            {user ? (
              <strong>{user.fullName}</strong>
            ) : (
              <button onClick={() => run(() => onOpenAuth('login'))}>Sign in</button>
            )}
            {user && !user.emailVerified && (
              <button onClick={() => run(onResendVerification)}>Resend verification link</button>
            )}
            <button onClick={() => run(() => onNavigate(isAdmin ? 'admin' : 'orders'))}>
              {isAdmin ? 'Admin' : 'Orders'}
            </button>
            {user && <button onClick={() => run(logout)}>Sign out</button>}
          </div>
        )}
        {!isAdmin && (
          <button onClick={() => run(onOpenCart)} aria-label={`Shopping cart with ${cartCount} items`}>
            Bag&nbsp;(<motion.span
              className="tabular-nums" key={cartCount}
              initial={{ y: -4, opacity: 0 }} animate={{ y: 0, opacity: 1 }}
            >{cartCount}</motion.span>)
          </button>
        )}
      </div>
    </header>
  );
}
