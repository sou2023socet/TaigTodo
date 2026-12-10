import { Priority } from './priority.enum';
import { TicketType } from './ticket-type.enum';

export interface TodoRequest {
  topic: string;
  summaryPoints: string;
  status: string;
  priority: Priority;
  section: string;
  ticketType?: TicketType;
  assigneeUsername?: string;
}