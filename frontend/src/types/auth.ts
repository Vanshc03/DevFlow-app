export type UserRole = 'ADMIN' | 'ENGINEER' | 'VIEWER';

export interface User {
  id: string;
  username: string;
  email: string;
  fullName: string;
  role: UserRole;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  expiresInMs: number;
  userId: string;
  username: string;
  email: string;
  fullName: string;
  role: UserRole;
}

export interface LoginPayload {
  usernameOrEmail: string;
  password: string;
}

export interface RegisterPayload {
  username: string;
  email: string;
  password: string;
  fullName: string;
  role?: UserRole;
}
