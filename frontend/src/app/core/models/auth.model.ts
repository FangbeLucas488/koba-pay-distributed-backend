import { User } from '@/core/models/user.model';

export interface LoginPayload {
  /** Phone number or e-mail address. */
  identifier: string;
  password: string;
}

export interface RegisterPayload {
  lastName: string;
  firstName: string;
  phoneNumber: string;
  email: string;
  password: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: User | null;
  refreshToken: string;
}
