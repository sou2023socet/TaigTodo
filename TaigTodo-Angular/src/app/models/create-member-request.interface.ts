import { Permission } from './permission.enum';

export interface CreateMemberRequest {
  name: string;
  emailAddress: string;
  username: string;
  tenantId: string;
  password: string;
  role: string;
  permissions: Permission[];
  projectNames: string[];
}
