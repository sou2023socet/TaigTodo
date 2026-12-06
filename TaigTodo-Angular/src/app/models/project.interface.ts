export interface ProjectSummary {
  name: string;
  description: string;
  icon: string;
  ticketCount: number;
  completedCount: number;
  canManageSettings: boolean;
  canArchive: boolean;
}

export type ProjectSettings = ProjectSummary;

export interface BacklogTicket {
  id: string;
  topic: string;
  status: string;
  priority: string;
  ticketType?: string;
  assigneeUsername?: string;
  createdAt: string;
}
