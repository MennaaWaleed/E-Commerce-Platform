import { useEffect, useState } from 'react';
import { CheckCircle2, KeyRound, MailCheck, ShieldAlert, X } from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

export type AuthTab = 'login' | 'register';

interface AuthModalProps {
  open: boolean;
  initialTab: AuthTab;
  justVerifiedEmail?: string | null;
  onClose: () => void;
  onSuccessNotice: (message: string) => void;
}

export function AuthModal({
  open,
  initialTab,
  justVerifiedEmail = null,
  onClose,
  onSuccessNotice
}: AuthModalProps) {
  const { user, needsTokenRefreshAfterVerify, login, register } = useAuth();

  const [tab, setTab] = useState<AuthTab>(initialTab);
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [fullName, setFullName] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setTab(initialTab);
    if (justVerifiedEmail) {
      setEmail(justVerifiedEmail);
    } else if (user?.email && !email) {
      setEmail(user.email);
    }
    setErrorMsg(null);
  }, [open, initialTab, justVerifiedEmail, user, email]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setErrorMsg(null);

    try {
      if (tab === 'login') {
        const res = await login(email.trim(), password);
        onSuccessNotice(`Welcome back, ${res.user.fullName}`);
        onClose();
      } else {
        const res = await register(email.trim(), password, fullName.trim());
        onSuccessNotice(
          `Welcome, ${res.user.fullName}! Click the verification link sent to your email to unlock checkout.`
        );
        onClose();
      }
    } catch (err) {
      if (err instanceof ApiError) {
        const detail = err.details ? Object.values(err.details)[0] : null;
        setErrorMsg(detail || err.message);
      } else {
        setErrorMsg('Unable to complete request. Check API Gateway connection.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AnimatePresence>
      {open && (
        <motion.div
          className="modal-backdrop"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          onClick={onClose}
        >
          <motion.div
            className="auth-modal-card"
            role="dialog"
            aria-modal="true"
            aria-labelledby="auth-modal-title"
            initial={{ opacity: 0, y: 24, scale: 0.96 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 16, scale: 0.97 }}
            transition={{ type: 'spring', stiffness: 360, damping: 28 }}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="auth-modal-header">
              <div>
                <h2 id="auth-modal-title" style={{ margin: 0, fontFamily: 'var(--font-display)' }}>
                  {tab === 'login' ? 'Sign in to KINETIC' : 'Create your account'}
                </h2>
                <p className="auth-modal-sub">
                  {tab === 'login'
                    ? 'Access your synced cart, checkout, and orders.'
                    : 'We will email you a verification link so you can complete checkout.'}
                </p>
              </div>
              <button
                type="button"
                className="modal-close"
                onClick={onClose}
                aria-label="Close authentication modal"
              >
                <X size={16} />
              </button>
            </div>

            <div className="auth-tabs" role="tablist" aria-label="Authentication mode">
              {(
                [
                  { id: 'login', label: 'Sign In' },
                  { id: 'register', label: 'Create Account' }
                ] as const
              ).map((item) => {
                const active = tab === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    role="tab"
                    aria-selected={active}
                    className="auth-tab"
                    data-active={active}
                    onClick={() => {
                      setTab(item.id);
                      setErrorMsg(null);
                    }}
                  >
                    {active && (
                      <motion.span
                        layoutId="auth-tab-indicator"
                        className="auth-tab-bg"
                        transition={{ type: 'spring', stiffness: 420, damping: 32 }}
                      />
                    )}
                    <span>{item.label}</span>
                  </button>
                );
              })}
            </div>

            {justVerifiedEmail && tab === 'login' && (
              <div className="alert-banner success" role="status">
                <CheckCircle2 size={16} />
                <span>Email verified for {justVerifiedEmail}! Sign in to activate checkout.</span>
              </div>
            )}

            {!justVerifiedEmail && needsTokenRefreshAfterVerify && tab === 'login' && (
              <div className="alert-banner info">
                <MailCheck size={16} />
                <span>Your email is verified — sign in once to refresh your session.</span>
              </div>
            )}

            {errorMsg && (
              <div className="alert-banner error" role="alert">
                <ShieldAlert size={16} />
                <span>{errorMsg}</span>
              </div>
            )}

            <form className="auth-form" onSubmit={handleSubmit}>
              {tab === 'register' && (
                <label className="form-field">
                  <span>Full name</span>
                  <input
                    type="text"
                    required
                    value={fullName}
                    onChange={(e) => setFullName(e.target.value)}
                    placeholder="Sara Ali"
                    autoComplete="name"
                  />
                </label>
              )}

              <label className="form-field">
                <span>Email address</span>
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="you@example.com"
                  autoComplete="email"
                />
              </label>

              <label className="form-field">
                <span>Password</span>
                <input
                  type="password"
                  required
                  minLength={8}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Minimum 8 characters"
                  autoComplete={tab === 'login' ? 'current-password' : 'new-password'}
                />
              </label>

              <div className="auth-actions">
                <button
                  type="submit"
                  className="btn-primary"
                  style={{ width: '100%', justifyContent: 'center' }}
                  disabled={submitting}
                >
                  <KeyRound size={16} aria-hidden="true" />
                  <span>
                    {submitting
                      ? 'Working...'
                      : tab === 'login'
                      ? 'Sign In'
                      : 'Create Account'}
                  </span>
                </button>
              </div>
            </form>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
