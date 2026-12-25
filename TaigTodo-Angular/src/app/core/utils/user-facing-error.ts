import { APP_MESSAGES } from '../messages/app-messages';

interface ApiErrorBody {
  message?: unknown;
  data?: unknown;
}

interface ApiFieldError {
  field?: unknown;
  message?: unknown;
}

const FIELD_LABELS: Record<string, string> = {
  topic: 'Ticket title',
  summaryPoints: 'Ticket details',
  section: 'Project name',
  username: 'Username',
  tenantId: 'Workspace ID',
  password: 'Password',
  emailAddress: 'Email address',
  name: 'Name',
  status: 'Status',
  priority: 'Priority',
  description: 'Description',
  comment: 'Comment',
  body: 'Comment'
};

const TECHNICAL_MESSAGE = /\b(?:exception|stack trace|stacktrace|sql|jdbc|hibernate|spring|java|database|query|schema|migration|jwt|internal server error|malformed json|validation failed|connection refused|connection timeout)\b|(?:^|\s)(?:http\s*)?\d{3}(?:\s|$)|\b(?:nullpointer|constraint violation|caused by)\b/i;
const ERROR_CODE = /^[A-Z][A-Z0-9_-]{2,}$/;

export function getUserFacingError(error: unknown, fallback: string = APP_MESSAGES.errors.unexpected): string {
  const response = isRecord(error) ? error : {};
  const status = typeof response['status'] === 'number' ? response['status'] : undefined;

  if (status === 0) return APP_MESSAGES.errors.network;
  if (status === 401) {
    const body = getBody(response['error']);
    const message = getMessage(body);
    if (message && /expired token|invalid token/i.test(message)) return APP_MESSAGES.errors.sessionExpired;
    if (message && /unauthorized/i.test(message)) {
      return fallback;
    }
  }
  const body = getBody(response['error']);
  const message = getMessage(body);
  if (status === 403) return isSafeUserMessage(message) ? message : APP_MESSAGES.errors.forbidden;
  if (status === 404) return isSafeUserMessage(message) ? message : APP_MESSAGES.errors.notFound;
  if (status === 409) return isSafeUserMessage(message) ? message : APP_MESSAGES.errors.conflict;
  if (status === 429) return isSafeUserMessage(message) ? message : APP_MESSAGES.errors.rateLimited;

  const validationErrors = getValidationErrors(body);
  if (status === 400 && validationErrors.length) {
    return validationErrors.join(' ');
  }
  if (status === 400 && message === 'Validation failed') {
    return APP_MESSAGES.errors.validation;
  }

  if (status === undefined && isSafeUserMessage(message)) {
    return message;
  }

  if (status !== undefined && status >= 400 && status < 500 && isSafeUserMessage(message)) {
    if (status === 401 && /invalid credentials/i.test(message)) {
      return "The username or password isn't correct.";
    }
    return message;
  }

  return fallback;
}

function getBody(value: unknown): ApiErrorBody | null {
  return isRecord(value) ? value : null;
}

function getMessage(body: ApiErrorBody | null): string | null {
  return typeof body?.message === 'string' ? body.message.trim() : null;
}

function getValidationErrors(body: ApiErrorBody | null): string[] {
  if (!isRecord(body?.data) || !Array.isArray(body.data['errors'])) return [];

  return body.data['errors']
    .filter(isRecord)
    .map(error => formatFieldError(error as ApiFieldError))
    .filter((message): message is string => message !== null)
    .slice(0, 3);
}

function formatFieldError(error: ApiFieldError): string | null {
  if (typeof error.field !== 'string') return null;

  const label = FIELD_LABELS[error.field] ?? 'This field';
  const detail = typeof error.message === 'string' ? error.message : '';
  if (/not\s+(?:be\s+)?blank|required|not null/i.test(detail)) return APP_MESSAGES.validation.required(label);
  if (/email/i.test(detail)) return APP_MESSAGES.validation.email(label);

  const size = detail.match(/(?:size must be between|must be between)\s+(\d+)\s+and\s+(\d+)/i);
  if (size) return APP_MESSAGES.validation.lengthRange(label, Number(size[1]), Number(size[2]));

  const maximum = detail.match(/(?:size must be at most|must be at most)\s+(\d+)/i);
  if (maximum) return APP_MESSAGES.validation.maxLength(label, Number(maximum[1]));

  if (/must match|pattern/i.test(detail)) return APP_MESSAGES.validation.format(label);
  return APP_MESSAGES.validation.format(label);
}

function isSafeUserMessage(message: string | null): message is string {
  if (!message) return false;
  return message.length <= 240
    && !/[\r\n]/.test(message)
    && !TECHNICAL_MESSAGE.test(message)
    && !ERROR_CODE.test(message);
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
