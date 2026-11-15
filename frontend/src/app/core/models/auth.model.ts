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
  /** Lifetime of the access token, in seconds, as returned when it was issued. */
  expiresIn: number;
  /** Moment (epoch milliseconds) when the access token expires. Computed by the front-end. */
  expiresAt?: number;
  user: User | null;
  refreshToken: string;
}
