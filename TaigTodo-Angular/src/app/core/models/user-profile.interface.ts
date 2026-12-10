export interface UserProfile {
  username: string;
  name: string;
  emailAddress: string;
  role: string;
  accountStatus: 'ACTIVE' | 'DISABLED';
  avatarUrl: string | null;
}
