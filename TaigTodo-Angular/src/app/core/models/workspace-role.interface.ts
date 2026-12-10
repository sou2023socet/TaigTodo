import { Permission } from './permission.enum';

export interface WorkspaceRole {
  name: string;
  permissions: Permission[];
  statusPermissions: string[];
  system: boolean;
}
