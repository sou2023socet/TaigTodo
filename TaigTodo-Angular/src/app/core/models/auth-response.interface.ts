export interface AuthResponse {
  username: string;
  tenantId: string;
  token?: string;
  requiresEmailCode?: boolean;
  emailVerificationRequired?: boolean;
  registrationPending?: boolean;
  challengeId?: string;
}