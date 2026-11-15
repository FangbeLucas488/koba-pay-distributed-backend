export type UserRole = 'USER' | 'ADMIN';

export interface User {
  id: number;
  lastName: string;
  firstName: string;
  email: string;
  phoneNumber: string;
  role: UserRole;
  createdAt: string;
  walletId: number;
}

/** The backend user list returns the same profile shape as other user endpoints. */
export type UserListItem = User;

interface UserFields {
  lastName: string;
  firstName: string;
  email: string;
  phoneNumber: string;
  role: UserRole;
}

/** Payload accepted by the backend's admin user-creation endpoint. */
export interface CreateUserPayload extends UserFields {
  password: string;
}

/** Complete user profile payload accepted by the backend's admin PUT endpoint. */
export type UpdateUserPayload = UserFields;
