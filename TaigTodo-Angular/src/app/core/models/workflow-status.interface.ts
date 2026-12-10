export interface WorkflowStatus {
  key: string;
  label: string;
  color: string;
  position: number;
  completed: boolean;
}

export type WorkflowStatusRequest = Omit<WorkflowStatus, 'position'> & { position: number };
