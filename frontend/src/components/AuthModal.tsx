import { useEffect, useMemo, useRef, useState } from 'react';
import {
  Check,
  CheckCircle2,
  Circle,
  ExternalLink,
  Eye,
  EyeOff,
  KeyRound,
  MailCheck,
  RefreshCw,
  ShieldAlert,
  X
} from 'lucide-react';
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

const PHONE_PATTERN = /^\+?[0-9\s\-()]{8,20}$/;

function evaluatePasswordRules(pw: string) {
  return [
    { id: 'length', label: 'At least 8 characters', met: pw.length >= 8 },
    { id: 'upper', label: 'At least 1 uppercase letter (A-Z)', met: /[A-Z]/.test(pw) },
    { id: 'lower', label: 'At least 1 lowercase letter (a-z)', met: /[a-z]/.test(pw) },
    { id: 'digit', label: 'At least 1 number (0-9)', met: /\d/.test(pw) },
    { id: 'special', label: 'At least 1 special character (!@#$...)', met: /[^A-Za-z0-9]/.test(pw) }
  ];
}

export function AuthModal({
  open,
  initialTab,
  justVerifiedEmail = null,
  onClose,
  onSuccessNotice
}: AuthModalProps) {
  const { user, needsTokenRefreshAfterVerify, login, register, resendVerification } = useAuth();

  const [tab, setTab] = useState<AuthTab>(initialTab);
  const [fullName, setFullName] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [pendingConfirmEmail, setPendingConfirmEmail] = useState<string | null>(null);
  const [resending, setResending] = useState(false);
  const [resendInfo, setResendInfo] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const wasOpenRef = useRef(false);

  // Initialize modal tab/state ONLY when transitioning closed -> open,
  // never when the user types into controlled inputs like `email`.
  useEffect(() => {
    if (open && !wasOpenRef.current) {
      setTab(initialTab);
      setPendingConfirmEmail(null);
      setResendInfo(null);
      setErrorMsg(null);
      setPassword('');
      setConfirmPassword('');
      setShowPassword(false);
      setShowConfirmPassword(false);
      if (justVerifiedEmail) {
        setEmail(justVerifiedEmail);
      } else if (user?.email) {
        setEmail(user.email);
      }
    }
    wasOpenRef.current = open;
  }, [open, initialTab, justVerifiedEmail, user]);

  useEffect(() => {
    if (open && justVerifiedEmail) {
      setTab('login');
      setPendingConfirmEmail(null);
      setEmail(justVerifiedEmail);
    }
  }, [open, justVerifiedEmail]);

  const passwordRules = useMemo(() => evaluatePasswordRules(password), [password]);
  const isPasswordStrong = passwordRules.every((r) => r.met);
  const passwordsMatch = password.length > 0 && password === confirmPassword;

  const handleTabSwitch = (nextTab: AuthTab) => {
    setTab(nextTab);
    setErrorMsg(null);
  };

  const handleResend = async () => {
    if (!pendingConfirmEmail) return;
    setResending(true);
    setResendInfo(null);
    setErrorMsg(null);
    try {
      const msg = await resendVerification(pendingConfirmEmail);
      setResendInfo(msg || 'A fresh confirmation link has been sent to your email.');
    } catch (err) {
      setErrorMsg(err instanceof ApiError ? err.message : 'Could not resend confirmation email.');
    } finally {
      setResending(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    const trimmedEmail = email.trim();
    if (tab === 'register') {
      if (!PHONE_PATTERN.test(phone.trim())) {
        setErrorMsg('Please enter a valid phone number (8 to 20 digits, e.g. +20 101 234 5678).');
        return;
      }
      if (!isPasswordStrong) {
        setErrorMsg('Please meet all strong password requirements before continuing.');
        return;
      }
      if (password !== confirmPassword) {
        setErrorMsg('Password and confirmation password do not match.');
        return;
      }
    }

    setSubmitting(true);
    try {
      if (tab === 'login') {
        const res = await login(trimmedEmail, password);
        onSuccessNotice(`Welcome back, ${res.user.fullName}`);
        onClose();
      } else {
        const res = await register(trimmedEmail, password, fullName.trim(), phone.trim());
        onSuccessNotice(`Account created for ${res.user.fullName}`);
        setPendingConfirmEmail(res.user.email);
        setResendInfo(null);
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
                  {pendingConfirmEmail
                    ? 'Confirm your email'
                    : tab === 'login'
                    ? 'Sign in to KINETIC'
                    : 'Create your account'}
                </h2>
                <p className="auth-modal-sub">
                  {pendingConfirmEmail
                    ? 'One quick step left to unlock instant checkout.'
                    : tab === 'login'
                    ? 'Access your synced cart, checkout, and orders.'
                    : 'Register with your phone and a strong password — we will email a confirmation link.'}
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

            {pendingConfirmEmail ? (
              <div className="auth-confirm-card">
                <div className="auth-confirm-icon">
                  <MailCheck size={28} />
                </div>
                <p className="auth-confirm-copy">
                  We sent a confirmation link to <strong>{pendingConfirmEmail}</strong>. Open the
                  message and click the verification link to activate checkout.
                </p>

                {resendInfo && (
                  <div className="alert-banner success" role="status">
                    <CheckCircle2 size={16} />
                    <span>{resendInfo}</span>
                  </div>
                )}

                {errorMsg && (
                  <div className="alert-banner error" role="alert">
                    <ShieldAlert size={16} />
                    <span>{errorMsg}</span>
                  </div>
                )}

                <div className="auth-confirm-actions">
                  <button
                    type="button"
                    className="btn-secondary"
                    onClick={handleResend}
                    disabled={resending}
                  >
                    <RefreshCw size={15} />
                    <span>{resending ? 'Sending link...' : 'Resend confirmation email'}</span>
                  </button>

                  <a
                    href="http://localhost:8025"
                    target="_blank"
                    rel="noreferrer"
                    className="btn-secondary"
                  >
                    <ExternalLink size={15} />
                    <span>Open Mailpit Inbox</span>
                  </a>

                  <button type="button" className="btn-primary" onClick={onClose}>
                    <span>Continue to Store</span>
                  </button>
                </div>
              </div>
            ) : (
              <>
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
                        onClick={() => handleTabSwitch(item.id)}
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
                    <div className="form-row-2">
                      <label className="form-field">
                        <span>Full name</span>
                        <input
                          type="text"
                          required
                          minLength={2}
                          value={fullName}
                          onChange={(e) => setFullName(e.target.value)}
                          placeholder="Sara Ali"
                          autoComplete="name"
                        />
                      </label>

                      <label className="form-field">
                        <span>Phone number</span>
                        <input
                          type="tel"
                          required
                          value={phone}
                          onChange={(e) => setPhone(e.target.value)}
                          placeholder="+20 101 234 5678"
                          autoComplete="tel"
                        />
                      </label>
                    </div>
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
                    <div className="password-input-wrap">
                      <input
                        type={showPassword ? 'text' : 'password'}
                        required
                        minLength={8}
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        placeholder={
                          tab === 'register' ? 'Create a strong password' : 'Enter your password'
                        }
                        autoComplete={tab === 'login' ? 'current-password' : 'new-password'}
                      />
                      <button
                        type="button"
                        className="password-toggle-btn"
                        onClick={() => setShowPassword((prev) => !prev)}
                        aria-label={showPassword ? 'Hide password' : 'Show password'}
                      >
                        {showPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                      </button>
                    </div>
                  </label>

                  {tab === 'register' && (
                    <>
                      <div className="password-rules" aria-live="polite">
                        <span className="password-rules-title">Strong password rules</span>
                        <ul className="password-rules-list">
                          {passwordRules.map((rule) => (
                            <li
                              key={rule.id}
                              className="password-rule"
                              data-met={rule.met}
                            >
                              {rule.met ? <Check size={13} /> : <Circle size={13} />}
                              <span>{rule.label}</span>
                            </li>
                          ))}
                        </ul>
                      </div>

                      <label className="form-field">
                        <span>Confirm password</span>
                        <div className="password-input-wrap">
                          <input
                            type={showConfirmPassword ? 'text' : 'password'}
                            required
                            minLength={8}
                            value={confirmPassword}
                            onChange={(e) => setConfirmPassword(e.target.value)}
                            placeholder="Re-enter your password"
                            autoComplete="new-password"
                          />
                          <button
                            type="button"
                            className="password-toggle-btn"
                            onClick={() => setShowConfirmPassword((prev) => !prev)}
                            aria-label={
                              showConfirmPassword ? 'Hide confirmation password' : 'Show confirmation password'
                            }
                          >
                            {showConfirmPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                          </button>
                        </div>
                        {confirmPassword.length > 0 && (
                          <span
                            className="password-match-hint"
                            data-match={passwordsMatch}
                          >
                            {passwordsMatch ? 'Passwords match' : 'Passwords do not match'}
                          </span>
                        )}
                      </label>
                    </>
                  )}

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
              </>
            )}
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
