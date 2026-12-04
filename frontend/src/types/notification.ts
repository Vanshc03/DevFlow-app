export type NotificationChannel = 'PAGERDUTY' | 'SLACK_ALERTS' | 'EMAIL' | 'DLQ_OPERATIONS';

export interface Notification {
  id: string;
  incidentId?: string | null;
  title: string;
  message: string;
  channel: NotificationChannel;
  severity: string;
  recipient?: string | null;
  read: boolean;
  createdAt: string;
}
