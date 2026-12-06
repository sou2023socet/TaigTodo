import { Priority } from './priority.enum';
import { TicketType } from './ticket-type.enum';

export interface Todo {
  id: string;
  tenantId: string;
  topic: string;
  summaryPoints: string;
  status: string;
  priority: Priority;
  section: string;
  ticketType?: TicketType;
  assigneeUsername?: string;
  createdAt: string;
  updatedAt: string;
}