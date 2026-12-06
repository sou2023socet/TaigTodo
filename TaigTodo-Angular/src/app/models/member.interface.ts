import { TeamRole } from './team-role.enum';
import { Permission } from './permission.enum';

export interface Member {
  username: string;
  name: string;
  emailAddress?: string | null;
  role: string;
  basePermissions?: Permission[] | null;
  permissions?: Permission[] | null;
  deniedPermissions?: Permission[] | null;
  effectivePermissions?: Permission[] | null;
  accountStatus?: 'ACTIVE' | 'DISABLED';
  avatarUrl?: string | null;
}
