import { Permission } from './permission.enum';
import { TeamRole } from './team-role.enum';
import { Member } from './member.interface';

export interface TeamSettings {
  username: string;
  role: string;
  permissions: Permission[] | null;
  basePermissions: Permission[] | null;
  canManageMembers: boolean;
  canAssignRoles: boolean;
  canManageRoles: boolean;
  canManageStatuses: boolean;
  members: Member[];
}
