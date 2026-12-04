
import React, { useState } from 'react';
import { authApi } from '../services/api';
import { User, UserRole } from '../types/auth';

interface AuthModalProps {
  isOpen: boolean;
  onClose: () => void;
  onAuthSuccess: (user: User) => void;
}

export const AuthModal: React.FC<AuthModalProps> = ({ isOpen, onClose, onAuthSuccess }) => {
  const [tab, setTab] = useState<'login' | 'register'>('login');
  const [identifier, setIdentifier] = useState('');
  const [password, setPassword] = useState('');

  // Register fields
  const [regUsername, setRegUsername] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [regFullName, setRegFullName] = useState('');
  const [regPassword, setRegPassword] = useState('');
  const [regRole, setRegRole] = useState<UserRole>('ENGINEER');

  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen) return null;

  const handleLogin = async (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    setError(null);
    setIsLoading(true);
    try {
      const res = await authApi.login({ usernameOrEmail: identifier, password });
      onAuthSuccess({
        id: res.userId,
        username: res.username,
        email: res.email,
        fullName: res.fullName,
        role: res.role
      });
      onClose();
    } catch (err: unknown) {
      if (err instanceof Error) setError(err.message);
      else setError('Login failed');
    } finally {
      setIsLoading(false);
    }
  };

  const handleQuickLogin = async (u: string, p: string) => {
    setIdentifier(u);
    setPassword(p);
    setError(null);
    setIsLoading(true);
    try {
      const res = await authApi.login({ usernameOrEmail: u, password: p });
      onAuthSuccess({
        id: res.userId,
        username: res.username,
        email: res.email,
        fullName: res.fullName,
        role: res.role
      });
      onClose();
    } catch (err: unknown) {
      if (err instanceof Error) setError(err.message);
      else setError('Quick login failed');
    } finally {
      setIsLoading(false);
    }
  };

  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setIsLoading(true);
    try {
      const res = await authApi.register({
        username: regUsername,
        email: regEmail,
        fullName: regFullName,
        password: regPassword,
        role: regRole
      });
      onAuthSuccess({
        id: res.userId,
        username: res.username,
        email: res.email,
        fullName: res.fullName,
        role: res.role
      });
      onClose();
    } catch (err: unknown) {
      if (err instanceof Error) setError(err.message);
      else setError('Registration failed');
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="modal show d-block" tabIndex={-1} style={{ backgroundColor: 'rgba(0,0,0,0.5)' }}>
      <div className="modal-dialog modal-dialog-centered">
        <div className="modal-content border-0 shadow-lg">
          <div className="modal-header bg-dark text-white">
            <h5 className="modal-title d-flex align-items-center gap-2">
              <i className="bi bi-shield-lock text-primary"></i>
              DevFlow Authentication
            </h5>
            <button type="button" className="btn-close btn-close-white" onClick={onClose} aria-label="Close"></button>
          </div>

          <div className="modal-body p-4">
            {error && (
              <div className="alert alert-danger d-flex align-items-center gap-2 mb-3" role="alert">
                <i className="bi bi-exclamation-triangle-fill"></i>
                <div>{error}</div>
              </div>
            )}

            {/* Quick Demo Switcher Buttons */}
            <div className="card bg-light border-0 mb-4 p-3">
              <span className="small text-muted fw-semibold mb-2 text-uppercase">⚡ Quick One-Click Demo Accounts</span>
              <div className="d-flex flex-wrap gap-2">
                <button
                  type="button"
                  className="btn btn-sm btn-outline-danger d-flex align-items-center gap-1"
                  onClick={() => handleQuickLogin('admin', 'admin123')}
                  disabled={isLoading}
                >
                  <i className="bi bi-shield-shaded"></i>
                  <strong>Admin</strong>
                  <span className="badge bg-danger ms-1">Full Control</span>
                </button>
                <button
                  type="button"
                  className="btn btn-sm btn-outline-primary d-flex align-items-center gap-1"
                  onClick={() => handleQuickLogin('engineer', 'engineer123')}
                  disabled={isLoading}
                >
                  <i className="bi bi-tools"></i>
                  <strong>Engineer</strong>
                  <span className="badge bg-primary ms-1">CRUD Incidents</span>
                </button>
                <button
                  type="button"
                  className="btn btn-sm btn-outline-secondary d-flex align-items-center gap-1"
                  onClick={() => handleQuickLogin('viewer', 'viewer123')}
                  disabled={isLoading}
                >
                  <i className="bi bi-eye"></i>
                  <strong>Viewer</strong>
                  <span className="badge bg-secondary ms-1">Read-only</span>
                </button>
              </div>
            </div>

            <ul className="nav nav-pills nav-fill mb-3">
              <li className="nav-item">
                <button
                  className={`nav-link ${tab === 'login' ? 'active fw-bold' : ''}`}
                  onClick={() => { setTab('login'); setError(null); }}
                >
                  Log In
                </button>
              </li>
              <li className="nav-item">
                <button
                  className={`nav-link ${tab === 'register' ? 'active fw-bold' : ''}`}
                  onClick={() => { setTab('register'); setError(null); }}
                >
                  Create Account
                </button>
              </li>
            </ul>

            {tab === 'login' ? (
              <form onSubmit={handleLogin}>
                <div className="mb-3">
                  <label className="form-label small fw-semibold">Username or Email</label>
                  <input
                    type="text"
                    className="form-control"
                    placeholder="e.g. admin or engineer"
                    value={identifier}
                    onChange={(e) => setIdentifier(e.target.value)}
                    required
                  />
                </div>
                <div className="mb-4">
                  <label className="form-label small fw-semibold">Password</label>
                  <input
                    type="password"
                    className="form-control"
                    placeholder="••••••••"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    required
                  />
                </div>
                <button
                  type="submit"
                  className="btn btn-primary w-100 py-2 fw-semibold d-flex align-items-center justify-center gap-2"
                  disabled={isLoading}
                >
                  {isLoading && <span className="spinner-border spinner-border-sm"></span>}
                  <span>Sign In with JWT</span>
                </button>
              </form>
            ) : (
              <form onSubmit={handleRegister}>
                <div className="row g-2 mb-2">
                  <div className="col">
                    <label className="form-label small fw-semibold">Username</label>
                    <input
                      type="text"
                      className="form-control"
                      placeholder="johndoe"
                      value={regUsername}
                      onChange={(e) => setRegUsername(e.target.value)}
                      required
                    />
                  </div>
                  <div className="col">
                    <label className="form-label small fw-semibold">Role</label>
                    <select
                      className="form-select"
                      value={regRole}
                      onChange={(e) => setRegRole(e.target.value as UserRole)}
                    >
                      <option value="ENGINEER">ENGINEER</option>
                      <option value="VIEWER">VIEWER</option>
                      <option value="ADMIN">ADMIN</option>
                    </select>
                  </div>
                </div>

                <div className="mb-2">
                  <label className="form-label small fw-semibold">Full Name</label>
                  <input
                    type="text"
                    className="form-control"
                    placeholder="John Doe"
                    value={regFullName}
                    onChange={(e) => setRegFullName(e.target.value)}
                    required
                  />
                </div>

                <div className="mb-2">
                  <label className="form-label small fw-semibold">Email Address</label>
                  <input
                    type="email"
                    className="form-control"
                    placeholder="john@example.com"
                    value={regEmail}
                    onChange={(e) => setRegEmail(e.target.value)}
                    required
                  />
                </div>

                <div className="mb-3">
                  <label className="form-label small fw-semibold">Password</label>
                  <input
                    type="password"
                    className="form-control"
                    placeholder="At least 6 characters"
                    value={regPassword}
                    onChange={(e) => setRegPassword(e.target.value)}
                    required
                    minLength={6}
                  />
                </div>

                <button
                  type="submit"
                  className="btn btn-success w-100 py-2 fw-semibold d-flex align-items-center justify-center gap-2"
                  disabled={isLoading}
                >
                  {isLoading && <span className="spinner-border spinner-border-sm"></span>}
                  <span>Register & Authenticate</span>
                </button>
              </form>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
