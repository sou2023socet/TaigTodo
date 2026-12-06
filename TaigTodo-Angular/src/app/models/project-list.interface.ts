import { ProjectSummary } from './project.interface';

export interface ProjectList {
  projects: ProjectSummary[];
  canCreateProjects: boolean;
}
