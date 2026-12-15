import { apiRequest } from './client';

export type UserRole = 'CUSTOMER' | 'ADMIN';

export interface UserSummary {
  id: string;
  email: string;
  fullName: string;
  phone?: string | null;
  role: UserRole;
  emailVerified: boolean;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserSummary;
}

export interface MessageResponse {
  message: string;
}

export function loginUser(email: string, password: string): Promise<AuthResponse> {
  return apiRequest<AuthResponse>('/auth/login', {
    method: 'POST',
    body: { email, password }
  });
}

export function registerUser(
  email: string,
  password: string,
  fullName: string,
  phone: string
): Promise<AuthResponse> {
  return apiRequest<AuthResponse>('/auth/register', {
    method: 'POST',
    body: { email, password, fullName, phone }
  });
}

export function fetchCurrentUser(token: string, signal?: AbortSignal): Promise<UserSummary> {
  return apiRequest<UserSummary>('/users/me', { token, signal });
}

export function resendVerificationEmail(email: string): Promise<MessageResponse> {
  return apiRequest<MessageResponse>('/auth/resend-verification', {
    method: 'POST',
    body: { email }
  });
}

export function verifyEmailToken(token: string): Promise<UserSummary> {
  return apiRequest<UserSummary>('/auth/verify-email', {
    method: 'POST',
    body: { token }
  });
}
